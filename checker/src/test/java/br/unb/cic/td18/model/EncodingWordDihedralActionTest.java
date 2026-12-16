package br.unb.cic.td18.model;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EncodingWordDihedralActionTest {

    @Test
    void distinguishedTwistedReflectionMatchesTheWorkedExample() {
        val word = StandardizedEncodingWordTestSupport.of(new int[] { 1, 2, 1, 2, 2, 1, 2, 2 }, new int[] { 0, 1, 0, 3, 5, 0, 2, 4 });

        val original = CyclicTargetCandidateTestSupport.fromEncodingWord(word);
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 5 2)(1 6 3 7 4)"),
                original.getAlgebraicPermutation());
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 6 4 2 7 5 3 1)"),
                original.getProduct());

        val reflectedWord = word.applyDihedralActionAndStandardize(0, true);
        assertEquals("[1,2_0,2_2,1,2_4,2_1,1,2_3]", reflectedWord.toString());

        val reflected = CyclicTargetCandidateTestSupport.fromEncodingWord(reflectedWord);
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 6 3)(1 5 2 7 4)"),
                reflected.getAlgebraicPermutation());
        assertEquals(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 5 3 1 7 6 4 2)"),
                reflected.getProduct());
        assertEquals(word, reflectedWord.applyDihedralActionAndStandardize(0, true));
    }

    @Test
    void implementationUsesTheTwistedDihedralIndexingAndDecoderAction() {
        val word = StandardizedEncodingWordTestSupport.of(new int[] { 1, 2, 1, 2, 2, 1, 2, 2 }, new int[] { 0, 1, 0, 3, 5, 0, 2, 4 });
        val omega = CyclicTargetCandidateTestSupport.fromEncodingWord(word).getAlgebraicPermutation();
        val inverse = MulticyclePermutationTestSupport.getInverse(omega);
        val n = word.length();

        for (var shift = 0; shift < n; shift++) {
            val directReflectedRotation = word.applyDihedralActionAndStandardize(shift, true);
            assertEquals(directReflectedRotation,
                    word.applyDihedralActionAndStandardize(0, true).applyDihedralActionAndStandardize(shift, false),
                    "transform(shift, true) must implement r_shift s");

            val groupRelation = word.applyDihedralActionAndStandardize(0, true).applyDihedralActionAndStandardize(shift, false).applyDihedralActionAndStandardize(0, true);
            assertEquals(word.applyDihedralActionAndStandardize(-shift, false),
                    groupRelation,
                    "The implementation must satisfy s r_shift s = r_-shift");

            val transformedOmega = CyclicTargetCandidateTestSupport.fromEncodingWord(directReflectedRotation).getAlgebraicPermutation();
            for (var symbol = 0; symbol < n; symbol++) {
                val reflectedSymbol = Math.floorMod(-shift - symbol, n);
                val expected = Math.floorMod(-shift - inverse.image(reflectedSymbol), n);
                assertEquals(expected,
                        transformedOmega.image(symbol),
                        "Decoder equivariance failed for reflected shift " + shift + " at symbol " + symbol);
            }
        }
    }
}
