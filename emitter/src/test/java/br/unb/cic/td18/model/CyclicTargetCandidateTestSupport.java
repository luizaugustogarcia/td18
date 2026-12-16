package br.unb.cic.td18.model;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import br.unb.cic.td18.permutation.PermutationGroups;
import br.unb.cic.td18.search.CyclicOrderOperations;
import lombok.val;
import java.util.Arrays;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import static br.unb.cic.td18.model.CyclicTargetCandidate.*;

/** Helpers used only by the test suite. */
public final class CyclicTargetCandidateTestSupport {
    private CyclicTargetCandidateTestSupport() {}

    private static final java.util.Map<CyclicTargetCandidate, CyclicTargetCandidate> REPRESENTATIVES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    public static CyclicTargetCandidate newCyclicTargetCandidate(final MulticyclePermutation omega, final Cycle beta) {
        CyclicTargetCandidate self = new CyclicTargetCandidate(omega, beta, false);
        return self;
    }

    public static CyclicTargetCandidate newCyclicTargetCandidate(final MulticyclePermutation omega) {
        CyclicTargetCandidate self = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(omega, canonicalCycle(MulticyclePermutationTestSupport.getNumberOfSymbols(omega)));
        return self;
    }

    public static CyclicTargetCandidate newCyclicTargetCandidate(final String omega) {
        CyclicTargetCandidate self = CyclicTargetCandidateTestSupport.newCyclicTargetCandidate(MulticyclePermutationTestSupport.newMulticyclePermutation(omega));
        return self;
    }

    public static CyclicTargetCandidate fromEncodingWord(final EncodingWord word) {
        val beta = canonicalCycle(word.length());
        val candidate = new CyclicTargetCandidate(word.decodeAlgebraicPermutation(), beta, true);
        candidate.validateEncodedOrientations(word);

        return candidate;
    }

    public static boolean isRealizable(CyclicTargetCandidate self) {
        val rho = self.getProduct();
        return rho.size() == 1 && rho.asNCycle().size() == self.beta.size();
    }

    public static Optional<CyclicTargetPair> asCyclicTargetPair(CyclicTargetCandidate self) {
        if (self instanceof CyclicTargetPair pair) return Optional.of(pair);
        return CyclicTargetPairTestSupport.from(self);
    }

    public static CyclicTargetPair requireCyclicTargetPair(CyclicTargetCandidate self) {
        return CyclicTargetCandidateTestSupport.asCyclicTargetPair(self).orElseThrow(() -> new IllegalStateException("The candidate product omega * beta is not an N-cycle: " + self));
    }

    public static Stream<DihedralOrbitWord> dihedralOrbitWords(CyclicTargetCandidate self) {
        val word = self.standardizedEncodingWord();
        return IntStream.range(0, word.length()).boxed().flatMap(shift -> Stream.of(new DihedralOrbitWord(word.applyDihedralActionAndStandardize(shift, false), shift, false),
                new DihedralOrbitWord(word.applyDihedralActionAndStandardize(shift, true), shift, true)));
    }

    public static CyclicTargetCandidate canonicalRepresentative(CyclicTargetCandidate self) {
        if (self instanceof CyclicTargetPair pair) return pair.canonicalRepresentative();
        var result = REPRESENTATIVES.get(self);
        if (result == null) {
            synchronized (self) {
                result = REPRESENTATIVES.get(self);
                if (result == null) {
                    val key = self.twistedBraceletKey();
                    result = TwistedBraceletKeyTestSupport.canonicalRepresentative(key);
                    result.twistedBraceletKey = key;
                    REPRESENTATIVES.put(result, result);
                    REPRESENTATIVES.put(self, result);
                }
            }
        }

        return result;
    }
}
