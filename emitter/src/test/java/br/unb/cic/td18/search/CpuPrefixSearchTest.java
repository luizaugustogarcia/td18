package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.reduction.CyclicTargetTranspositionsTestSupport;

import br.unb.cic.td18.bracelet.DirectTwistedBraceletGeneratorTestSupport;

import br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator;
import br.unb.cic.td18.certificate.CertificateValidator;
import br.unb.cic.td18.certificate.SortingCertificate;
import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class CpuPrefixSearchTest {

    @Test
    void allValidPairsThroughSixSymbolsMatchIndependentRestrictedSearch() {
        for (int n = 1; n <= 6; n++) {
            val beta = new int[n];
            Arrays.setAll(beta, i -> i);
            permute(beta.clone(),
                    0,
                    omega -> {
                        if (!hasCyclicTarget(omega)) {
                            return;
                        }

                        val input = pair(omega, beta);
                        for (int sortingAllowance = 1; sortingAllowance <= 3; sortingAllowance++) {
                            val result = CpuPrefixSearchTestSupport.search(input, sortingAllowance, sortingAllowance, Integer.MAX_VALUE);
                            assertEquals(oracle(omega, beta, 0, sortingAllowance),
                                    result.isPresent(),
                                    "omega=" + Arrays.toString(omega) + " budget=" + sortingAllowance);
                            result.ifPresent(record -> check(input, record));
                            if (result.isPresent()) {
                                CertificateValidator.validate(input, result.orElseThrow(), sortingAllowance);
                            }
                        }
                    });
        }
    }

    @Test
    void fixedPointsAreCountedAtDepthZeroAndAfterMoves() {
        final int[] omega = { 0, 2, 3, 1, 5, 6, 4 }, beta = { 0, 1, 2, 3, 4, 5, 6 };
        val input = pair(omega, beta);
        val result = CpuPrefixSearchTestSupport.search(input, 2, 3, 8192).orElseThrow();
        assertEquals(SortingCertificate.Kind.DIAMETER_CLOSURE, result.kind());
        assertEquals(1, result.transpositions().size());
        CertificateValidator.validate(input, result, 2);
        assertTrue(CpuPrefixSearchTestSupport.search(input, 1, 3, 8192).isEmpty());

        val initial = CpuPrefixSearchTestSupport.search(input, 4, 0, 0).orElseThrow();
        assertTrue(initial.transpositions().isEmpty());
        CertificateValidator.validate(input, initial, 4);

        val identity = CpuPrefixSearchTestSupport.search(pair(beta, beta), 1, 0, 0).orElseThrow();
        assertEquals(SortingCertificate.Kind.COMPLETE, identity.kind());
        assertTrue(identity.transpositions().isEmpty());
    }

    @Test
    void boundsProduceMissesAndLeaveTheOriginalObligationUntouched() {
        val input = pair(new int[] { 1, 2, 0, 4, 5, 3 }, new int[] { 0, 1, 2, 3, 4, 5 });
        val before = input.toString();
        assertTrue(CpuPrefixSearchTestSupport.search(input, 2, 0, 8192).isEmpty());
        assertTrue(CpuPrefixSearchTestSupport.search(input, 2, 3, 0).isEmpty());

        val first = CpuPrefixSearchTestSupport.search(input, 2, 3, 8192).orElseThrow();
        val second = CpuPrefixSearchTestSupport.search(input, 2, 3, 8192).orElseThrow();
        assertEquals(first, second);
        assertEquals(before, input.toString());
        assertThrows(IllegalArgumentException.class, () -> CpuPrefixSearchTestSupport.search(input, 0, 3, 8192));
        assertThrows(IllegalArgumentException.class, () -> CpuPrefixSearchTestSupport.search(input, 2, -1, 8192));
        assertThrows(IllegalArgumentException.class, () -> CpuPrefixSearchTestSupport.search(input, 2, 3, -1));
    }

    @Test
    void totallyUnorientedStatesUseActualSortingPrefixes() {
        val closed = new AtomicInteger();
        DirectTwistedBraceletGeneratorTestSupport.generateRepresentatives(new int[] { 3, 2, 2 }, new boolean[3], input -> {
                    val result = CpuPrefixSearchTestSupport.search(input, 3, 3, Integer.MAX_VALUE);
                    if (result.isPresent()) {
                        assertFalse(result.orElseThrow().transpositions().isEmpty());
                        check(input, result.orElseThrow());
                        CertificateValidator.validate(input, result.orElseThrow(), 3);
                        closed.incrementAndGet();
                    }
                });
        assertTrue(closed.get() > 0);
    }

    @Test
    void closureIsCheckedAtTheThirdDepthOfATotallyUnorientedPrefix() {
        val input = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 5 2)(1 7 3)(4 8 6)"),
                Cycle.of(0, 1, 2, 3, 4, 5, 6, 7, 8));
        assertTrue(CpuPrefixSearchTestSupport.search(input, 4, 2, 8192).isEmpty());

        val result = CpuPrefixSearchTestSupport.search(input, 4, 3, 8192).orElseThrow();
        assertEquals(3, result.transpositions().size());
        assertEquals(SortingCertificate.Kind.DIAMETER_CLOSURE, result.kind());
        check(input, result);
        CertificateValidator.validate(input, result, 4);
    }

    @Test
    void consecutiveEvenLengthSupportClosesAfterVirtualContractionAcrossTheOrigin() {
        final int[] order = java.util.stream.IntStream.range(0, 15).toArray();
        val input = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0)(1 5 9 13)(2 7 10 8)(14 11 3)(12 6 4)"),
                Cycle.of(order).startingBy(2));
        // Fourteen nonfixed symbols need eight moves initially. The first
        // consecutive support creates two fixed points, leaving TD(11)=6.
        val result = CpuPrefixSearchTestSupport.search(input, 7, 1, 1).orElseThrow();
        assertEquals(List.of(Cycle.of(5, 9, 1)), result.transpositions());
        assertEquals(SortingCertificate.Kind.DIAMETER_CLOSURE, result.kind());
        check(input, result);
        CertificateValidator.validate(input, result, 7);
    }

    @Test
    void positiveGainPrefixesReachClosureBeforeTheCubicScanConsumesTheBudget() {
        val input = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 4 2)(1 5 3)(6 10 8)(7 14 9)(11 17 13)(12 15)(16 18)"),
                Cycle.of(java.util.stream.IntStream.range(0, 19).toArray()));
        assertTrue(CyclicTargetTranspositionsTestSupport.isTotallyUnoriented(java.util.stream.IntStream.range(0, 19).map(input.getAlgebraicPermutation()::image).toArray(), input.getCurrentCycle().getSymbols()));

        val result = CpuPrefixSearchTestSupport.search(input, 10, 3, 8192).orElseThrow();
        assertEquals(3, result.transpositions().size());
        assertEquals(SortingCertificate.Kind.DIAMETER_CLOSURE, result.kind());
        check(input, result);
        CertificateValidator.validate(input, result, 10);
    }

    private static void check(final CyclicTargetPair input, final SortingCertificate result) {
        val omega = new int[input.getCurrentCycle().size()];
        Arrays.setAll(omega, input.getAlgebraicPermutation()::image);

        Cycle beta = input.getCurrentCycle();
        for (val move : result.transpositions()) {
            final int a = move.get(0), b = move.get(1), c = move.get(2);
            assertTrue(beta.indexOf(a) < beta.indexOf(b) && beta.indexOf(b) < beta.indexOf(c));
            assertNotEquals(a, omega[a]);
            assertNotEquals(b, omega[b]);
            assertNotEquals(c, omega[c]);

            final int oldOdd = oddCycles(omega);
            final int oa = omega[a], ob = omega[b], oc = omega[c];
            omega[a] = oc;
            omega[b] = oa;
            omega[c] = ob;

            final int delta = oddCycles(omega) - oldOdd;
            assertTrue(delta == 0 || delta == 2);
            beta = CyclicOrderOperationsTestSupport.applyTransposition(beta, move);
        }
    }

    private static boolean oracle(final int[] omega, final int[] beta, final int used, final int sortingAllowance) {
        int nonfixed = 0;
        for (int symbol = 0; symbol < omega.length; symbol++) {
            if (omega[symbol] != symbol) {
                nonfixed++;
            }
        }
        if (KnownDiameters.knownDiameter(nonfixed) <= sortingAllowance - used) {
            return true;
        }
        if (used == sortingAllowance) {
            return false;
        }

        final int odd = oddCycles(omega);
        for (int i = 0; i < beta.length - 2; i++) {
            for (int j = i + 1; j < beta.length - 1; j++) {
                for (int k = j + 1; k < beta.length; k++) {
                    final int a = beta[i], b = beta[j], c = beta[k];
                    if (omega[a] == a || omega[b] == b || omega[c] == c) {
                        continue;
                    }

                    final int[] next = omega.clone();
                    next[a] = omega[c];
                    next[b] = omega[a];
                    next[c] = omega[b];

                    final int delta = oddCycles(next) - odd;
                    if (delta != 0 && delta != 2) {
                        continue;
                    }

                    final int[] order = beta.clone();
                    System.arraycopy(beta, j, order, i, k - j);
                    System.arraycopy(beta, i, order, i + k - j, j - i);
                    if (oracle(next, order, used + 1, sortingAllowance)) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static int oddCycles(final int[] omega) {
        val seen = new boolean[omega.length];
        int odd = 0;
        for (int symbol = 0; symbol < omega.length; symbol++) {
            if (!seen[symbol]) {
                int current = symbol, length = 0;
                do {
                    seen[current] = true;
                    length++;
                    current = omega[current];
                } while (current != symbol);

                odd += length & 1;
            }
        }

        return odd;
    }

    private static CyclicTargetPair pair(final int[] omega, final int[] beta) {
        val cycles = new MulticyclePermutation();
        val seen = new boolean[omega.length];
        for (int symbol = 0; symbol < omega.length; symbol++) {
            if (!seen[symbol]) {
                val symbols = new ArrayList<Integer>();
                int current = symbol;
                do {
                    seen[current] = true;
                    symbols.add(current);
                    current = omega[current];
                } while (current != symbol);

                cycles.add(Cycle.of(symbols.stream().mapToInt(Integer::intValue).toArray()));
            }
        }

        return CyclicTargetPair.of(cycles, Cycle.of(beta));
    }

    private static boolean hasCyclicTarget(final int[] omega) {
        int current = 0, count = 0;
        do {
            current = omega[(current + 1) % omega.length];
            count++;
        } while (current != 0 && count <= omega.length);

        return count == omega.length;
    }

    private static void permute(final int[] values, final int index, final Consumer<int[]> sink) {
        if (index == values.length) {
            sink.accept(values.clone());
            return;
        }
        for (int next = index; next < values.length; next++) {
            int value = values[next];
            values[next] = values[index];
            values[index] = value;
            permute(values, index + 1, sink);
            value = values[next];
            values[next] = values[index];
            values[index] = value;
        }
    }
}
