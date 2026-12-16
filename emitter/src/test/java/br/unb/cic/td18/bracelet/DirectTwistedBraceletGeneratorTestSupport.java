package br.unb.cic.td18.bracelet;

import br.unb.cic.td18.base.GpuDeviceLayout;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import static br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator.*;

/** Helpers used only by the test suite. */
public final class DirectTwistedBraceletGeneratorTestSupport {
    private DirectTwistedBraceletGeneratorTestSupport() {}

    public static void generateRepresentatives(final int[] partition, final boolean[] orientedByPart, final Consumer<CyclicTargetPair> consumer) {
        DirectTwistedBraceletGeneratorTestSupport.generateRepresentatives(partition, orientedByPart, DirectTwistedBraceletGenerator.NO_CANCELLATION_CHECK, consumer);
    }

    public static void generateRepresentatives(final int[] partition, final boolean[] orientedByPart, final Runnable cancellationCheck, final Consumer<CyclicTargetPair> consumer) {
        validate(partition, orientedByPart);
        DirectTwistedBraceletGeneratorTestSupport.generate(new Generator(normalizedSpecs(partition, orientedByPart),
                consumer,
                null,
                null,
                cancellationCheck));
    }

    public static long countRepresentatives(final int[] partition, final boolean[] orientedByPart) {
        validate(partition, orientedByPart);

        final long[] count = { 0 };
        DirectTwistedBraceletGeneratorTestSupport.generate(new Generator(normalizedSpecs(partition, orientedByPart),
                null,
                null,
                () -> count[0]++,
                DirectTwistedBraceletGenerator.NO_CANCELLATION_CHECK));

        return count[0];
    }

    public static long countRepresentativesConcurrently(final int[] partition, final boolean[] orientedByPart) {
        val count = new LongAdder();
        generateConcurrently(partition,
                orientedByPart,
                DirectTwistedBraceletGenerator.NO_CANCELLATION_CHECK,
                null,
                count::increment);

        return count.sum();
    }

    public static void generateWords(final int[] partition, final boolean[] orientedByPart, final Consumer<int[]> consumer) {
        validate(partition, orientedByPart);
        DirectTwistedBraceletGeneratorTestSupport.generate(new Generator(normalizedSpecs(partition, orientedByPart),
                null,
                consumer,
                null,
                DirectTwistedBraceletGenerator.NO_CANCELLATION_CHECK));
    }

    public static void generate(DirectTwistedBraceletGenerator.Generator self) {
            self.cancellationCheck.run();
            if (!self.beginGeneration()) {
                return;
            }

            self.generateBracelets(2, 1, 1, 2, 1, false);
            DirectTwistedBraceletGeneratorTestSupport.endGeneration(self);
        }

    public static void endGeneration(DirectTwistedBraceletGenerator.Generator self) {
            self.restoreComparisons(0);
            self.removePlacement(0, 0);
            self.removeBlock();
            if (self.remaining[0] == 0) {
                self.listAdd(0);
            }

            self.remaining[0]++;
        }
}
