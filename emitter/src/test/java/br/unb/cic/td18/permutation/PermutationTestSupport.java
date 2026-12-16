package br.unb.cic.td18.permutation;

import java.io.Serializable;
import static br.unb.cic.td18.permutation.Permutation.*;

/** Helpers used only by the test suite. */
public final class PermutationTestSupport {
    private PermutationTestSupport() {}

    public static MulticyclePermutation times(Permutation self, final Permutation rightOperand) {
        return PermutationGroupsTestSupport.computeProduct(true, self, rightOperand);
    }
}
