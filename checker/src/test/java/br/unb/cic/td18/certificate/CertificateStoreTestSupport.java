package br.unb.cic.td18.certificate;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.runtime.CheckerParallelism;
import lombok.val;
import org.rocksdb.ColumnFamilyDescriptor;
import org.rocksdb.ColumnFamilyHandle;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.DBOptions;
import org.rocksdb.Options;
import org.rocksdb.ReadOptions;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;
import static br.unb.cic.td18.certificate.CertificateStore.*;

/** Helpers used only by the test suite. */
public final class CertificateStoreTestSupport {
    private CertificateStoreTestSupport() {}

    public static Optional<List<Cycle>> find(CertificateStore self, final CyclicTargetPair pair, final int allowance) {
        if (allowance < 0) {
            throw new IllegalArgumentException("Negative move budget");
        }

        final byte[] key = CertificateCodec.canonicalKeyFor(pair);
        final byte[] value = CertificateStoreTestSupport.get(self, self.handles.get(0), key);
        if (value == null) {
            return Optional.empty();
        }

        val result = CertificateCodec.decodeResult(value);
        // Replay stored data even when the derived bound exceeds the requested budget.
        val canonical = CertificateStore.pairForReplay(pair, key);
        final int required = CertificateValidator.validatedRequiredAllowance(canonical, result, CertificateStore.obligationAllowance(canonical.getCurrentCycle().size()));

        return required <= allowance ? Optional.of(result.transpositions()) : Optional.empty();
    }

    public static List<Cycle> require(CertificateStore self, final CyclicTargetPair pair, final int allowance) {
        return CertificateStoreTestSupport.find(self, pair, allowance).orElseThrow(() -> new IllegalStateException("Missing sorting certificate: classKey=" + pair.extendedToricClassKey() + ", maximumMoves=" + allowance));
    }

    public static boolean hasObstruction(CertificateStore self, final CyclicTargetPair pair) {
        final byte[] value = CertificateStoreTestSupport.get(self, self.handles.get(1), CertificateCodec.canonicalKeyFor(pair));
        if (value != null && value.length != 0) {
            throw new IllegalStateException("An obstruction must have an empty value");
        }

        return value != null;
    }

    public static byte[] get(CertificateStore self, final ColumnFamilyHandle family, final byte[] key) {
        try {
            return self.database.get(family, self.reads, key);
        } catch (final RocksDBException failure) {
            throw new IllegalStateException("Cannot read certificate", failure);
        }
    }
}
