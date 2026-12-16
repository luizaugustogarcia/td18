package br.unb.cic.td18.emission;

import br.unb.cic.td18.reduction.RetainedRootGeneratorTestSupport;

import br.unb.cic.td18.reduction.*;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.*;

class SortingObligationEmissionTest {

    @Test
    void zeroDirectInventoryRowsSkipRootGenerationIncludingSupportClearedTypes() {
        // This small domain actually has direct roots. A zero inventory entry
        // still controls emission; only independent verification audits it.
        try (val progress = new SortingCertificateEmitter.Progress()) {
            for (val row : java.util.List.of(new ReductionInventory.Root(1, new int[] { 7 }, 0, 0, 0),
                    new ReductionInventory.Root(2, new int[] { 7 }, 0, 1, 1))) {
                val result = SortingCertificateEmitter.emitRetainedRootObligations(row,
                        (pair, sortingAllowance) -> {
                            fail("Zero direct inventory rows must not generate obligations");
                            return false;
                        },
                        progress);
                assertEquals(new SortingCertificateEmitter.RootResult(row.unoriented(), row.oriented(), row.supportCleared(), 0),
                        result);
            }
        }
    }

    @Test
    void queuedRootFailuresAreObservedAfterTheQueueIsDrained() throws Exception {
        final int[] partition = { 7 };
        val counts = RetainedRootGeneratorTestSupport.count(partition, 2, new LongAdder());
        assertTrue(RetainedRootGeneratorTestSupport.direct(counts) > 0);

        val row = new ReductionInventory.Root(1, partition, counts.unoriented(), counts.oriented(), counts.supportCleared());
        val called = new LongAdder();

        try (val progress = new SortingCertificateEmitter.Progress()) {
            val result = SortingCertificateEmitter.emitRetainedRootObligations(row,
                    (pair, sortingAllowance) -> {
                        assertEquals(ThreeTranspositionReductionRule.ROOT_ALLOWANCE, sortingAllowance);

                        try {
                            Thread.sleep(20);
                        } catch (final InterruptedException error) {
                            Thread.currentThread().interrupt();
                        }

                        called.increment();

                        return false;
                    },
                    progress);
            assertEquals(RetainedRootGeneratorTestSupport.direct(counts), called.sum());
            assertEquals(RetainedRootGeneratorTestSupport.direct(counts), result.unresolved());

            val pending = new ReductionInventory.Root(1, partition, -1, -1, -1);
            assertThrows(IllegalStateException.class, () -> SortingCertificateEmitter.emitRetainedRootObligations(pending, (p, b) -> true, progress));
        }
    }
}
