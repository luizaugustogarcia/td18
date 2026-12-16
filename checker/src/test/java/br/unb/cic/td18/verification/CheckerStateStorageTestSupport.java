package br.unb.cic.td18.verification;

import br.unb.cic.td18.certificate.CertificateCodec;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.runtime.BoundedTasks;
import br.unb.cic.td18.runtime.CheckerParallelism;
import lombok.val;
import org.rocksdb.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Consumer;
import java.util.function.Function;
import static br.unb.cic.td18.verification.CheckerStateStorage.*;

/** Helpers used only by the test suite. */
public final class CheckerStateStorageTestSupport {
    private CheckerStateStorageTestSupport() {}

    public static boolean contains(CheckerStateStorage self, final State state) {
        if (CheckerStateStorageTestSupport.knownSize(self) < 0) {
            throw new IllegalStateException("Membership requires a sealed checker set");
        }

        try {
            return self.database.get(CheckerStateStorageTestSupport.encode(state)) != null;
        } catch (final org.rocksdb.RocksDBException failure) {
            throw new IllegalStateException(failure);
        }
    }

    public static byte[] encode(final State state) {
        return DirectStateKey.encode(state.pair(), state.allowance());
    }

    public static long knownSize(CheckerStateStorage self) {
        return self.size;
    }

    public static void forEach(CheckerStateStorage self, final Consumer<State> consumer) {
        final long expected = self.prepareScan();
        long scanned = 0;
        val scannedCount = new AtomicLong();

        try (val progress = new CheckerStateProgress("State inventory " + self.stagingDirectory.getParent().getFileName() + " scan",
                expected,
                scannedCount::get);
            val reads = new ReadOptions().setFillCache(false);
            val iterator = self.database.newIterator(reads)) {
            for (iterator.seekToFirst(); iterator.isValid(); iterator.next()) {
                consumer.accept(CheckerStateStorage.decode(iterator.key(), iterator.value()));
                scanned = Math.addExact(scanned, 1);
                if ((scanned & 4095) == 0) {
                    scannedCount.set(scanned);
                }
            }

            iterator.status();
            scannedCount.set(scanned);
        } catch (final RocksDBException failure) {
            throw new IllegalStateException("Cannot scan reconstruction states", failure);
        }
        if (expected >= 0 && scanned != expected) {
            throw new IllegalStateException("Reconstruction scan missed states");
        }
        synchronized (self) {
            self.size = scanned;
        }
    }

    public static void forEachBatch(CheckerStateStorage self, final Consumer<List<State>> consumer) {
        final int limit = CheckerStateStorage.lookupBatchSize();
        val batch = new ArrayList<State>(limit);
        CheckerStateStorageTestSupport.forEach(self, state -> {
            batch.add(state);
            if (batch.size() == limit) {
                consumer.accept(List.copyOf(batch));
                batch.clear();
            }
        });
        if (!batch.isEmpty()) {
            consumer.accept(List.copyOf(batch));
        }
    }
}
