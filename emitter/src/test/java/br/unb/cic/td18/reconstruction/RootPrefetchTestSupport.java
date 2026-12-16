package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import lombok.val;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BiPredicate;
import java.util.function.Function;
import static br.unb.cic.td18.reconstruction.RootPrefetch.*;

/** Helpers used only by the test suite. */
public final class RootPrefetchTestSupport {
    private RootPrefetchTestSupport() {}

    public static RootPrefetch newRootPrefetch(final int gpuWorkers, final BiPredicate<CyclicTargetPair, Integer> gpu, final int queueBatches, final int seenKeys) {
        RootPrefetch self = new RootPrefetch(gpuWorkers, gpu, queueBatches, seenKeys, null);
        return self;
    }
}
