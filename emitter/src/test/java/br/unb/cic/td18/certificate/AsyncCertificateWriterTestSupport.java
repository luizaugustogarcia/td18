package br.unb.cic.td18.certificate;

import br.unb.cic.td18.reconstruction.ReconstructionProgress;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.runtime.DatabaseWriteBatching;
import lombok.val;
import org.rocksdb.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;
import static br.unb.cic.td18.certificate.AsyncCertificateWriter.*;

/** Helpers used only by the test suite. */
public final class AsyncCertificateWriterTestSupport {
    private AsyncCertificateWriterTestSupport() {}

    public static void forEachObstruction(AsyncCertificateWriter self, final Consumer<byte[]> consumer) {
        self.flush();

        try (val reads = new ReadOptions().setFillCache(false);
            val iterator = self.database.newIterator(self.obstructions, reads)) {
            for (iterator.seekToFirst(); iterator.isValid(); iterator.next()) {
                if (iterator.value().length != 0) {
                    throw new IllegalStateException("Obstruction value must be empty");
                }

                consumer.accept(iterator.key());
            }

            iterator.status();
        } catch (final RocksDBException error) {
            throw new IllegalStateException(error);
        }
    }
}
