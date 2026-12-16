package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.CycleTestSupport;

import br.unb.cic.td18.permutation.Cycle;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static br.unb.cic.td18.search.CyclicOrderOperations.*;
import static org.junit.jupiter.api.Assertions.*;

class CyclicOrderOperationsTest {

    final private Cycle alpha = CycleTestSupport.of("0 2 7");
    final private Cycle beta = CycleTestSupport.of("0 5 4 3 8 7 6 2 1");

    @Test
    void testApplyTransposition() {
        assertEquals(CycleTestSupport.of("0 1 2 3 4 5 6"), CyclicOrderOperationsTestSupport.applyTransposition(CycleTestSupport.of("0 4 5 6 1 2 3"), CycleTestSupport.of("0 4 1")));
    }

    @Test
    void testCycleIndex() {
        val beta = CycleTestSupport.of("0 5 4 3 2 1");
        val c0 = CycleTestSupport.of("0 2 4");
        val c1 = CycleTestSupport.of("1 3 5");

        val index = CyclicOrderOperations.cycleIndex(Arrays.asList(c0, c1), beta);
        assertArrayEquals(new Cycle[] { c0, c1, c0, c1, c0, c1 }, index);
    }

    @Test
    void testAreSymbolsInCyclicOrder() {
        assertTrue(areSymbolsInCyclicOrder(beta.getInverse(), alpha.getSymbols()));
        assertFalse(areSymbolsInCyclicOrder(beta, alpha.getSymbols()));
    }

    @Test
    void testIsOriented() {
        assertTrue(isOriented(beta, alpha.getInverse()));
        assertFalse(isOriented(beta, alpha));
    }

    @Test
    void byteTranspositionMatchesTheCyclicBlockMove() {
        assertArrayEquals(new byte[] { 0, 4, 5, 6, 1, 2, 3 },
                CyclicOrderOperationsTestSupport.applyTransposition(new byte[] { 0, 1, 2, 3, 4, 5, 6 }, 1, 4, 7));
    }
}
