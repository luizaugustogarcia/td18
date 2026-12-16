package br.unb.cic.td18.search;

import br.unb.cic.td18.certificate.SortingCertificate;
import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import lombok.val;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import static br.unb.cic.td18.search.CpuPrefixSearch.*;

/** Helpers used only by the test suite. */
public final class CpuPrefixSearchTestSupport {
    private CpuPrefixSearchTestSupport() {}

    public static Optional<SortingCertificate> search(final CyclicTargetPair pair, final int allowance, final int maximumDepth, final int maximumTriples) {
        return CpuPrefixSearch.search(pair, allowance, maximumDepth, maximumTriples, Long.MAX_VALUE);
    }
}
