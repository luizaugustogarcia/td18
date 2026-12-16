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
import static br.unb.cic.td18.search.TranspositionSequenceSearch.*;

/** Helpers used only by the test suite. */
public final class TranspositionSequenceSearchTestSupport {
    private TranspositionSequenceSearchTestSupport() {}

    public static SearchResult search(final CyclicTargetPair input, final int allowance) {
        return TranspositionSequenceSearchTestSupport.search(input, allowance, CpuPrefixSearch.DEFAULT_DEPTH, Long.MAX_VALUE, TranspositionSequenceSearch::dispatchGpu);
    }

    public static SearchResult searchGpu(final CyclicTargetPair input, final int allowance) {
        return TranspositionSequenceSearchTestSupport.searchReconstructedGpu(input, allowance, TranspositionSequenceSearch::dispatchGpu);
    }

    public static SearchResult searchCpu(final CyclicTargetPair input, final int allowance, final long maximumMillis) {
        if (maximumMillis < 0) {
            throw new IllegalArgumentException("CPU prefix timeout cannot be negative");
        }

        return TranspositionSequenceSearchTestSupport.search(input, allowance, 5, Math.multiplyExact(maximumMillis, 1_000_000L), null);
    }

    public static SearchResult searchReconstructedGpu(final CyclicTargetPair input, final int allowance, final TimedGpuSearch dispatcher) {
        return TranspositionSequenceSearch.searchReconstructedGpu(input, allowance, dispatcher, true);
    }

    public static SearchResult searchGpuPrefetch(final CyclicTargetPair input, final int allowance, final TimedGpuSearch dispatcher) {
        return TranspositionSequenceSearch.searchGpuPrefetch(input, allowance, dispatcher, true);
    }

    public static SearchResult searchGpu(final CyclicTargetPair input, final int allowance, final GpuSearch dispatcher) {
        return TranspositionSequenceSearchTestSupport.search(input, allowance, CpuPrefixSearch.DEFAULT_DEPTH, -1, dispatcher);
    }

    public static SearchResult searchWithCpuPrefixTimeout(final CyclicTargetPair input, final int allowance, final long maximumMillis, final GpuSearch dispatcher) {
        if (maximumMillis < 0) {
            throw new IllegalArgumentException("CPU prefix timeout cannot be negative");
        }

        return TranspositionSequenceSearchTestSupport.search(input, allowance, CpuPrefixSearch.DEFAULT_DEPTH, Math.multiplyExact(maximumMillis, 1_000_000L), dispatcher);
    }

    public static SearchResult search(final CyclicTargetPair input, final int allowance, final int defaultCpuPrefixDepth, final long cpuPrefixNanos, final GpuSearch dispatcher) {
        return TranspositionSequenceSearch.search(input, allowance, defaultCpuPrefixDepth, cpuPrefixNanos, dispatcher, true);
    }
}
