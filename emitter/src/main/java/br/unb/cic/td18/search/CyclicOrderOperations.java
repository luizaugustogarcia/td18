package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.Cycle;
import lombok.val;

import java.util.Arrays;
import java.util.Collection;

/**
 * Cyclic-order operations shared by canonicalization and witness replay.
 */
public final class CyclicOrderOperations {

    private CyclicOrderOperations() {
    }

    public static Cycle[] cycleIndex(final Collection<Cycle> cycles, final Cycle beta) {
        val result = new Cycle[beta.size()];
        for (val cycle : cycles) {
            for (val symbol : cycle.getSymbols()) {
                result[symbol] = cycle;
            }
        }

        return result;
    }

    public static boolean areSymbolsInCyclicOrder(final Cycle cycle, final int... symbols) {
        if (symbols.length <= 1) {
            return true;
        }

        val indexes = cycle.getSymbolIndexes();
        var wraps = 0;
        for (var index = 0; index < symbols.length; index++) {
            val current = indexes[symbols[index]];
            val next = indexes[symbols[(index + 1) % symbols.length]];
            if (current > next && ++wraps > 1) {
                return false;
            }
        }

        return true;
    }

    public static boolean isOriented(final Cycle beta, final Cycle cycle) {
        return !areSymbolsInCyclicOrder(beta.getInverse(), cycle.getSymbols());
    }

}
