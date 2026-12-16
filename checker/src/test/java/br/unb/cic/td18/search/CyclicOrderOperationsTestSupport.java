package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.Cycle;
import lombok.val;
import java.util.Arrays;
import java.util.Collection;
import static br.unb.cic.td18.search.CyclicOrderOperations.*;

/** Helpers used only by the test suite. */
public final class CyclicOrderOperationsTestSupport {
    private CyclicOrderOperationsTestSupport() {}

    public static byte[] applyTransposition(final byte[] beta, final int i, final int j, final int k) {
        final byte[] result = Arrays.copyOf(beta, beta.length);
        System.arraycopy(beta, j, result, i, k - j);
        System.arraycopy(beta, i, result, i + k - j, j - i);

        return result;
    }
}
