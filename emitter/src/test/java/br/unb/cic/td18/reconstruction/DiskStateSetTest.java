package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.model.CyclicTargetPairTestSupport;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DiskStateSetTest {

    @Test
    void sealAndCloseRejectActiveGenerationWithoutOmittingItsOutput(@TempDir final Path directory) throws Exception {
        val entered = new CountDownLatch(1);
        val release = new CountDownLatch(1);
        val pair = InverseCoverageTest.pair(3);

        try (val states = new DiskStateSet(directory.resolve("states"));
            val executor = Executors.newSingleThreadExecutor()) {
            val producer = executor.submit(() -> states.addGenerated(8,
                    output -> {
                        output.accept(pair);
                        entered.countDown();

                        try {
                            if (!release.await(10, TimeUnit.SECONDS)) {
                                throw new AssertionError("Producer did not resume");
                            }
                        } catch (final InterruptedException error) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(error);
                        }
                    }));

            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS));
                assertThrows(IllegalStateException.class, states::seal);
                assertThrows(IllegalStateException.class, states::close);
            } finally {
                release.countDown();
            }

            producer.get(10, TimeUnit.SECONDS);
            assertEquals(1, states.seal());
            assertEquals(List.of(HexFormat.of().formatHex(DiskStateSet.encode(new DiskStateSet.State(pair, 8)))), keys(states));
        } finally {
            release.countDown();
        }
    }

    @Test
    void differentWriterLayoutsKeepExactlyTheSameKeys(@TempDir final Path directory) {
        val parents = new ArrayList<CyclicTargetPair>();
        InverseReconstruction.generatePredecessors(InverseCoverageTest.pair(5), 1, parents::add);

        val expected = new java.util.TreeSet<String>();
        for (int sortingAllowance = 8; sortingAllowance <= 10; sortingAllowance++) {
            for (val pair : parents) expected.add(HexFormat.of().formatHex(DiskStateSet.encode(new DiskStateSet.State(pair, sortingAllowance))));
        }

        final String oldWriters = System.getProperty("td18.reconstructionWriters");
        final String oldQueue = System.getProperty("td18.reconstructionQueueBatches");
        final String oldBuffer = System.getProperty("td18.reconstructionBufferKeys");

        try {
            System.setProperty("td18.reconstructionQueueBatches", "1");
            System.setProperty("td18.reconstructionBufferKeys", "17");
            for (final int writerCount : new int[] { 1, 3, 8 }) {
                System.setProperty("td18.reconstructionWriters", Integer.toString(writerCount));

                try (val states = new DiskStateSet(directory.resolve("writers-" + writerCount))) {
                    for (int sortingAllowance = 8; sortingAllowance <= 10; sortingAllowance++) {
                        final int transpositions = sortingAllowance;
                        states.addGenerated(transpositions,
                                output -> {
                                    for (int repetition = 0; repetition < 3; repetition++) {
                                        parents.forEach(output);
                                    }
                                });
                    }

                    assertEquals(expected.size(), states.seal());
                    assertEquals(List.copyOf(expected), keys(states));
                }
            }
        } finally {
            restore("td18.reconstructionWriters", oldWriters);
            restore("td18.reconstructionQueueBatches", oldQueue);
            restore("td18.reconstructionBufferKeys", oldBuffer);
        }
    }

    @Test
    void concurrentGeneratedBatchesMatchPerKeyInsertionAndReopen(@TempDir final Path directory) throws Exception {
        val parents = new ArrayList<CyclicTargetPair>();
        InverseReconstruction.generatePredecessors(InverseCoverageTest.pair(5), 1, parents::add);
        assertFalse(parents.isEmpty());

        val lastPair = InverseCoverageTest.pair(3);
        final String oldBuffer = System.getProperty("td18.reconstructionBufferKeys");
        final String oldGeneratedBatch = System.getProperty("td18.reconstructionGeneratedBatchKeys");
        // This test stresses producer remainders and cross-batch duplicates.
        // Keep a useful deduplication window instead of ingesting one SST per
        // repeated reference insertion; tiny writer buffers are covered above.
        System.setProperty("td18.reconstructionBufferKeys", "4096");
        System.setProperty("td18.reconstructionGeneratedBatchKeys", "1024");

        final Path batchedPath = directory.resolve("batched");
        List<String> expected;

        try {
            try (val baseline = new DiskStateSet(directory.resolve("baseline"));
                val batched = new DiskStateSet(batchedPath)) {
                for (int sortingAllowance = 8; sortingAllowance <= 10; sortingAllowance++) {
                    for (int i = 0; i < 8193; i++) {
                        baseline.add(parents.get(i % parents.size()), sortingAllowance);
                    }

                    baseline.add(lastPair, sortingAllowance);
                }

                expected = keys(baseline);

                val start = new CountDownLatch(1);

                try (val workers = Executors.newFixedThreadPool(6)) {
                    val futures = new ArrayList<Future<?>>();
                    for (int task = 0; task < 6; task++) {
                        int sortingAllowance = 8 + task % 3;
                        futures.add(workers.submit(() -> {
                            try {
                                if (!start.await(30, TimeUnit.SECONDS)) {
                                    throw new AssertionError("Workers did not start");
                                }
                            } catch (final InterruptedException failure) {
                                Thread.currentThread().interrupt();
                                throw new IllegalStateException(failure);
                            }
                            for (int first = 0; first < 8193; first += 257) {
                                final int begin = first, end = Math.min(first + 257, 8193);
                                batched.addGenerated(sortingAllowance,
                                        output -> {
                                            for (int i = begin; i < end; i++) {
                                                val pair = parents.get(i % parents.size());
                                                output.accept(i % 2 == 0 ? pair : pair.canonicalRepresentative());
                                            }
                                        });
                            }

                            // A distinct final key detects a dropped per-thread remainder.
                            batched.addGenerated(sortingAllowance, output -> output.accept(lastPair));
                        }));
                    }

                    start.countDown();
                    for (val future : futures) {
                        future.get(30, TimeUnit.SECONDS);
                    }
                }

                assertEquals(expected.size(), batched.seal());
                assertEquals(expected, keys(batched));
                assertThrows(IllegalStateException.class,
                        () -> batched.addGenerated(8, output -> fail("Sealed set accepted a generator")));
            }

            try (val reopened = DiskStateSetTestSupport.openSealed(batchedPath, expected.size())) {
                assertEquals(expected, keys(reopened));
                assertThrows(IllegalStateException.class,
                        () -> reopened.addGenerated(8, output -> fail("Read-only set accepted a generator")));
            }
        } finally {
            restore("td18.reconstructionBufferKeys", oldBuffer);
            restore("td18.reconstructionGeneratedBatchKeys", oldGeneratedBatch);
        }
    }

    @Test
    void closeDrainsPartialBatchesAcrossGenerationCalls(@TempDir final Path directory) {
        val pair = InverseCoverageTest.pair(3);
        final Path path = directory.resolve("closed");

        try (val states = new DiskStateSet(path)) {
            states.addGenerated(8, output -> output.accept(pair));
            states.addGenerated(9, output -> output.accept(pair));
        }

        try (val reopened = DiskStateSetTestSupport.openSealed(path, 2)) {
            assertEquals(List.of(HexFormat.of().formatHex(DiskStateSet.encode(new DiskStateSet.State(pair, 8))),
                            HexFormat.of().formatHex(DiskStateSet.encode(new DiskStateSet.State(pair, 9)))),
                    keys(reopened));
        }
    }

    @Test
    void failedGenerationCannotSealPartialOutput(@TempDir final Path directory) {
        val pair = InverseCoverageTest.pair(3);
        final String oldBuffer = System.getProperty("td18.reconstructionBufferKeys");
        System.setProperty("td18.reconstructionBufferKeys", "1");

        try {
            for (final int emitted : new int[] { 7, 4300 }) {
                try (val states = new DiskStateSet(directory.resolve("failed-" + emitted))) {
                    val failure = new IllegalArgumentException("Inverse generation failed");
                    assertSame(failure,
                            assertThrows(IllegalArgumentException.class,
                                    () -> states.addGenerated(8,
                                            output -> {
                                                for (int i = 0; i < emitted; i++) {
                                                    output.accept(pair);
                                                }
                                                throw failure;
                                            })));
                    assertSame(failure, assertThrows(IllegalStateException.class, states::seal).getCause());
                    assertThrows(IllegalStateException.class, () -> DiskStateSetTestSupport.forEach(states, state -> fail("Incomplete wave was scanned")));
                    assertThrows(IllegalStateException.class, () -> states.add(pair, 8));
                    assertThrows(IllegalStateException.class,
                            () -> states.addGenerated(8, output -> fail("Failed set accepted more generation")));
                }
            }
        } finally {
            restore("td18.reconstructionBufferKeys", oldBuffer);
        }
    }

    @Test
    void emptyGenerationAndInvalidBudgetsPreserveSetRules(@TempDir final Path directory) {
        val pair = InverseCoverageTest.pair(3);

        try (val states = new DiskStateSet(directory.resolve("states"))) {
            states.addGenerated(8, output -> {
            });
            assertThrows(IllegalArgumentException.class,
                    () -> states.addGenerated(0, output -> fail("Invalid budget accepted")));
            assertThrows(IllegalArgumentException.class,
                    () -> states.addGenerated(11, output -> fail("Invalid budget accepted")));
            states.addGenerated(9, output -> output.accept(pair));
            assertEquals(1, states.seal());
        }
    }

    private static List<String> keys(final DiskStateSet states) {
        val result = new ArrayList<String>();
        DiskStateSetTestSupport.forEach(states, state -> result.add(HexFormat.of().formatHex(DiskStateSet.encode(state))));

        return result;
    }

    private static void restore(final String property, final String value) {
        if (value == null) {
            System.clearProperty(property);
        } else {
            System.setProperty(property, value);
        }
    }

    @Test
    void deduplicatesClassAndBudgetBeforeSealedScan(@TempDir final Path directory) {
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));

        try (val states = new DiskStateSet(directory.resolve("states"))) {
            states.add(pair, 8);
            states.add(pair.canonicalRepresentative(), 8);
            states.add(pair, 9);
            assertEquals(2, states.seal());
            assertThrows(IllegalStateException.class, () -> states.add(pair, 10));

            val result = new ArrayList<DiskStateSet.State>();
            DiskStateSetTestSupport.forEach(states, result::add);
            assertEquals(2, result.size());
            assertEquals(8, result.getFirst().allowance());
            assertEquals(9, result.getLast().allowance());
            assertEquals(CyclicTargetPairTestSupport.extendedToricClassKey(pair), CyclicTargetPairTestSupport.extendedToricClassKey(result.getFirst().pair()));
        }

        assertThrows(IllegalStateException.class, () -> new DiskStateSet(directory.resolve("states")));
    }

    @Test
    void reopenedCheckpointsRejectMissingRecordsAndStayReadOnly(@TempDir final Path directory) {
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));
        final Path path = directory.resolve("states");

        try (val states = new DiskStateSet(path)) {
            states.add(pair, 8);
            states.add(pair, 9);
            assertEquals(2, states.seal());
        }

        assertThrows(IllegalStateException.class, () -> DiskStateSetTestSupport.openSealed(path, 3));
        assertThrows(IllegalStateException.class, () -> DiskStateSetTestSupport.openSealed(directory.resolve("missing"), 0));

        try (val states = DiskStateSetTestSupport.openSealed(path, 2)) {
            assertThrows(IllegalStateException.class, () -> states.add(pair, 10));

            val count = new java.util.concurrent.atomic.AtomicInteger();
            states.forEachConcurrently(2, state -> count.incrementAndGet());
            assertEquals(2, count.get());
            assertThrows(IllegalStateException.class,
                    () -> states.forEachConcurrently(2, state -> {
                        throw new IllegalArgumentException("search failed");
                    }));
        }
    }

    @Test
    void bulkLookupSkipsHitsAndKeepsCrossBufferDuplicatesAndThePartialBatch(@TempDir final Path directory) {
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));
        final String oldBatch = System.getProperty("td18.certificateLookupBatchSize");
        final String oldBuffer = System.getProperty("td18.reconstructionBufferKeys");
        System.setProperty("td18.certificateLookupBatchSize", "3");
        System.setProperty("td18.reconstructionBufferKeys", "2");

        try (val states = new DiskStateSet(directory.resolve("states"))) {
            for (int sortingAllowance = 1; sortingAllowance <= 7; sortingAllowance++) {
                states.add(pair, sortingAllowance);
            }
            for (int sortingAllowance = 1; sortingAllowance <= 7; sortingAllowance++) {
                states.add(pair, sortingAllowance);
            }

            assertEquals(7, states.seal());

            val sizes = new java.util.concurrent.ConcurrentLinkedQueue<Integer>();
            val hits = new java.util.concurrent.atomic.AtomicInteger();
            val misses = java.util.concurrent.ConcurrentHashMap.<Integer>newKeySet();
            states.forEachConcurrently(2,
                    batch -> {
                        sizes.add(batch.size());

                        val found = new boolean[batch.size()];
                        for (int i = 0; i < found.length; i++) {
                            found[i] = batch.get(i).allowance() % 2 == 0;
                        }

                        return found;
                    },
                    state -> hits.incrementAndGet(),
                    state -> {
                        assertEquals(1, state.allowance() % 2);
                        assertTrue(misses.add(state.allowance()), "A duplicate reached sorting");
                    });
            assertEquals(java.util.List.of(1, 3, 3), sizes.stream().sorted().toList());
            assertEquals(3, hits.get());
            assertEquals(java.util.Set.of(1, 3, 5, 7), misses);
            assertThrows(IllegalStateException.class,
                    () -> states.forEachConcurrently(2,
                            batch -> new boolean[batch.size() - 1],
                            state -> fail("Incomplete lookup cannot skip work"),
                            state -> fail("Incomplete lookup cannot dispatch work")));
        } finally {
            if (oldBatch == null) {
                System.clearProperty("td18.certificateLookupBatchSize");
            } else {
                System.setProperty("td18.certificateLookupBatchSize", oldBatch);
            }
            if (oldBuffer == null) {
                System.clearProperty("td18.reconstructionBufferKeys");
            } else {
                System.setProperty("td18.reconstructionBufferKeys", oldBuffer);
            }
        }
    }

    @Test
    void parallelLookupAndCallbacksJoinBeforePublishingTheInventory(@TempDir final Path directory) throws Exception {
        final String oldBatch = System.getProperty("td18.reconstructionScanBatchKeys");
        System.setProperty("td18.reconstructionScanBatchKeys", "1");

        val entered = new CountDownLatch(2);
        val release = new CountDownLatch(1);

        try (val states = new DiskStateSet(directory.resolve("states"));
            val executor = Executors.newSingleThreadExecutor()) {
            val pair = InverseCoverageTest.pair(3);
            for (int sortingAllowance = 1; sortingAllowance <= 7; sortingAllowance++) {
                states.add(pair, sortingAllowance);
            }

            val observed = java.util.concurrent.ConcurrentHashMap.<Integer>newKeySet();
            val lookupThreads = java.util.concurrent.ConcurrentHashMap.<Long>newKeySet();
            val scan = executor.submit(() -> states.forEachConcurrently(2,
                    batch -> {
                        lookupThreads.add(Thread.currentThread().threadId());
                        entered.countDown();

                        try {
                            if (!release.await(10, TimeUnit.SECONDS)) {
                                throw new AssertionError("Lookup did not resume");
                            }
                        } catch (final InterruptedException failure) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(failure);
                        }

                        return new boolean[batch.size()];
                    },
                    state -> fail("Unexpected cache hit"),
                    state -> assertTrue(observed.add(state.allowance()), "Duplicate scan callback")));

            try {
                assertTrue(entered.await(10, TimeUnit.SECONDS), "Lookup batches must run concurrently");
                assertEquals(-1, states.knownSize(), "An unfinished scan is not a checked inventory");
                assertFalse(scan.isDone());
            } finally {
                release.countDown();
            }

            scan.get(10, TimeUnit.SECONDS);
            assertEquals(2, lookupThreads.size());
            assertEquals(java.util.Set.of(1, 2, 3, 4, 5, 6, 7), observed);
            assertEquals(7, states.knownSize());
        } finally {
            release.countDown();
            restore("td18.reconstructionScanBatchKeys", oldBatch);
        }
    }

    @Test
    void failedParallelLookupCannotPublishAnUncheckedInventory(@TempDir final Path directory) {
        final String oldBatch = System.getProperty("td18.reconstructionScanBatchKeys");
        System.setProperty("td18.reconstructionScanBatchKeys", "1");

        try (val states = new DiskStateSet(directory.resolve("states"))) {
            val pair = InverseCoverageTest.pair(3);
            states.add(pair, 8);
            states.add(pair, 9);
            assertThrows(IllegalStateException.class,
                    () -> states.forEachConcurrently(2,
                            batch -> null,
                            state -> fail("Incomplete lookup cannot close a class"),
                            state -> fail("Incomplete lookup cannot dispatch a class")));
            assertEquals(-1, states.knownSize());

            val completed = new java.util.concurrent.atomic.AtomicInteger();
            states.forEachConcurrently(2, state -> completed.incrementAndGet());
            assertEquals(2, completed.get());
            assertEquals(2, states.knownSize());
        } finally {
            restore("td18.reconstructionScanBatchKeys", oldBatch);
        }
    }

    @Test
    void parallelCheckpointValidationRejectsMalformedFinalRecords(@TempDir final Path directory) throws Exception {
        final String oldBatch = System.getProperty("td18.reconstructionScanBatchKeys");
        System.setProperty("td18.reconstructionScanBatchKeys", "1");

        try {
            for (final boolean invalidValue : new boolean[] { false, true }) {
                final Path path = directory.resolve("invalid-" + invalidValue);
                final byte[] valid = DiskStateSet.encode(new DiskStateSet.State(InverseCoverageTest.pair(3), 8));
                final byte[] invalid = valid.clone();
                if (invalidValue) {
                    invalid[1] = 9;
                } else {
                    invalid[0] = 3;
                }

                try (val options = new org.rocksdb.Options().setCreateIfMissing(true);
                    val database = org.rocksdb.RocksDB.open(options, path.toString());
                    val writes = new org.rocksdb.WriteOptions().setDisableWAL(true);
                    val flush = new org.rocksdb.FlushOptions().setWaitForFlush(true)) {
                    database.put(writes, valid, new byte[0]);
                    database.put(writes, invalid, invalidValue ? new byte[] { 1 } : new byte[0]);
                    database.flush(flush);
                }

                assertThrows(IllegalStateException.class, () -> DiskStateSetTestSupport.openSealed(path, 2));

                try (val states = DiskStateSet.openSealedForScan(path, 2)) {
                    assertThrows(IllegalStateException.class, () -> states.forEachConcurrently(2, state -> {
                    }));
                    assertEquals(-1, states.knownSize());
                }
            }
        } finally {
            restore("td18.reconstructionScanBatchKeys", oldBatch);
        }
    }

    @Test
    void checkpointCountIsAnExpectationUntilTheMandatoryScanCompletes(@TempDir final Path directory) {
        final Path path = directory.resolve("states");
        val pair = InverseCoverageTest.pair(3);

        try (val states = new DiskStateSet(path)) {
            states.add(pair, 8);
            states.add(pair, 9);
            assertEquals(2, states.seal());
        }

        assertThrows(IllegalStateException.class, () -> DiskStateSet.openSealedForScan(directory.resolve("missing"), 0));

        try (val states = DiskStateSet.openSealedForScan(path, 3)) {
            assertEquals(3, states.prepareScan());
            assertEquals(-1, states.knownSize());
            assertThrows(IllegalStateException.class, () -> states.forEachConcurrently(2, state -> {
            }));
            assertEquals(-1, states.knownSize(), "A count mismatch cannot publish a checked inventory");
        }

        try (val states = DiskStateSet.openSealedForScan(path, 2)) {
            assertEquals(-1, states.knownSize());
            assertThrows(IllegalStateException.class, () -> states.add(pair, 10));

            val count = new java.util.concurrent.atomic.AtomicInteger();
            states.forEachConcurrently(2, state -> count.incrementAndGet());
            assertEquals(2, count.get());
            assertEquals(2, states.knownSize());
        }
    }
}
