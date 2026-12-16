package br.unb.cic.td18.model;

import br.unb.cic.td18.permutation.PermutationTestSupport;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CyclicTargetCandidateTest {

    @Test
    void exposesCyclicTargetSemantics() {
        val omega = MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(0, 1, 2));
        val beta = Cycle.of(0, 1, 2);
        val pair = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(omega, beta);

        assertEquals(omega, pair.getAlgebraicPermutation());
        assertEquals(beta, pair.getCurrentCycle());
        assertEquals(PermutationTestSupport.times(omega, beta), pair.getProduct());
        assertTrue(CyclicTargetCandidateTestSupport.isRealizable(pair));

        val noncyclic = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(omega, beta.getInverse());
        assertFalse(CyclicTargetCandidateTestSupport.isRealizable(noncyclic));
        assertTrue(CyclicTargetCandidateTestSupport.asCyclicTargetPair(noncyclic).isEmpty());
        assertEquals(PermutationTestSupport.times(omega, beta).asNCycle(), CyclicTargetCandidateTestSupport.requireCyclicTargetPair(pair).getTargetCycle());
    }

    @Test
    void separatesConcreteEqualityFromBraceletEquivalence() {
        val candidate = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate("(0 9 7)(1 5 2 6 3)(4 10 8)");
        val rotated = CyclicTargetCandidateTestSupport.fromEncodingWord(candidate.standardizedEncodingWord().applyDihedralActionAndStandardize(1, false));

        assertNotEquals(candidate,
                rotated,
                "Concrete candidate equality must retain omega and beta");
        assertEquals(candidate.twistedBraceletKey(),
                rotated.twistedBraceletKey(),
                "Orbit equivalence belongs to the explicit bracelet key");
    }

    @Test
    void integerRanksHaveNoTwoDigitLimit() {
        val symbols = new int[101];
        for (var symbol = 0; symbol < symbols.length; symbol++) {
            symbols[symbol] = symbol;
        }

        val candidate = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(symbols)), Cycle.of(symbols.clone()));

        assertEquals(101, candidate.standardizedEncodingWord().rankAt(100));
    }

    @Test
    void canonicalRepresentativeIsIdempotent() {
        val candidate = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate("(0 9 7)(1 5 2 6 3)(4 10 8)");

        assertSame(CyclicTargetCandidateTestSupport.canonicalRepresentative(candidate), CyclicTargetCandidateTestSupport.canonicalRepresentative(candidate));
    }

    @Test
    void fixedPointsAreSingletonColorsInTheCanonicalWord() {
        val beta = Cycle.of(0, 1, 2, 3);
        val implicitIdentity = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(new MulticyclePermutation(), beta);
        val explicitIdentity = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(MulticyclePermutationTestSupport.newMulticyclePermutation("(0)(1)(2)(3)"), beta);

        assertEquals("[1,2,3,4]", implicitIdentity.standardizedEncodingWord().toString());
        assertEquals(implicitIdentity.twistedBraceletKey(),
                explicitIdentity.twistedBraceletKey());
        assertEquals(implicitIdentity, CyclicTargetCandidateTestSupport.canonicalRepresentative(implicitIdentity));
    }
}
