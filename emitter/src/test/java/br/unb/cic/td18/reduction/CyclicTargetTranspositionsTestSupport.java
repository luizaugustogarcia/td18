package br.unb.cic.td18.reduction;

import lombok.val;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import static br.unb.cic.td18.reduction.CyclicTargetTranspositions.*;

/** Helpers used only by the test suite. */
public final class CyclicTargetTranspositionsTestSupport {
    private CyclicTargetTranspositionsTestSupport() {}

    public static boolean isTotallyUnoriented(final int[] omega, final int[] beta) {
        validateArrays(omega, beta);
        return CyclicTargetTranspositionsTestSupport.isTotallyUnorientedUnchecked(omega, beta);
    }

    public static boolean isTotallyUnorientedUnchecked(final int[] omega, final int[] beta) {
        final int[] positions = positions(beta);
        val seen = new boolean[omega.length];
        for (int start = 0; start < omega.length; start++) {
            if (seen[start]) {
                continue;
            }

            int length = 0;
            int increasingEdges = 0;
            int x = start;
            do {
                seen[x] = true;

                final int y = omega[x];
                if (positions[y] > positions[x]) {
                    increasingEdges++;
                }

                length++;
                x = y;
            } while (x != start);
            // A cycle of length >=3 follows reverse beta order iff precisely
            // one of its directed edges increases the linear beta position.
            if (length >= 3 && increasingEdges != 1) {
                return false;
            }
        }

        return true;
    }

    public static boolean isRealizable(final int[] omega, final int[] beta) {
        if (omega.length == 0) {
            return true;
        }

        val target = new int[omega.length];
        for (int i = 0; i < beta.length; i++) {
            target[beta[i]] = omega[beta[(i + 1) % beta.length]];
        }

        int x = 0;
        int length = 0;
        do {
            x = target[x];
            length++;
        } while (x != 0 && length < target.length);

        return x == 0 && length == target.length;
    }
}
