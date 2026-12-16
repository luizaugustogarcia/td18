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

    public static MulticyclePermutation newMulticyclePermutation(final Cycle cycle) {
        MulticyclePermutation self = new MulticyclePermutation();
        self.add(cycle);
        return self;
    }

    public static boolean isIdentity(MulticyclePermutation self) {
        return self.isEmpty() || (self.stream().filter((cycle) -> cycle.size() == 1).count() == self.size());
    }

    public static int getNumberOfSymbols(MulticyclePermutation self) {
        return self.symbols.size();
    }

    public static int getMaxSymbol(MulticyclePermutation self) {
        return self.symbols.stream().max(Comparator.comparing(Function.identity())).orElse(-1);
    }
}
