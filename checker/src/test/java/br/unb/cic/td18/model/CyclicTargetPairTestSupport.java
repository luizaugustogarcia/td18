package br.unb.cic.td18.model;

import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import java.util.Optional;
import static br.unb.cic.td18.model.CyclicTargetPair.*;

/** Helpers used only by the test suite. */
public final class CyclicTargetPairTestSupport {
    private CyclicTargetPairTestSupport() {}

    public static CyclicTargetPair newCyclicTargetPair(final MulticyclePermutation omega, final Cycle beta, final Cycle rho) {
        CyclicTargetPair self = new CyclicTargetPair(omega, beta, rho, false, true);
        return self;
    }

    public static Optional<CyclicTargetPair> from(final CyclicTargetCandidate candidate) {
        if (!CyclicTargetCandidateTestSupport.isRealizable(candidate)) {
            return Optional.empty();
        }

        return Optional.of(CyclicTargetPairTestSupport.newCyclicTargetPair(candidate.getAlgebraicPermutation(), candidate.getCurrentCycle(), candidate.getProduct().asNCycle()));
    }

    public static boolean isRealizable(CyclicTargetPair self) {
        return true;
    }

    public static Optional<CyclicTargetPair> asCyclicTargetPair(CyclicTargetPair self) {
        return Optional.of(self);
    }

    public static CyclicTargetPair requireCyclicTargetPair(CyclicTargetPair self) {
        return self;
    }
}
