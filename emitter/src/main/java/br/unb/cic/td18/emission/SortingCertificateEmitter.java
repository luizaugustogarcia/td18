package br.unb.cic.td18.emission;

import br.unb.cic.td18.reconstruction.DiskStateSet;
import br.unb.cic.td18.reconstruction.InverseCoverage;
import br.unb.cic.td18.reconstruction.ReconstructionProgress;
import br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator;
import br.unb.cic.td18.certificate.AsyncCertificateWriter;
import br.unb.cic.td18.certificate.ReadOnlyCertificateSource;
import br.unb.cic.td18.reduction.ReductionInventory;
import br.unb.cic.td18.reduction.RetainedRootGenerator;
import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.reduction.SupportClearing;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.runtime.BoundedTasks;
import br.unb.cic.td18.runtime.ProjectPaths;
import br.unb.cic.td18.search.TranspositionSequenceSearch;
import lombok.val;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Generates three-transposition reduction obligations and persists replayed sorting witnesses.
 */
public final class SortingCertificateEmitter {

    private static final Logger log = LoggerFactory.getLogger(SortingCertificateEmitter.class);
    private static final long RECONSTRUCTION_CPU_PREFIX_MILLIS = reconstructionCpuPrefixMillis();

    private SortingCertificateEmitter() {
    }

    public static void main(final String[] arguments) throws IOException {
        val options = Options.parse(arguments, ProjectPaths.root(Path.of("")));
        if (options.help) {
            usage();
            return;
        }

        val inventory = ReductionInventory.roots();
        Files.createDirectories(options.database.getParent());
        Files.createDirectories(options.work.getParent());

        final Path work = options.work.getParent().toRealPath().resolve(options.work.getFileName());
        final Path database = Files.exists(options.database) ? options.database.toRealPath() : options.database.getParent().toRealPath().resolve(options.database.getFileName());
        if (work.startsWith(database) || database.startsWith(work)) {
            throw new IllegalArgumentException("Work directory must be outside the certificate database");
        }

        Files.createDirectory(work);

        try (val writer = new AsyncCertificateWriter(database, Long.getLong("td18.certificateFlushSeconds", 5L));
            val source = options.td16 == null ? null : new ReadOnlyCertificateSource(options.td16);
            val reducedPairs = new DiskStateSet(work.resolve("endpoint-residuals"));
            val progress = new Progress()) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                if (options.roots()) {
                    for (val row : inventory) if (options.includesPartition(row.number())) {
                        val result = emitRetainedRootObligations(row, (pair, sortingAllowance) -> settle(pair, sortingAllowance, writer, null, true), progress);
                        writer.flush();
                        if (row.directClasses() != 0) {
                            log.info("Root partition {}: retainedUnoriented={}, retainedOriented={}, supportCleared={}, directClasses={}, unresolved={}",
                                    row.number(),
                                    result.unoriented,
                                    result.oriented,
                                    result.supportCleared,
                                    result.unoriented + result.oriented - result.supportCleared,
                                    result.unresolved);
                        }
                        if (result.unresolved != 0) {
                            throw new IllegalStateException("Unresolved direct root witnesses: " + result.unresolved);
                        }
                    }
                }
                if (options.resumeWork == null && (options.reducedPairs() || options.inverseCoverage())) {
                    for (val reducedPair : ReductionInventory.reducedPairTypes()) if (options.includesReducedPairType(reducedPair.number())) {
                        // inverse reconstruction regenerates misses from the witness database. It
                        // never starts from a persisted obstruction list alone.
                        final boolean search = !options.phase.equals("inverse-reconstruction");
                        emitReducedPairObligations(reducedPair,
                                (pair, sortingAllowance) -> settle(pair, sortingAllowance, writer, source, search),
                                reducedPairs,
                                progress);
                        writer.flush();
                    }
                }
                if (options.inverseCoverage()) {
                    // Each reconstruction subphase reports its own inventory
                    // and progress, including persistence and counting.
                    progress.phase(() -> null);
                    log.info("Reconstruction CPU prefix deadline: {} ms before GPU fallback",
                            RECONSTRUCTION_CPU_PREFIX_MILLIS);

                    val result = options.resumeWork == null ? InverseCoverage.resolve(reducedPairs,
                            work,
                            SortingCertificateEmitter::settleReconstructedCpu,
                            (pair, sortingAllowance) -> settleReconstructedGpu(pair, sortingAllowance, writer),
                            SortingCertificateEmitter::lookupReconstructionBatch,
                            SortingCertificateEmitter::settlePrefetchedGpu) : InverseCoverage.resume(options.resumeWork,
                            work,
                            SortingCertificateEmitter::settleReconstructedCpu,
                            (pair, sortingAllowance) -> settleReconstructedGpu(pair, sortingAllowance, writer),
                            SortingCertificateEmitter::lookupReconstructionBatch,
                            SortingCertificateEmitter::settlePrefetchedGpu);
                    writer.flush();
                    log.info("Final reconstruction: {}", result);
                    if (result.unresolved() != 0) {
                        throw new IllegalStateException("Unresolved reconstructed roots: " + result.unresolved());
                    }
                } else if (reducedPairs.seal() > 0) {
                    log.info("Reduced pair classes requiring final reconstruction: {}", reducedPairs.seal());
                }

                log.info("Requested emission scope completed: phase={}, partitions={}-{}, reducedPairTypes={}-{}, database={}. Independent verification is required.",
                        options.phase,
                        options.firstPartition,
                        options.lastPartition,
                        options.firstReducedPairType,
                        options.lastReducedPairType,
                        database);
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        } finally {
            TranspositionSequenceSearch.shutdownGpuStats();
            DirectTwistedBraceletGenerator.shutdownExecutor();
        }
    }

    private static boolean[] lookupReconstructionBatch(final List<DiskStateSet.State> states) {
        if (states.isEmpty()) {
            return new boolean[0];
        }

        final int sortingAllowance = states.getFirst().allowance();
        for (val state : states) {
            if (state.allowance() != sortingAllowance) {
                throw new IllegalStateException("A reconstruction lookup batch must have one obligation budget");
            }
        }

        return TranspositionSequenceSearch.lookupBatch(states.stream().map(DiskStateSet.State::pair).toList(), sortingAllowance);
    }

    /**
     * Returns true only for a replayed complete witness or a persisted known-diameter closure.
     */
    private static boolean settle(final CyclicTargetPair input,
            final int sortingAllowance,
            final AsyncCertificateWriter writer,
            final ReadOnlyCertificateSource source,
            final boolean search) {
        val pair = input.canonicalRepresentative();
        // Direct generation is unique within each root/annotated reduced pair type.
        // Read stored witnesses only for imports or inverse reconstruction miss regeneration.
        if ((source != null || !search) && writer.find(pair, sortingAllowance).isPresent()) {
            return true;
        }
        if (source != null) {
            val imported = source.find(pair, sortingAllowance);
            if (imported.isPresent()) {
                writer.enqueue(pair, imported.orElseThrow());
                return true;
            }
        }
        if (!search) {
            return false;
        }

        val result = TranspositionSequenceSearch.searchFresh(pair, sortingAllowance);
        if (result.disposition() != TranspositionSequenceSearch.Disposition.RESIDUAL) {
            return true;
        }

        writer.enqueueObstruction(pair, sortingAllowance);

        return false;
    }

    static boolean settleReconstructedCpu(final CyclicTargetPair pair, final int sortingAllowance) {
        // The pipeline has already replayed this state's batch with multiGet.
        val result = TranspositionSequenceSearch.searchCpuMiss(pair, sortingAllowance, RECONSTRUCTION_CPU_PREFIX_MILLIS);
        return result.disposition() != TranspositionSequenceSearch.Disposition.RESIDUAL;
    }

    static boolean settleReconstructedGpu(final CyclicTargetPair pair, final int sortingAllowance, final AsyncCertificateWriter writer) {
        val result = TranspositionSequenceSearch.searchGpuMiss(pair, sortingAllowance);
        if (result.disposition() != TranspositionSequenceSearch.Disposition.RESIDUAL) {
            return true;
        }

        writer.enqueueObstruction(pair, sortingAllowance);

        return false;
    }

    static boolean settlePrefetchedGpu(final CyclicTargetPair pair, final int sortingAllowance) {
        return TranspositionSequenceSearch.searchGpuPrefetchMiss(pair, sortingAllowance).disposition() != TranspositionSequenceSearch.Disposition.RESIDUAL;
    }

    private static long reconstructionCpuPrefixMillis() {
        final long value = Long.getLong("td18.reconstructionCpuPrefixMillis", 10L);
        if (value < 0) {
            throw new IllegalArgumentException("td18.reconstructionCpuPrefixMillis must not be negative");
        }

        return value;
    }

    static RootResult emitRetainedRootObligations(final ReductionInventory.Root row, final PairDischarge discharge, final Progress progress) {
        row.requireCompleteCounts();

        final long total = row.directClasses();
        if (total == 0) {
            // Emission uses the built-in inventory to select work. The
            // independent checker regenerates and verifies even zero rows.
            log.info("Root emission partition {}: skipped; built-in inventory has zero direct classes (retainedUnoriented={}, retainedOriented={}, supportCleared={}). Independent count verification is required.",
                    row.number(),
                    row.unoriented(),
                    row.oriented(),
                    row.supportCleared());
            return new RootResult(row.unoriented(), row.oriented(), row.supportCleared(), 0);
        }

        val unresolved = new LongAdder();
        val settled = new LongAdder();
        val prefixes = new LongAdder();
        val generating = new java.util.concurrent.atomic.AtomicBoolean(true);
        RetainedRootGenerator.Counts counts;
        progress.phase(() -> null);

        try (val reporting = new ReconstructionProgress("Root emission partition " + row.number(),
                total,
                settled::sum,
                () -> "unresolved=" + unresolved.sum() + ", generationPrefixNodes=" + prefixes.sum() + ", generationStillRunning=" + generating.get());
            val tasks = new BoundedTasks(Runtime.getRuntime().availableProcessors(), "retained-root")) {
            counts = RetainedRootGenerator.generate(row.partition(),
                    Runtime.getRuntime().availableProcessors(),
                    prefixes,
                    tasks::check,
                    pair -> {
                        if (!SupportClearing.isSettledBySupportClearing(pair)) {
                            tasks.submit(() -> {
                                if (!discharge.apply(pair.canonicalRepresentative(), ThreeTranspositionReductionRule.ROOT_ALLOWANCE)) {
                                    unresolved.increment();
                                }

                                settled.increment();
                            });
                        }
                    });
            generating.set(false);
            if (counts.unoriented() != row.unoriented()
                    || counts.oriented() != row.oriented()
                    || counts.supportCleared() != row.supportCleared()) {
                throw new IllegalStateException("Active root counts disagree with the inventory at partition " + row.number());
            }
        } catch (final RuntimeException | Error error) {
            throw error;
        } catch (final Exception error) {
            throw new IllegalStateException("three-transposition reduction root generation failed", error);
        }

        return new RootResult(counts.unoriented(), counts.oriented(), counts.supportCleared(), unresolved.sum());
    }

    static void emitReducedPairObligations(final ReductionInventory.ReducedPairType reducedPair,
            final PairDischarge discharge,
            final DiskStateSet residuals,
            final Progress progress) {
        if (reducedPair.isSettledByElementaryBound()) {
            log.info("Reduced pair emission type {}: known-diameter reduced pair bound", reducedPair.number());
            return;
        }

        final long expected = DirectTwistedBraceletGenerator.countRepresentativesByBurnside(reducedPair.partition(), reducedPair.orientedByPart());
        if (expected == 0) {
            log.info("Reduced pair emission type {}: skipped; Burnside count is zero. Independent verification is required.",
                    reducedPair.number());
            return;
        }

        val generated = new LongAdder();
        val misses = new LongAdder();
        progress.phase(() -> null);

        try (val reporting = new ReconstructionProgress("Reduced pair emission type " + reducedPair.number(),
                expected,
                generated::sum,
                () -> "missingReducedPairBounds=" + misses.sum())) {
            DirectTwistedBraceletGenerator.generateRepresentativesConcurrently(reducedPair.partition(),
                    reducedPair.orientedByPart(),
                    () -> {
                    },
                    pair -> {
                        if (!discharge.apply(pair.canonicalRepresentative(), ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE)) {
                            residuals.add(pair, ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE);
                            misses.increment();
                        }

                        generated.increment();
                    });
        }
        if (generated.sum() != expected) {
            throw new IllegalStateException("Reduced pair generation count mismatch: " + reducedPair.number());
        }

        log.info("Reduced pair emission type {}: generated={}, missingReducedPairBounds={}",
                reducedPair.number(),
                generated.sum(),
                misses.sum());
    }

    @FunctionalInterface
    interface PairDischarge {

        boolean apply(final CyclicTargetPair pair, final int sortingAllowance);
    }

    record RootResult(long unoriented, long oriented, long supportCleared, long unresolved) {
    }

    static final class Progress implements AutoCloseable {

        private volatile Supplier<String> current = () -> "initializing";
        private final java.util.concurrent.ScheduledExecutorService reporter = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon(true).name("emission-progress").factory());

        Progress() {
            reporter.scheduleWithFixedDelay(() -> {
                        final String phase = current.get();
                        if (phase != null) {
                            log.info("Emission progress: {}", phase);
                        }
                    },
                    10,
                    10,
                    TimeUnit.SECONDS);
        }

        void phase(final Supplier<String> value) {
            current = value;
        }

        @Override
        public void close() {
            reporter.shutdownNow();
        }
    }

    private static void usage() {
        System.out.println("CertificateEmitter [--phase=roots|reduced-pairs|inverse-reconstruction|all] [--partitions=FIRST-LAST]" + " [--reduced-pairs=FIRST-LAST] [--database=PATH] [--work=PATH] [--source-db=PATH]" + " [--resume-work=PATH (requires --phase=inverse-reconstruction)]");
    }

    record Options(Path database, Path work, Path td16, Path resumeWork, String phase, int firstPartition, int lastPartition, int firstReducedPairType, int lastReducedPairType, boolean help) {

        static Options parse(final String[] args, final Path root) {
            Path database = Path.of(System.getProperty("td18.certificateDb", root.resolve("certificates").toString()));
            Path work = root.resolve("emitter/target/sorting-certificate-emission-" + ProcessHandle.current().pid() + "-" + System.nanoTime());
            Path td16 = null, resumeWork = null;
            String phase = "all";
            boolean help = false;
            int first = 1, last = ThreeTranspositionReductionRule.ROOT_PARTITIONS, firstReducedPairType = 1, lastReducedPairType = ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES;
            for (final String arg : args) {
                if (arg.equals("--help")) {
                    help = true;
                } else if (arg.startsWith("--phase=")) {
                    phase = arg.substring(8);

                } else if (arg.startsWith("--database=")) {
                    database = Path.of(arg.substring(11));
                } else if (arg.startsWith("--work=")) {
                    work = Path.of(arg.substring(7));
                } else if (arg.startsWith("--resume-work=")) {
                    resumeWork = Path.of(arg.substring(14));
                } else if (arg.startsWith("--source-db=")
                        || arg.startsWith("--td16-db=")
                        || arg.startsWith("--td18-db=")
                        || arg.startsWith("--td14-db=")) {
                    td16 = Path.of(arg.substring(arg.indexOf('=') + 1));
                } else if (arg.startsWith("--partitions=")) {
                    final int[] r = range(arg.substring(13), ThreeTranspositionReductionRule.ROOT_PARTITIONS);
                    first = r[0];
                    last = r[1];
                } else if (arg.startsWith("--reduced-pairs=")) {
                    final int[] r = range(arg.substring(16), ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES);
                    firstReducedPairType = r[0];
                    lastReducedPairType = r[1];
                } else {
                    throw new IllegalArgumentException("Unknown argument: " + arg);
                }
            }
            if (!List.of("roots", "reduced-pairs", "inverse-reconstruction", "all").contains(phase)) {
                throw new IllegalArgumentException("Invalid emission phase");
            }
            if (resumeWork != null
                    && (!phase.equals("inverse-reconstruction")
                    || first != 1
                    || last != ThreeTranspositionReductionRule.ROOT_PARTITIONS
                    || firstReducedPairType != 1
                    || lastReducedPairType != ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES
                    || td16 != null)) {
                throw new IllegalArgumentException("Resume requires --phase=inverse-reconstruction without ranges or a TD(16) import");
            }

            return new Options(database.toAbsolutePath().normalize(),
                    work.toAbsolutePath().normalize(),
                    td16 == null ? null : td16.toAbsolutePath().normalize(),
                    resumeWork == null ? null : resumeWork.toAbsolutePath().normalize(),
                    phase,
                    first,
                    last,
                    firstReducedPairType,
                    lastReducedPairType,
                    help);
        }

        private static int[] range(final String value, final int maximum) {
            final String[] fields = value.split("-", -1);
            if (fields.length != 2) {
                throw new IllegalArgumentException("Expected FIRST-LAST range");
            }

            final int first = Integer.parseInt(fields[0]), last = Integer.parseInt(fields[1]);
            if (first < 1 || first > last || last > maximum) {
                throw new IllegalArgumentException("Invalid range");
            }

            return new int[] { first, last };
        }

        boolean roots() {
            return phase.equals("roots") || phase.equals("all");
        }

        boolean reducedPairs() {
            return phase.equals("reduced-pairs") || phase.equals("all");
        }

        boolean inverseCoverage() {
            return phase.equals("inverse-reconstruction") || phase.equals("all");
        }

        boolean includesPartition(final int n) {
            return firstPartition <= n && n <= lastPartition;
        }

        boolean includesReducedPairType(final int n) {
            return firstReducedPairType <= n && n <= lastReducedPairType;
        }
    }
}
