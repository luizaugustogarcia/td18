package br.unb.cic.td18.permutation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CycleTest {

    private final Cycle cycle = CycleTestSupport.of("0 1 2 3 4 5");

    @Test
    void getSymbols() {
        assertArrayEquals(new int[] { 0, 1, 2, 3, 4, 5 }, cycle.getSymbols());
    }

    @Test
    void getMaxSymbol() {
        assertEquals(5, cycle.getMaxSymbol());
    }

    @Test
    void getMinSymbol() {
        assertEquals(0, cycle.getMinSymbol());
    }

    @Test
    void getInverse() {
        assertEquals(CycleTestSupport.of("0 5 4 3 2 1"), cycle.getInverse());
    }

    @Test
    void getNorm() {
        assertEquals(5, CycleTestSupport.getNorm(cycle));
    }

    @Test
    void isEven() {
        assertTrue(CycleTestSupport.of("0 1 2 3 4").isEven());
        assertFalse(cycle.isEven());
    }

    @Test
    void image() {
        assertEquals(1, cycle.image(0));
    }

    @Test
    void pow() {
        assertEquals(2, CycleTestSupport.pow(cycle, 0, 2));
    }

    @Test
    void getK() {
        assertEquals(2, CycleTestSupport.getK(cycle, 0, 2));
    }

    @Test
    void getStartingBy() {
        assertArrayEquals(new int[] { 2, 3, 4, 5, 0, 1 }, cycle.startingBy(2).getSymbols());
    }

    @Test
    void getNumberOfEvenCycles() {
        assertEquals(0, CycleTestSupport.getNumberOfEvenCycles(cycle));
        assertEquals(1, CycleTestSupport.getNumberOfEvenCycles(CycleTestSupport.of("0 1 2")));
    }

    @Test
    void indexOf() {
        assertEquals(3, cycle.indexOf(3));
    }

    @Test
    void contains() {
        assertTrue(cycle.contains(3));
        assertFalse(cycle.contains(6));
    }

    @Test
    void isLong() {
        assertTrue(CycleTestSupport.isLong(cycle));
        assertFalse(CycleTestSupport.isLong(CycleTestSupport.of("0 1 2")));
    }
}
