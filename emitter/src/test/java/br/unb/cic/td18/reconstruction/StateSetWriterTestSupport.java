package br.unb.cic.td18.reconstruction;

import lombok.val;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import static br.unb.cic.td18.reconstruction.StateSetWriter.*;

/** Helpers used only by the test suite. */
public final class StateSetWriterTestSupport {
    private StateSetWriterTestSupport() {}

    public static StateSetWriter newStateSetWriter(final int capacity, final String name, final Consumer<List<byte[]>> persist, final Runnable flush) {
        StateSetWriter self = new StateSetWriter(capacity, name, persist, flush, new AtomicReference<>());
        return self;
    }
}
