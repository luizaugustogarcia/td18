package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.Cycle;
import lombok.val;
import java.util.Arrays;
import java.util.Collection;
import static br.unb.cic.td18.search.CyclicOrderOperations.*;

/** Helpers used only by the test suite. */
public final class CyclicOrderOperationsTestSupport {
    private CyclicOrderOperationsTestSupport() {}

    public static Cycle applyTransposition(final Cycle beta, final Cycle move) {
        val indexes = new int[] { beta.indexOf(move.get(0)), beta.indexOf(move.get(1)), beta.indexOf(move.get(2)) };
        java.util.Arrays.sort(indexes);

        val result = new int[beta.size()];
        System.arraycopy(beta.getSymbols(), 0, result, 0, indexes[0]);
        System.arraycopy(beta.getSymbols(),
                indexes[1],
                result,
                indexes[0],
                indexes[2] - indexes[1]);
        System.arraycopy(beta.getSymbols(),
                indexes[0],
                result,
                indexes[0] + indexes[2] - indexes[1],
                indexes[1] - indexes[0]);
        System.arraycopy(beta.getSymbols(),
                indexes[2],
                result,
                indexes[2],
                beta.size() - indexes[2]);

        return Cycle.of(result);
    }

    public static byte[] applyTransposition(final byte[] beta, final int i, final int j, final int k) {
        final byte[] result = Arrays.copyOf(beta, beta.length);
        System.arraycopy(beta, j, result, i, k - j);
        System.arraycopy(beta, i, result, i + k - j, j - i);

        return result;
    }
}
