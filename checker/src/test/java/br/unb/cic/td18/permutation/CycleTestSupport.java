package br.unb.cic.td18.permutation;

import lombok.Getter;
import lombok.val;
import java.util.Arrays;
import static br.unb.cic.td18.permutation.Cycle.*;

/** Helpers used only by the test suite. */
public final class CycleTestSupport {
    private CycleTestSupport() {}

    public static Cycle of(final String cycle) {
        val strSymbols = cycle.replace("(", "").replace(")", "").split(",|\\s");
        val symbols = new int[strSymbols.length];
        for (var i = 0; i < strSymbols.length; i++) {
            val strSymbol = strSymbols[i];
            symbols[i] = Integer.parseInt(strSymbol);
        }

        return Cycle.of(symbols);
    }

    public static int getNorm(Cycle self) {
        return self.size() - 1;
    }

    public static int pow(Cycle self, final int a, final int power) {
        return self.symbols[Math.floorMod(self.symbolIndexes[a] + power, self.symbols.length)];
    }

    public static int getK(Cycle self, final int a, final int b) {
        val aIndex = self.indexOf(a);
        val bIndex = self.indexOf(b);

        if (bIndex >= aIndex) {
            return bIndex - aIndex;
        }

        return (self.symbols.length - aIndex) + bIndex;
    }

    public static int getNumberOfEvenCycles(Cycle self) {
        return self.size() % 2;
    }

    public static boolean isLong(Cycle self) {
        return self.size() > 3;
    }
}
