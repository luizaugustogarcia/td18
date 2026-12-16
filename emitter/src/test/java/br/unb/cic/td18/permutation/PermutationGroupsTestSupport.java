package br.unb.cic.td18.permutation;

import lombok.val;
import java.io.Serializable;
import java.util.Arrays;
import static br.unb.cic.td18.permutation.PermutationGroups.*;

/** Helpers used only by the test suite. */
public final class PermutationGroupsTestSupport {
    private PermutationGroupsTestSupport() {}

    public static MulticyclePermutation computeProduct(final Permutation... permutations) {
        return PermutationGroupsTestSupport.computeProduct(true, permutations);
    }

    public static MulticyclePermutation computeProduct(final boolean include1Cycle, final Permutation... p) {
        var n = 0;
        for (val p1 : p) {
            if (p1 instanceof Cycle) {
                n = Math.max(((Cycle) p1).getMaxSymbol(), n);
            } else {
                for (val c : ((MulticyclePermutation) p1)) {
                    n = Math.max(c.getMaxSymbol(), n);
                }
            }
        }

        return PermutationGroups.computeProduct(include1Cycle, n + 1, p);
    }
}
