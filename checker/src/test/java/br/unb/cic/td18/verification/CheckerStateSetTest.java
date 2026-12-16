package br.unb.cic.td18.verification;

import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CheckerStateSetTest {

    @Test
    void deduplicatesByClassAndKeepsBudgetsDistinct(@TempDir final Path directory) {
        val pair = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2)),
                Cycle.of(0, 1, 2));
        val first = new SortingObligation(ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE, pair);

        try (val states = new CheckerStateSet(directory.resolve("states"))) {
            states.add(first);
            states.add(new SortingObligation(ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE, pair.canonicalRepresentative()));
            states.add(new SortingObligation(ThreeTranspositionReductionRule.ROOT_ALLOWANCE, pair));
            assertEquals(2, states.seal().count());
            assertTrue(CheckerStateSetTestSupport.contains(states, first));

            val recovered = new ArrayList<SortingObligation>();
            CheckerStateSetTestSupport.forEachBatch(states, recovered::addAll);
            assertEquals(2, recovered.size());
            assertEquals(pair.extendedToricClassKey(),
                    recovered.getFirst().pair().extendedToricClassKey());
            assertThrows(IllegalStateException.class, () -> states.add(first));
        }

        assertThrows(IllegalStateException.class,
                () -> new CheckerStateSet(directory.resolve("states")));
    }

    @Test
    void concurrentBatchesDrainAndParallelReadsCoverEveryBudget(@TempDir final Path directory) throws Exception {
        final String[] properties = { "td18.reconstructionGeneratedBatchKeys", "td18.reconstructionWriters", "td18.reconstructionBufferKeys", "td18.reconstructionQueueBatches", "td18.reconstructionScanBatchKeys" };
        final String[] previous = java.util.Arrays.stream(properties).map(System::getProperty).toArray(String[]::new);
        final String[] values = { "17", "3", "128", "3", "3" };
        for (int i = 0; i < properties.length; i++) {
            System.setProperty(properties[i], values[i]);
        }

        try (val states = new CheckerStateSet(directory.resolve("parallel"))) {
            val pair = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));

            try (val pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
                val jobs = new ArrayList<java.util.concurrent.Future<?>>();
                for (int worker = 0; worker < 4; worker++) {
                    jobs.add(pool.submit(() -> {
                        for (int i = 0; i < 103; i++) {
                            states.add(new SortingObligation(1 + i % 10, pair));
                        }
                    }));
                }
                for (val job : jobs) {
                    job.get(30, java.util.concurrent.TimeUnit.SECONDS);
                }
            }

            assertEquals(10, states.seal().count());

            val seen = java.util.concurrent.ConcurrentHashMap.<Integer>newKeySet();
            states.forEachConcurrently(4,
                    batch -> {
                        val hits = new boolean[batch.size()];
                        for (int i = 0; i < hits.length; i++) {
                            hits[i] = batch.get(i).allowance() % 2 == 0;
                        }

                        return hits;
                    },
                    state -> assertTrue(seen.add(state.allowance())),
                    state -> assertTrue(seen.add(state.allowance())));
            assertEquals(10, seen.size());
            assertThrows(IllegalStateException.class,
                    () -> states.forEachConcurrently(4,
                            batch -> new boolean[0],
                            state -> {
                            },
                            state -> {
                            }));
        } finally {
            for (int i = 0; i < properties.length; i++) {
                if (previous[i] == null) {
                    System.clearProperty(properties[i]);
                } else {
                    System.setProperty(properties[i], previous[i]);
                }
            }
        }
    }

    @Test
    void smallInverseInventorySuppliesConcurrentCallbacks(@TempDir final Path directory) throws Exception {
        val entered = new java.util.concurrent.CountDownLatch(2);
        val release = new java.util.concurrent.CountDownLatch(1);

        try (val states = new CheckerStateSet(directory.resolve("small"));
            val executor = java.util.concurrent.Executors.newSingleThreadExecutor()) {
            val pair = CyclicTargetPair.of(new MulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));
            for (int sortingAllowance = 1; sortingAllowance <= 10; sortingAllowance++) {
                states.add(new SortingObligation(sortingAllowance, pair));
            }

            assertEquals(10, states.seal().count());

            val completed = new java.util.concurrent.atomic.AtomicInteger();
            val run = executor.submit(() -> states.forEachConcurrently(2,
                    state -> {
                        entered.countDown();

                        try {
                            if (!release.await(10, java.util.concurrent.TimeUnit.SECONDS)) {
                                throw new AssertionError("Callbacks stalled");
                            }
                        } catch (final InterruptedException e) {
                            Thread.currentThread().interrupt();
                            throw new IllegalStateException(e);
                        }

                        completed.incrementAndGet();
                    }));

            try {
                assertTrue(entered.await(10, java.util.concurrent.TimeUnit.SECONDS),
                        "Small inventories must use concurrent callbacks");
            } finally {
                release.countDown();
            }

            run.get(10, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(10, completed.get());
        } finally {
            release.countDown();
        }
    }
}
