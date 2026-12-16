package br.unb.cic.td18.reduction;

import lombok.val;
import static br.unb.cic.td18.reduction.ThreeTranspositionReduction.*;

/** Helpers used only by the test suite. */
public final class ThreeTranspositionReductionTestSupport {
    private ThreeTranspositionReductionTestSupport() {}

    public static boolean admitsReductionOrKnownBound(final int[] omega, final int[] beta) {
        // Validates fixed-point-free input arrays.
        CyclicTargetTranspositions.transpositionsWithGainAtLeastTwo(omega, beta);
        if (!CyclicTargetTranspositionsTestSupport.isRealizable(omega, beta)) {
            throw new IllegalArgumentException("Expected a valid cyclic-target pair");
        }

        return admitsReductionOrKnownBoundUnchecked(omega, beta, false);
    }
}
