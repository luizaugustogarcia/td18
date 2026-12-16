package br.unb.cic.td18.search;

import br.unb.cic.td18.base.GPUSortingSearch;
import br.unb.cic.td18.base.GpuDeviceLayout;
import br.unb.cic.td18.certificate.AsyncCertificateWriter;
import br.unb.cic.td18.certificate.CertificateValidator;
import br.unb.cic.td18.certificate.SortingCertificate;
import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.OneLinePermutation;
import lombok.val;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

/**
 * The only route from a sorting search result to a persisted certificate.
 */
public final class TranspositionSequenceSearch {

    private static final Logger log = LoggerFactory.getLogger(TranspositionSequenceSearch.class);
    private static volatile AsyncCertificateWriter certificateWriter;
    private static volatile boolean gpuInitialized;

    private TranspositionSequenceSearch() {
    }

    public static synchronized void installWriter(final AsyncCertificateWriter writer) {
        if (certificateWriter != null) {
            throw new IllegalStateException("A proof-scoped certificate writer is already installed");
        }

        certificateWriter = Objects.requireNonNull(writer);
    }

    public static synchronized void uninstallWriter(final AsyncCertificateWriter writer) {
        if (certificateWriter != writer) {
            throw new IllegalStateException("Writer scope mismatch");
        }

        certificateWriter = null;
    }

    public static void shutdownGpuStats() {
        CpuPrefixSearchStats.shutdown();
        if (gpuInitialized) {
            GPUSortingSearch.shutdownStatsReporter();
        }
    }

    private static GPUSortingSearch gpu() {
        val devices = GpuDeviceLayout.parseDevices(System.getProperty("td18.gpuDevices", "0"));
        final int slots = Integer.parseInt(System.getProperty("td18.gpuSlots", "8"));
        final long sortingAllowance = Long.parseLong(System.getProperty("td18.gpuBudgetMB", "768"));
        GPUSortingSearch.init(devices, slots, Math.multiplyExact(sortingAllowance, 1024L * 1024L));
        gpuInitialized = true;

        return GPUSortingSearch.getInstance();
    }

    /**
     * Direct retained-root/reduced-pair generation supplies unique classes; search without a certificate lookup.
     */
    public static SearchResult searchFresh(final CyclicTargetPair input, final int allowance) {
        return search(input,
                allowance,
                CpuPrefixSearch.DEFAULT_DEPTH,
                Long.MAX_VALUE,
                TranspositionSequenceSearch::dispatchGpu,
                false);
    }

    /**
     * Searches a reconstruction bulk-lookup miss without another database read.
     */
    public static SearchResult searchGpuMiss(final CyclicTargetPair input, final int allowance) {
        return searchReconstructedGpu(input, allowance, TranspositionSequenceSearch::dispatchGpu, false);
    }

    /**
     * Searches a prepared bulk-lookup miss without issuing a second random database read.
     */
    public static SearchResult searchGpuPrefetchMiss(final CyclicTargetPair input, final int allowance) {
        return searchGpuPrefetch(input, allowance, TranspositionSequenceSearch::dispatchGpu, false);
    }

    /**
     * CPU stage for a reconstruction bulk-lookup miss; the original budget is preserved.
     */
    public static SearchResult searchCpuMiss(final CyclicTargetPair input, final int allowance, final long maximumMillis) {
        if (maximumMillis < 0) {
            throw new IllegalArgumentException("CPU prefix timeout cannot be negative");
        }

        return search(input, allowance, 5, Math.multiplyExact(maximumMillis, 1_000_000L), null, false);
    }

    @FunctionalInterface
    interface GpuSearch {

        GPUSortingSearch.SearchOutcome search(final CyclicTargetPair pair, final int allowance);
    }

    @FunctionalInterface
    interface TimedGpuSearch {

        GPUSortingSearch.SearchOutcome search(final CyclicTargetPair pair,
                final int allowance,
                final long maximumMillis,
                final int maximumSearchDepth);
    }

    static SearchResult searchReconstructedGpu(final CyclicTargetPair input,
            final int allowance,
            final TimedGpuSearch dispatcher,
            final boolean lookup) {
        final long maximumMillis = reconstructionGpuMillis(allowance);
        final int maximumSearchDepth = reconstructionGpuDepth(allowance);

        return search(input,
                allowance,
                CpuPrefixSearch.DEFAULT_DEPTH,
                -1,
                (pair, sortingAllowance) -> dispatcher.search(pair, sortingAllowance, maximumMillis, maximumSearchDepth),
                lookup);
    }

    static SearchResult searchGpuPrefetch(final CyclicTargetPair input,
            final int allowance,
            final TimedGpuSearch dispatcher,
            final boolean lookup) {
        final long configuredMillis = Long.parseLong(System.getProperty("td18.rootPrefetchGpuMillis", "100").trim());
        if (configuredMillis <= 0) {
            throw new IllegalArgumentException("Root-prefetch GPU time slice must be positive");
        }

        final long maximumMillis = new GPUSortingSearch.SearchLimits(configuredMillis).maximumMillis();

        return search(input,
                allowance,
                CpuPrefixSearch.DEFAULT_DEPTH,
                -1,
                (pair, sortingAllowance) -> dispatcher.search(pair, sortingAllowance, maximumMillis, sortingAllowance),
                lookup);
    }

    static int reconstructionGpuDepth(final int allowance) {
        if (allowance < 1 || allowance > KnownDiameters.MAX_ALLOWANCE) {
            throw new IllegalArgumentException("Sorting budget must lie between 1 and 10");
        }

        return allowance;
    }

    static long reconstructionGpuMillis(final int allowance) {
        if (allowance < 1 || allowance > KnownDiameters.MAX_ALLOWANCE) {
            throw new IllegalArgumentException("Sorting budget must lie between 1 and 10");
        }
        if (allowance == KnownDiameters.MAX_ALLOWANCE) {
            return 0;
        }

        final long maximumMillis = Long.parseLong(System.getProperty("td18.reconstructionGpuMillis", "0").trim());

        return new GPUSortingSearch.SearchLimits(maximumMillis).maximumMillis();
    }

    static SearchResult search(final CyclicTargetPair input,
            final int allowance,
            final int defaultCpuPrefixDepth,
            final long cpuPrefixNanos,
            final GpuSearch dispatcher,
            final boolean lookup) {
        Objects.requireNonNull(input);
        if (allowance < 1 || allowance > KnownDiameters.MAX_ALLOWANCE) {
            throw new IllegalArgumentException("Sorting budget must lie between 1 and 10");
        }

        val pair = input.canonicalRepresentative();
        val writer = certificateWriter;
        if (writer == null) {
            throw new IllegalStateException("Sorting requires a proof-scoped certificate writer");
        }
        if (lookup) {
            val existing = writer.findResult(pair, allowance);
            if (existing.isPresent()) {
                return checked(existing.orElseThrow());
            }
        }
        if (cpuPrefixNanos >= 0) {
            val cpu = cpuPrefixNanos == Long.MAX_VALUE ? CpuPrefixSearch.search(pair, allowance) : CpuPrefixSearch.searchWithinNanos(pair, allowance, defaultCpuPrefixDepth, cpuPrefixNanos);
            if (cpu.isPresent()) {
                return persist(pair, cpu.orElseThrow(), allowance, writer);
            }
        }
        if (dispatcher == null) {
            return SearchResult.residual();
        }

        val outcome = dispatcher.search(pair, allowance);
        if (outcome.disposition() == GPUSortingSearch.Disposition.RESIDUAL
                || outcome.disposition() == GPUSortingSearch.Disposition.TIMED_OUT
                || outcome.disposition() == GPUSortingSearch.Disposition.DEPTH_LIMIT) {
            return SearchResult.residual();
        }

        val transpositions = outcome.transpositions().stream().map(move -> Cycle.of(move[0], move[1], move[2])).toList();
        val result = outcome.disposition() == GPUSortingSearch.Disposition.COMPLETE ? SortingCertificate.complete(transpositions) : SortingCertificate.closure(transpositions);

        return persist(pair, result, allowance, writer);
    }

    static GPUSortingSearch.SearchOutcome dispatchGpu(final CyclicTargetPair pair, final int allowance) {
        return dispatchGpu(pair, allowance, 0, allowance);
    }

    static GPUSortingSearch.SearchOutcome dispatchGpu(final CyclicTargetPair pair,
            final int allowance,
            final long maximumMillis,
            final int maximumSearchDepth) {
        val beta = new byte[pair.getCurrentCycle().size()];
        for (int i = 0; i < beta.length; i++) {
            beta[i] = (byte) pair.getCurrentCycle().get(i);
        }

        return gpu().search(beta,
                new OneLinePermutation(pair.getAlgebraicPermutation().getOneLineNotation()),
                allowance,
                true,
                maximumMillis,
                maximumSearchDepth);
    }

    /**
     * Replays a large batch before any of its cache misses enter a sorting queue.
     */
    public static boolean[] lookupBatch(final List<CyclicTargetPair> inputs, final int allowance) {
        val writer = certificateWriter;
        if (writer == null) {
            throw new IllegalStateException("Sorting requires a proof-scoped certificate writer");
        }

        val pairs = inputs.stream().map(CyclicTargetPair::canonicalRepresentative).toList();
        val results = writer.findResults(pairs, allowance);
        val covered = new boolean[results.size()];
        long hits = 0;
        for (int i = 0; i < covered.length; i++) {
            if (results.get(i).isPresent()) {
                covered[i] = true;
                hits++;
            }
        }

        log.debug("Certificate multiGet: classes={}, reusable={}, budget={}", covered.length, hits, allowance);

        return covered;
    }

    private static SearchResult persist(final CyclicTargetPair pair,
            final SortingCertificate result,
            final int allowance,
            final AsyncCertificateWriter writer) {
        CertificateValidator.validate(pair, result, allowance);
        if (result.kind() == SortingCertificate.Kind.COMPLETE) {
            writer.enqueue(pair, result.transpositions());
        } else {
            writer.enqueueClosure(pair, result.transpositions(), allowance);
        }

        writer.throwIfFailed();

        return checked(result);
    }

    private static SearchResult checked(final SortingCertificate result) {
        return new SearchResult(result.kind() == SortingCertificate.Kind.COMPLETE ? Disposition.CERTIFICATE : Disposition.DIAMETER_CLOSURE,
                result.transpositions());
    }

    public enum Disposition {

        CERTIFICATE, DIAMETER_CLOSURE, RESIDUAL
    }

    public record SearchResult(Disposition disposition, List<Cycle> transpositions) {

        public SearchResult {
            Objects.requireNonNull(disposition);
            transpositions = List.copyOf(transpositions);
            if (disposition == Disposition.RESIDUAL && !transpositions.isEmpty()) {
                throw new IllegalArgumentException("A residual cannot contain moves");
            }
        }

        public static SearchResult residual() {
            return new SearchResult(Disposition.RESIDUAL, List.of());
        }
    }
}
