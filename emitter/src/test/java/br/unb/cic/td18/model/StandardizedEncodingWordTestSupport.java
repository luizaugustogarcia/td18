package br.unb.cic.td18.model;

import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import java.util.IdentityHashMap;
import static br.unb.cic.td18.search.CyclicOrderOperations.areSymbolsInCyclicOrder;
import static br.unb.cic.td18.search.CyclicOrderOperations.cycleIndex;
import static br.unb.cic.td18.model.StandardizedEncodingWord.*;

/** Helpers used only by the test suite. */
public final class StandardizedEncodingWordTestSupport {
    private StandardizedEncodingWordTestSupport() {}

    public static StandardizedEncodingWord of(final int[] cycleLabels, final int[] ranks) {
        return new StandardizedEncodingWord(cycleLabels, ranks);
    }
}
