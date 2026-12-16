package br.unb.cic.td18.reduction;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import static br.unb.cic.td18.reduction.RetainedRootGenerator.*;

/** Helpers used only by the test suite. */
public final class RetainedRootGeneratorTestSupport {
    private RetainedRootGeneratorTestSupport() {}

    public static long direct(RetainedRootGenerator.Counts self) {
            return Math.subtractExact(Math.addExact(self.unoriented(), self.oriented()), self.supportCleared());
        }

    public static Counts count(final int[] partition, final int workers, final LongAdder progress) throws Exception {
        return generateConcurrently(partition, workers, progress, null, () -> {
        });
    }

    public static Counts generate(final int[] partition, final int workers, final Runnable cancellation, final Consumer<CyclicTargetPair> output) throws Exception {
        return RetainedRootGenerator.generate(partition, workers, new LongAdder(), cancellation, output);
    }
}
