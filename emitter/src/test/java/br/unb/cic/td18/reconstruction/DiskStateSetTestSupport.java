package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.certificate.CertificateCodec;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.runtime.BoundedTasks;
import br.unb.cic.td18.runtime.DatabaseWriteBatching;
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
import static br.unb.cic.td18.reconstruction.DiskStateSet.*;

/** Helpers used only by the test suite. */
public final class DiskStateSetTestSupport {
    private DiskStateSetTestSupport() {}

    public static DiskStateSet openSealed(final Path directory, final long expectedCount) {
        if (expectedCount < 0) {
            throw new IllegalArgumentException("Nonnegative checkpoint count required");
        }

        return new DiskStateSet(directory, true, expectedCount, null);
    }

    public static void forEach(DiskStateSet self, final Consumer<State> consumer) {
        final long expected = self.prepareScan();
        long scanned = 0;
        val scannedCount = new AtomicLong();

        try (val progress = new ReconstructionProgress("State inventory " + self.stagingDirectory.getParent().getFileName() + " scan",
                expected,
                scannedCount::get);
            val reads = new ReadOptions().setFillCache(false);
            val iterator = self.database.newIterator(reads)) {
            for (iterator.seekToFirst(); iterator.isValid(); iterator.next()) {
                consumer.accept(DiskStateSet.decode(iterator.key(), iterator.value()));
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
}
