package br.unb.cic.td18.reduction;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class SupportClearingTest {

    @Test
    void onlyTheBudgetAdmittedLocalPowersAreAccepted() {
        final int[][] candidates = { { 5, 3, 0 }, { 7, 4, 1 }, { 9, 5, 0 }, { 9, 7, 1 }, { 11, 6, 1 }, { 13, 7, 1 }, { 13, 10, 1 }, { 13, 11, 1 }, { 15, 8, 0 } };
        for (final int[] candidate : candidates) {
            final int length = candidate[0], exponent = candidate[1];
            final int[] omega = IntStream.range(0, KnownDiameters.ROOT_SYMBOLS).toArray();
            final int[] support = IntStream.range(0, length).toArray();
            for (int x = 0; x < length; x++) {
                omega[x] = (x + exponent) % length;
            }

            assertEquals(candidate[2] == 1,
                    SupportClearing.isSupportClearingPower(omega, support, length),
                    "length=" + length + ", exponent=" + exponent);
        }
    }
}
