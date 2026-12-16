package br.unb.cic.td18.reduction;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ReductionInventoryTest {

    @Test
    void rootAndReducedPairInventoriesHaveTheirCompleteConfiguredScope() throws Exception {
        val roots = ReductionInventory.roots();
        assertEquals(ThreeTranspositionReductionRule.ROOT_PARTITIONS, roots.size());
        for (val row : roots) {
            assertEquals(ThreeTranspositionReductionRule.ROOT_SYMBOLS, Arrays.stream(row.partition()).sum());
        }

        val reducedPairs = ReductionInventory.reducedPairTypes();
        assertEquals(ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES, reducedPairs.size());
        for (val reducedPair : reducedPairs) {
            assertEquals(ThreeTranspositionReductionRule.REDUCED_PAIR_SYMBOLS, Arrays.stream(reducedPair.partition()).sum());
            assertTrue(Arrays.stream(reducedPair.partition()).allMatch(k -> k >= 2));
            for (int i = 0; i < reducedPair.partition().length; i++) {
                if (reducedPair.partition()[i] == 2) {
                    assertFalse(reducedPair.orientedByPart()[i]);
                }
            }
        }
    }

    @Test
    void pendingCountsCannotDischargeAnObligation() {
        val row = new ReductionInventory.Root(1, ReductionInventory.roots().getFirst().partition(), -1, -1, -1);
        assertFalse(row.countsComplete());
        assertThrows(IllegalStateException.class, row::requireCompleteCounts);
        assertThrows(IllegalStateException.class, () -> ReductionInventoryTestSupport.directClasses(row));
    }
}
