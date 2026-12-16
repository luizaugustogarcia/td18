package br.unb.cic.td18.search;

import br.unb.cic.td18.model.CyclicTargetPairTestSupport;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.certificate.AsyncCertificateWriterTestSupport;

import br.unb.cic.td18.base.GPUSortingSearch;
import br.unb.cic.td18.certificate.AsyncCertificateWriter;
import br.unb.cic.td18.certificate.CertificateValidator;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TranspositionSequenceSearchTest {

    private static CyclicTargetPair pair() {
        return CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 1 2)(3 4 5)"), Cycle.of(0, 1, 2, 3, 4, 5)).canonicalRepresentative();
    }

    @Test
    void sortingRequiresPersistenceBeforeAnyGpuWork() {
        assertThrows(IllegalStateException.class, () -> TranspositionSequenceSearchTestSupport.search(pair(), 2));
        assertThrows(IllegalStateException.class, () -> TranspositionSequenceSearchTestSupport.searchGpu(pair(), 2));
    }

    @Test
    void reconstructionDispatchesUncachedClassesWithoutAnyCpuPrefix(@TempDir final Path path) {
        final String previous = System.getProperty("td18.cpuPrefixDepth");
        System.setProperty("td18.cpuPrefixDepth", "-1");

        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val dispatched = new java.util.concurrent.atomic.AtomicInteger();
                val result = TranspositionSequenceSearchTestSupport.searchGpu(pair(), 2, (input, sortingAllowance) -> {
                            assertEquals(2, sortingAllowance);
                            assertEquals(CyclicTargetPairTestSupport.extendedToricClassKey(pair()), CyclicTargetPairTestSupport.extendedToricClassKey(input));
                            dispatched.incrementAndGet();

                            return new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.DIAMETER_CLOSURE,
                                    java.util.List.of(new int[] { 0, 1, 2 }));
                        });
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                writer.flush();
                assertEquals(result,
                        TranspositionSequenceSearchTestSupport.searchGpu(pair(), 2, (input, sortingAllowance) -> {
                                    fail("A stored certificate must avoid GPU dispatch");
                                    return null;
                                }));
                assertEquals(1, dispatched.get());
                assertTrue(writer.findResult(pair(), 2).isPresent());
                assertTrue(writer.findResult(pair(), 1).isEmpty());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.cpuPrefixDepth");
            } else {
                System.setProperty("td18.cpuPrefixDepth", previous);
            }
        }
    }

    @Test
    void gpuResidualsAndInvalidCertificatesCannotBecomeDischarges(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                assertEquals(TranspositionSequenceSearch.Disposition.RESIDUAL,
                        TranspositionSequenceSearchTestSupport.searchGpu(pair(), 2, (input, sortingAllowance) -> new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.RESIDUAL, java.util.List.of())).disposition());
                assertThrows(IllegalArgumentException.class,
                        () -> TranspositionSequenceSearchTestSupport.searchGpu(pair(), 2, (input, sortingAllowance) -> new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.COMPLETE, java.util.List.of())));
                writer.flush();
                assertTrue(writer.findResult(pair(), 2).isEmpty());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }
    }

    @Test
    void reconstructionTimeoutsPreserveObligationBudgetsAndNeverPersistWitnesses(@TempDir final Path path) {
        final String previous = System.getProperty("td18.reconstructionGpuMillis");
        System.setProperty("td18.reconstructionGpuMillis", "37");

        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val dispatched = new java.util.concurrent.atomic.AtomicInteger();
                for (final int allowance : new int[] { 8, 9, 10 }) {
                    val result = TranspositionSequenceSearchTestSupport.searchReconstructedGpu(pair(), allowance, (input, sortingAllowance, timeout, depth) -> {
                                assertEquals(allowance, sortingAllowance);
                                assertEquals(allowance, depth);
                                assertEquals(allowance == 10 ? 0 : 37, timeout);
                                assertEquals(CyclicTargetPairTestSupport.extendedToricClassKey(pair()), CyclicTargetPairTestSupport.extendedToricClassKey(input));
                                dispatched.incrementAndGet();

                                return new GPUSortingSearch.SearchOutcome(allowance == 10 ? GPUSortingSearch.Disposition.RESIDUAL : allowance == 8 ? GPUSortingSearch.Disposition.TIMED_OUT : GPUSortingSearch.Disposition.DEPTH_LIMIT,
                                        java.util.List.of());
                            });
                    assertEquals(TranspositionSequenceSearch.Disposition.RESIDUAL, result.disposition());
                    assertTrue(result.transpositions().isEmpty());
                }

                assertEquals(3, dispatched.get());
                writer.flush();
                assertTrue(writer.findResult(pair(), 10).isEmpty());
                AsyncCertificateWriterTestSupport.forEachObstruction(writer, key -> fail("An incomplete search cannot record a certificate or a proven failure"));
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.reconstructionGpuMillis");
            } else {
                System.setProperty("td18.reconstructionGpuMillis", previous);
            }
        }
    }

    @Test
    void reconstructionTimeoutDefaultsAreValidatedAndFinalBudgetAlwaysHasNoCutoff() {
        final String previous = System.getProperty("td18.reconstructionGpuMillis");

        try {
            System.clearProperty("td18.reconstructionGpuMillis");
            assertEquals(0, TranspositionSequenceSearch.reconstructionGpuMillis(8));
            assertEquals(0, TranspositionSequenceSearch.reconstructionGpuMillis(9));
            assertEquals(0, TranspositionSequenceSearch.reconstructionGpuMillis(10));
            System.setProperty("td18.reconstructionGpuMillis", "0");
            assertEquals(0, TranspositionSequenceSearch.reconstructionGpuMillis(9));
            for (final String invalid : new String[] { "-1", "invalid", Long.toString(Long.MAX_VALUE) }) {
                System.setProperty("td18.reconstructionGpuMillis", invalid);
                assertThrows(IllegalArgumentException.class, () -> TranspositionSequenceSearch.reconstructionGpuMillis(9));
                assertEquals(0, TranspositionSequenceSearch.reconstructionGpuMillis(10));
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.reconstructionGpuMillis");
            } else {
                System.setProperty("td18.reconstructionGpuMillis", previous);
            }
        }
    }

    @Test
    void advisoryGpuSlicesPreserveFullDepthAndDoNotChangeFinalSearchLimits(@TempDir final Path path) {
        final String previous = System.getProperty("td18.rootPrefetchGpuMillis");
        final String previousCpu = System.getProperty("td18.cpuPrefixDepth");
        System.clearProperty("td18.rootPrefetchGpuMillis");
        System.setProperty("td18.cpuPrefixDepth", "-1");

        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val result = TranspositionSequenceSearchTestSupport.searchGpuPrefetch(pair(), 10, (input, sortingAllowance, timeout, depth) -> {
                            assertEquals(10, sortingAllowance);
                            assertEquals(10, depth);
                            assertEquals(100, timeout);

                            return new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.TIMED_OUT, java.util.List.of());
                        });
                assertEquals(TranspositionSequenceSearch.Disposition.RESIDUAL, result.disposition());
                TranspositionSequenceSearchTestSupport.searchReconstructedGpu(pair(), 10, (input, sortingAllowance, timeout, depth) -> {
                            assertEquals(10, sortingAllowance);
                            assertEquals(10, depth);
                            assertEquals(0, timeout);

                            return new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.RESIDUAL, java.util.List.of());
                        });
                writer.flush();
                assertTrue(writer.findResult(pair(), 10).isEmpty());
                AsyncCertificateWriterTestSupport.forEachObstruction(writer, key -> fail("An advisory timeout cannot persist an obstruction"));
                for (final String invalid : new String[] { "0", "-1", "invalid", Long.toString(Long.MAX_VALUE) }) {
                    System.setProperty("td18.rootPrefetchGpuMillis", invalid);
                    assertThrows(IllegalArgumentException.class,
                            () -> TranspositionSequenceSearchTestSupport.searchGpuPrefetch(pair(), 10, (input, sortingAllowance, timeout, depth) -> {
                                        fail("Invalid time slice must not dispatch");
                                        return null;
                                    }));
                }
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.rootPrefetchGpuMillis");
            } else {
                System.setProperty("td18.rootPrefetchGpuMillis", previous);
            }
            if (previousCpu == null) {
                System.clearProperty("td18.cpuPrefixDepth");
            } else {
                System.setProperty("td18.cpuPrefixDepth", previousCpu);
            }
        }
    }

    @Test
    void reconstructionAlwaysUsesFullDepthEvenWithAnOldDepthCapProperty() {
        final String previous = System.getProperty("td18.reconstructionGpuDepth");

        try {
            System.clearProperty("td18.reconstructionGpuDepth");
            assertEquals(8, TranspositionSequenceSearch.reconstructionGpuDepth(8));
            assertEquals(9, TranspositionSequenceSearch.reconstructionGpuDepth(9));
            assertEquals(3, TranspositionSequenceSearch.reconstructionGpuDepth(3));
            assertEquals(10, TranspositionSequenceSearch.reconstructionGpuDepth(10));
            System.setProperty("td18.reconstructionGpuDepth", "2");
            assertEquals(9, TranspositionSequenceSearch.reconstructionGpuDepth(9));
            assertEquals(10, TranspositionSequenceSearch.reconstructionGpuDepth(10));
            for (final String invalid : new String[] { "0", "-1", "11", "invalid" }) {
                System.setProperty("td18.reconstructionGpuDepth", invalid);
                assertEquals(9, TranspositionSequenceSearch.reconstructionGpuDepth(9));
                assertEquals(10, TranspositionSequenceSearch.reconstructionGpuDepth(10));
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.reconstructionGpuDepth");
            } else {
                System.setProperty("td18.reconstructionGpuDepth", previous);
            }
        }
    }

    @Test
    void preparedGpuMissStillReplaysAndPersistsTheActualWitness(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val result = TranspositionSequenceSearch.searchGpuPrefetch(pair(),
                        2,
                        (input, sortingAllowance, timeout, depth) -> new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.DIAMETER_CLOSURE,
                                java.util.List.of(new int[] { 0, 1, 2 })),
                        false);
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                writer.flush();
                assertTrue(writer.findResult(pair(), 2).isPresent());
                assertThrows(IllegalArgumentException.class,
                        () -> TranspositionSequenceSearch.searchGpuPrefetch(pair(),
                                2,
                                (input, sortingAllowance, timeout, depth) -> new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.COMPLETE, java.util.List.of()),
                                false));
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }
    }

    @Test
    void interruptedCpuSearchStopsWithoutReturningACertificate() {
        Thread.currentThread().interrupt();

        try {
            assertThrows(java.util.concurrent.CancellationException.class,
                    () -> CpuPrefixSearchTestSupport.search(pair(), 2, 10, 16777216));
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void largeBatchReplaysEveryHitBeforeDispatch(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                writer.enqueueClosure(pair(), java.util.List.of(Cycle.of(0, 1, 2)), 2);
                writer.flush();

                val batch = java.util.Collections.nCopies(4096, pair());
                val hits = TranspositionSequenceSearch.lookupBatch(batch, 2);
                assertEquals(4096, hits.length);
                for (final boolean hit : hits) {
                    assertTrue(hit);
                }
                for (final boolean hit : TranspositionSequenceSearch.lookupBatch(batch, 1)) {
                    assertFalse(hit);
                }
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }
    }

    @Test
    void timedCpuPrefixEitherSettlesOrFallsThroughWithTheFullBudget(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path.resolve("settled"), 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val result = TranspositionSequenceSearchTestSupport.searchWithCpuPrefixTimeout(pair(), 2, 1000, (input, sortingAllowance) -> {
                            fail("The CPU prefix should settle this pair");
                            return null;
                        });
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                assertEquals(1, result.transpositions().size());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }

        try (val writer = new AsyncCertificateWriter(path.resolve("timeout"), 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val dispatched = new java.util.concurrent.atomic.AtomicInteger();
                val result = TranspositionSequenceSearchTestSupport.searchWithCpuPrefixTimeout(pair(), 2, 0, (input, sortingAllowance) -> {
                            assertEquals(2, sortingAllowance);
                            assertEquals(CyclicTargetPairTestSupport.extendedToricClassKey(pair()), CyclicTargetPairTestSupport.extendedToricClassKey(input));
                            dispatched.incrementAndGet();

                            return new GPUSortingSearch.SearchOutcome(GPUSortingSearch.Disposition.DIAMETER_CLOSURE,
                                    java.util.List.of(new int[] { 0, 1, 2 }));
                        });
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                assertEquals(1, dispatched.get());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }

        assertThrows(IllegalArgumentException.class,
                () -> TranspositionSequenceSearchTestSupport.searchWithCpuPrefixTimeout(pair(), 2, -1, (input, sortingAllowance) -> null));
    }

    @Test
    void cpuStagePersistsClosuresAndLeavesMissesForTheGpuWithoutObstructionMarkers(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                assertEquals(TranspositionSequenceSearch.Disposition.RESIDUAL, TranspositionSequenceSearchTestSupport.searchCpu(pair(), 2, 0).disposition());
                writer.flush();
                assertTrue(writer.findResult(pair(), 2).isEmpty());
                AsyncCertificateWriterTestSupport.forEachObstruction(writer, key -> fail("A heuristic CPU miss is not a final discharge miss"));
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, TranspositionSequenceSearchTestSupport.searchCpu(pair(), 2, 1000).disposition());
                writer.flush();
                assertEquals(1, writer.findResult(pair(), 2).orElseThrow().transpositions().size());
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, TranspositionSequenceSearchTestSupport.searchCpu(pair(), 2, 0).disposition());
                assertThrows(IllegalArgumentException.class, () -> TranspositionSequenceSearchTestSupport.searchCpu(pair(), 2, -1));
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }
    }

    @Test
    void reconstructionDefaultsToFivePrefixMovesAndHonorsAnExplicitDepth(@TempDir final Path path) {
        val input = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 1 11 6 8 12 9 3 5 2 10 7 4)"),
                Cycle.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12)).canonicalRepresentative();
        final String previous = System.getProperty("td18.cpuPrefixDepth");

        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                System.setProperty("td18.cpuPrefixDepth", "4");
                assertEquals(TranspositionSequenceSearch.Disposition.RESIDUAL, TranspositionSequenceSearchTestSupport.searchCpu(input, 6, 1000).disposition());
                System.clearProperty("td18.cpuPrefixDepth");
                assertTrue(CpuPrefixSearch.search(input, 6).isEmpty());

                val result = TranspositionSequenceSearchTestSupport.searchCpu(input, 6, 1000);
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                assertEquals(5, result.transpositions().size());
                writer.flush();

                val stored = writer.findResult(input, 6).orElseThrow();
                assertEquals(result.transpositions(), stored.transpositions());
                CertificateValidator.validate(input, stored, 6);
                assertTrue(writer.findResult(input, 5).isEmpty());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.cpuPrefixDepth");
            } else {
                System.setProperty("td18.cpuPrefixDepth", previous);
            }
        }
    }

    @Test
    void cpuClosureIsPersistedReplayedAndNotACompleteWitness(@TempDir final Path path) {
        try (val writer = new AsyncCertificateWriter(path, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val result = TranspositionSequenceSearchTestSupport.search(pair(), 2);
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                assertEquals(1, result.transpositions().size());
                assertThrows(IllegalArgumentException.class, () -> CertificateValidator.validate(pair(), result.transpositions(), 2));
                writer.flush();
                assertTrue(writer.find(pair(), 1).isEmpty());
                assertEquals(result.transpositions(), writer.find(pair(), 2).orElseThrow());
                assertEquals(result, TranspositionSequenceSearchTestSupport.search(pair(), 2));
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
                TranspositionSequenceSearch.shutdownGpuStats();
            }
        }
    }
}
