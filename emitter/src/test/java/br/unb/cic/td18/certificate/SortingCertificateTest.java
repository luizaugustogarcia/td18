package br.unb.cic.td18.certificate;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SortingCertificateTest {

    private static CyclicTargetPair pair() {
        return CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 2 4 6 1 3 5)"), Cycle.of(0, 1, 2, 3, 4, 5, 6));
    }

    @Test
    void closureReplaysFourMovesWithZeroFixedPointGain() {
        val transpositions = List.of(Cycle.of(0, 1, 2), Cycle.of(1, 0, 2), Cycle.of(0, 1, 2), Cycle.of(1, 0, 2));
        val record = SortingCertificate.closure(transpositions);
        assertEquals(8, CertificateValidator.requiredAllowance(pair(), record));
        CertificateValidator.validate(pair(), record, 8);
        assertThrows(IllegalArgumentException.class, () -> CertificateValidator.validate(pair(), record, 7));
        assertThrows(IllegalArgumentException.class,
                () -> CertificateValidator.validate(pair(), SortingCertificate.complete(transpositions), 8));
        assertEquals(record, CertificateCodec.decodeResult(CertificateCodec.resultFor(record)));
    }

    @Test
    void existingFixedPointsPermitAZeroMoveClosure() {
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0)(1 2 3)"), Cycle.of(0, 1, 2, 3));
        val record = SortingCertificate.closure(List.of());
        assertEquals(1, CertificateValidator.requiredAllowance(pair, record));
        assertEquals(record, CertificateCodec.decodeResult(new byte[] { 1, 0 }));
        CertificateValidator.validate(pair, record, 1);
        assertThrows(IllegalArgumentException.class, () -> CertificateValidator.validate(pair, record, 0));
    }

    @Test
    void unknownDiameterCannotCertifyTheNineteenSymbolDomain() {
        final int[] symbols = java.util.stream.IntStream.range(0, 19).toArray();
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(symbols)), Cycle.of(symbols));
        assertThrows(IllegalArgumentException.class,
                () -> CertificateValidator.validate(pair, SortingCertificate.closure(List.of()), 10));
    }

    @Test
    void codecRejectsUnknownKindsCountsTruncationAndPadding() {
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(new byte[0]));
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(new byte[] { 2, 0 }));
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(new byte[] { 1, 11 }));
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(new byte[] { 1, 1 }));
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(new byte[] { 1, 0, 0 }));

        val encoded = CertificateCodec.resultFor(SortingCertificate.closure(List.of(Cycle.of(0, 1, 2))));
        encoded[encoded.length - 1] |= 1;
        assertThrows(IllegalArgumentException.class, () -> CertificateCodec.decodeResult(encoded));
    }
}
