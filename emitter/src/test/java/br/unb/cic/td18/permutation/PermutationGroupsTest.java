package br.unb.cic.td18.permutation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PermutationGroupsTest {

    @Test
    void testComputeProduct() {
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation(CycleTestSupport.of("0 1 2 3 4 5 6")),
                PermutationGroupsTestSupport.computeProduct(CycleTestSupport.of("0 4 1"), CycleTestSupport.of("0 4 5 6 1 2 3")));
    }

    @Test
    void testComputeProductNotIncluding1Cycles() {
        assertEquals(new MulticyclePermutation(),
                PermutationGroupsTestSupport.computeProduct(false, CycleTestSupport.of("0 1 2 3 4 5"), CycleTestSupport.of("0 1 2 3 4 5").getInverse()));
    }

    @Test
    void testComputeProductIncluding1Cycles() {
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation("(0)(1)(2)(3)(4)(5)"),
                PermutationGroupsTestSupport.computeProduct(true, CycleTestSupport.of("0 1 2 3 4 5"), CycleTestSupport.of("0 1 2 3 4 5").getInverse()));
    }
}
