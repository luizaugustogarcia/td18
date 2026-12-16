package br.unb.cic.td18.permutation;

import lombok.Getter;
import lombok.val;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import static br.unb.cic.td18.permutation.MulticyclePermutation.*;

/** Helpers used only by the test suite. */
public final class MulticyclePermutationTestSupport {
    private MulticyclePermutationTestSupport() {}

    public static MulticyclePermutation newMulticyclePermutation(final String permutation) {
        MulticyclePermutation self = new MulticyclePermutation();
        MulticyclePermutationTestSupport.of(self, permutation);
        return self;
    }

    public static byte[] getOneLineNotation(MulticyclePermutation self) {
        if (self.oneLineNotation == null) {
            self.oneLineNotation = MulticyclePermutationTestSupport.oneLineNotation(self);
        }

        return self.oneLineNotation;
    }

    public static byte[] oneLineNotation(final Collection<Cycle> omega) {
        // assumption: beta is always CANONICAL_BETA_BYTE i.e. omega is in standard form
        val numberOfSymbols = omega.stream().mapToInt(Cycle::size).sum();
        val result = Arrays.copyOf(MulticyclePermutation.CANONICAL_BETA_BYTE[numberOfSymbols], numberOfSymbols);
        for (val cycle : omega) {
            val symbols = cycle.getSymbols();
            for (final int symbol : symbols) {
                val symbolIndex = (symbol);
                result[symbolIndex] = (byte) cycle.image(symbolIndex);
            }
        }

        return result;
    }

    public static void of(MulticyclePermutation self, final String permutation) {
        val cyclePattern = Pattern.compile("\\(([^\\(\\)]*?)\\)");
        if (!permutation.contains("(")) {
            self.add(CycleTestSupport.of(permutation));
        } else {
            val matcher = cyclePattern.matcher(permutation);
            while (matcher.find()) {
                self.add(CycleTestSupport.of(matcher.group(1)));
            }
        }
    }

    public static MulticyclePermutation getInverse(MulticyclePermutation self) {
        val permutation = new MulticyclePermutation();

        self.forEach((cycle) -> permutation.add(cycle.getInverse()));

        return permutation;
    }

    public static int getNumberOfSymbols(MulticyclePermutation self) {
        return self.symbols.size();
    }
}
