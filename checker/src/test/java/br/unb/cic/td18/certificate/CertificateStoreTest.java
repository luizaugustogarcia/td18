package br.unb.cic.td18.certificate;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.rocksdb.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CertificateStoreTest {

    static {
        RocksDB.loadLibrary();
    }

    private static final CyclicTargetPair PAIR = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));

    private static void database(final Path path, final byte[] value, final boolean marker) throws Exception {
        try (val options = new DBOptions().setCreateIfMissing(true).setCreateMissingColumnFamilies(true);
            val first = new ColumnFamilyOptions();
            val second = new ColumnFamilyOptions()) {
            val handles = new ArrayList<ColumnFamilyHandle>();

            try (val db = RocksDB.open(options,
                    path.toString(),
                    List.of(new ColumnFamilyDescriptor(RocksDB.DEFAULT_COLUMN_FAMILY, first),
                            new ColumnFamilyDescriptor("obstructions".getBytes(StandardCharsets.UTF_8), second)),
                    handles);
                val writes = new WriteOptions().setDisableWAL(true);
                val flush = new FlushOptions().setWaitForFlush(true)) {
                if (marker) {
                    db.put(handles.get(0),
                            writes,
                            "td18-schema".getBytes(StandardCharsets.UTF_8),
                            "joint-selection-v3".getBytes(StandardCharsets.UTF_8));
                }
                if (value != null) {
                    db.put(handles.get(0), writes, CertificateCodecTestSupport.keyFor(PAIR), value);
                }

                db.flush(flush, handles);
                handles.forEach(ColumnFamilyHandle::close);
            }
        }
    }

    @Test
    void acceptsReplayedWitness(@TempDir final Path path) throws Exception {
        database(path.resolve("db"),
                CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.complete(List.of(Cycle.of(0, 1, 2)))),
                true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertEquals(1, CertificateStoreTestSupport.require(store, PAIR, 1).size());

            val missing = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2, 3, 4)), Cycle.of(0, 1, 2, 3, 4));
            assertArrayEquals(new boolean[] { true, false, true }, store.findAll(List.of(PAIR, missing, PAIR), 1));
            assertArrayEquals(new boolean[] { false, false }, store.findAll(List.of(PAIR, missing), 0));
            assertFalse(CertificateStoreTestSupport.hasObstruction(store, PAIR));
        }
    }

    @Test
    void zeroMoveClosureIsPresentAndItsDiameterConsumesBudget(@TempDir final Path path) throws Exception {
        database(path.resolve("db"), CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.closure(List.of())), true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertTrue(CertificateStoreTestSupport.find(store, PAIR, 0).isEmpty());
            assertTrue(CertificateStoreTestSupport.find(store, PAIR, 1).isPresent());
            assertTrue(CertificateStoreTestSupport.require(store, PAIR, 1).isEmpty());
        }
    }

    @Test
    void invalidResultKindIsRejected(@TempDir final Path path) throws Exception {
        database(path.resolve("db"), new byte[] { 2, 0 }, true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertThrows(IllegalArgumentException.class, () -> CertificateStoreTestSupport.find(store, PAIR, 10));
            assertThrows(IllegalArgumentException.class, () -> store.findAll(List.of(PAIR), 10));
        }
    }

    @Test
    void longerValidWitnessIsUnavailableAtSmallerBudget(@TempDir final Path path) throws Exception {
        database(path.resolve("db"),
                CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.complete(List.of(Cycle.of(0, 1, 2), Cycle.of(1, 0, 2), Cycle.of(0, 1, 2)))),
                true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertTrue(CertificateStoreTestSupport.find(store, PAIR, 1).isEmpty());
            assertEquals(3, CertificateStoreTestSupport.require(store, PAIR, 3).size());
        }
    }

    @Test
    void malformedWitnessFailsEvenAboveRequestedBudget(@TempDir final Path path) throws Exception {
        database(path.resolve("db"),
                CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.complete(List.of(Cycle.of(0, 1, 2), Cycle.of(1, 0, 2)))),
                true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertThrows(IllegalArgumentException.class, () -> CertificateStoreTestSupport.find(store, PAIR, 1));
            assertThrows(IllegalArgumentException.class, () -> store.findAll(List.of(PAIR), 1));
        }
    }

    @Test
    void lookupReplaysInTheCanonicalFrameForRotatedCurrentCycles(@TempDir final Path path) throws Exception {
        database(path.resolve("db"),
                CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.complete(List.of(Cycle.of(0, 1, 2)))),
                true);

        val rotated = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(1, 2, 0));
        val decoded = CertificateCodec.pairForKey(CertificateCodecTestSupport.keyFor(PAIR), 3);
        val missing = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2, 3, 4)), Cycle.of(0, 1, 2, 3, 4));

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertEquals(List.of(Cycle.of(0, 1, 2)), CertificateStoreTestSupport.require(store, rotated, 1));
            assertArrayEquals(new boolean[] { true, true, false }, store.findAll(List.of(rotated, decoded, missing), 1));
        }
    }

    @Test
    void projectMaximumIsValidatedBeforeRequestedBudgetComparison(@TempDir final Path path) throws Exception {
        val transpositions = new ArrayList<Cycle>();
        for (int i = 0; i < 5; i++) {
            transpositions.add(Cycle.of(0, 1, 2));
            transpositions.add(Cycle.of(1, 0, 2));
        }

        // Ten moves return to PAIR, whose nonfixed remainder requires one more move.
        database(path.resolve("db"), CertificateCodecTestSupport.resultFor(SortingCertificateTestSupport.closure(transpositions)), true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertThrows(IllegalArgumentException.class, () -> CertificateStoreTestSupport.find(store, PAIR, 20));
            assertThrows(IllegalArgumentException.class, () -> store.findAll(List.of(PAIR), 20));
        }
    }

    @Test
    void missingWitnessIsNotInventedFromInventory(@TempDir final Path path) throws Exception {
        database(path.resolve("db"), null, true);

        try (val store = new CertificateStore(path.resolve("db"))) {
            assertTrue(CertificateStoreTestSupport.find(store, PAIR, 10).isEmpty());
            assertThrows(IllegalStateException.class, () -> CertificateStoreTestSupport.require(store, PAIR, 10));
        }
    }

    @Test
    void rejectsMissingFormatMarker(@TempDir final Path path) throws Exception {
        database(path.resolve("db"), null, false);
        assertThrows(IllegalStateException.class, () -> new CertificateStore(path.resolve("db")));
    }
}
