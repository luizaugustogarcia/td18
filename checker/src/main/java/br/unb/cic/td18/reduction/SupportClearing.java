package br.unb.cic.td18.reduction;

import br.unb.cic.td18.model.CyclicTargetPair;
import lombok.val;

/**
 * Local support-clearing powers within the allowance listed in the paper.
 */
public final class SupportClearing {

    private SupportClearing() {
    }

    public static boolean isSettledBySupportClearing(final CyclicTargetPair pair) {
        return supportClearedCycleLength(pair) != 0;
    }

    public static int supportClearedCycleLength(final CyclicTargetPair pair) {
        if (pair.getCurrentCycle().size() != 19) {
            return 0;
        }
        if (CyclicTargetTranspositions.fixedSymbolCount(CyclicTargetTranspositions.algebraicImages(pair)) != 0) {
            throw new IllegalArgumentException("Support-clearing roots require 19 nonfixed symbols");
        }

        int smallest = Integer.MAX_VALUE;
        for (val cycle : pair.getAlgebraicPermutation()) {
            final int length = cycle.size();
            final int[] powers = switch(length) {
                case 7 ->
                    new int[] { 4 };
                case 9 ->
                    new int[] { 7 };
                case 11 ->
                    new int[] { 6 };
                case 13 ->
                    new int[] { 7, 10, 11 };
                default ->
                    new int[0];
            };
            if (powers.length == 0) {
                continue;
            }

            val support = new int[length];
            int at = 0;
            val member = new boolean[19];
            for (final int symbol : cycle.getSymbols()) {
                member[symbol] = true;
            }
            for (final int symbol : pair.getCurrentCycle().getSymbols()) {
                if (member[symbol]) {
                    support[at++] = symbol;
                }
            }
            for (final int power : powers) {
                boolean match = true;
                for (int i = 0; i < length; i++) {
                    if (pair.getAlgebraicPermutation().image(support[i]) != support[(i + power) % length]) {
                        match = false;
                        break;
                    }
                }
                if (match) {
                    if ((length + 1) / 2 + KnownDiameters.knownDiameter(19 - length) > 10) {
                        throw new IllegalStateException("Unsupported clearing budget");
                    }

                    smallest = Math.min(smallest, length);
                }
            }
        }

        return smallest == Integer.MAX_VALUE ? 0 : smallest;
    }
}
