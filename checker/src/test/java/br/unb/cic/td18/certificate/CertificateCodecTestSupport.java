package br.unb.cic.td18.certificate;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import static br.unb.cic.td18.certificate.CertificateCodec.*;

/** Helpers used only by the test suite. */
public final class CertificateCodecTestSupport {
    private CertificateCodecTestSupport() {}

    public static byte[] keyFor(final CyclicTargetPair pair) {
        for (int symbol = 0; symbol < pair.getCurrentCycle().size(); symbol++) {
            if (pair.getCurrentCycle().get(symbol) != symbol) {
                throw new IllegalArgumentException("Certificate keys require the normalized current cycle");
            }
        }

        val oneLine = MulticyclePermutationTestSupport.getOneLineNotation(pair.getAlgebraicPermutation());
        if (oneLine.length != pair.getCurrentCycle().size()) {
            throw new IllegalArgumentException("Certificate keys require an algebraic permutation on the full beta domain");
        }

        requireDomainSize(oneLine.length);

        val encoded = new byte[byteLength((long) CertificateCodec.SYMBOL_BITS * oneLine.length)];
        var bitOffset = 0;
        for (val image : oneLine) {
            bitOffset = CertificateCodecTestSupport.writeSymbol(encoded, bitOffset, Byte.toUnsignedInt(image));
        }

        return encoded;
    }

    public static byte[] valueFor(final List<Cycle> transpositions) {
        if (transpositions.isEmpty()) {
            throw new IllegalArgumentException("A certificate must contain at least one move");
        }

        val encoded = new byte[byteLength((long) CertificateCodec.TRIPLE_BITS * transpositions.size())];
        var bitOffset = 0;
        for (val move : transpositions) {
            if (move.size() != 3) {
                throw new IllegalArgumentException("A certificate move must be a symbol triple");
            }

            bitOffset = CertificateCodecTestSupport.writeSymbol(encoded, bitOffset, move.get(0));
            bitOffset = CertificateCodecTestSupport.writeSymbol(encoded, bitOffset, move.get(1));
            bitOffset = CertificateCodecTestSupport.writeSymbol(encoded, bitOffset, move.get(2));
        }

        return encoded;
    }

    public static byte[] resultFor(final SortingCertificate result) {
        if (result.transpositions().size() > 10) {
            throw new IllegalArgumentException("Certificate exceeds ten moves");
        }

        final byte[] payload = result.transpositions().isEmpty() ? new byte[0] : CertificateCodecTestSupport.valueFor(result.transpositions());
        val encoded = new byte[payload.length + 2];
        encoded[0] = (byte) result.kind().ordinal();
        encoded[1] = (byte) result.transpositions().size();
        System.arraycopy(payload, 0, encoded, 2, payload.length);

        return encoded;
    }

    public static int writeSymbol(final byte[] encoded, final int bitOffset, final int symbol) {
        CertificateCodecTestSupport.requireSymbol(symbol);
        for (var bit = 0; bit < CertificateCodec.SYMBOL_BITS; bit++) {
            final int valueBit = (symbol >>> (CertificateCodec.SYMBOL_BITS - 1 - bit)) & 1;
            final int outputBit = bitOffset + bit;
            encoded[outputBit / Byte.SIZE] |= (byte) (valueBit << (Byte.SIZE - 1 - outputBit % Byte.SIZE));
        }

        return bitOffset + CertificateCodec.SYMBOL_BITS;
    }

    public static void requireSymbol(final int symbol) {
        if (symbol < 0 || symbol >= CertificateCodec.SYMBOL_LIMIT) {
            throw new IllegalArgumentException("Certificate symbols must lie in 0.." + (CertificateCodec.SYMBOL_LIMIT - 1) + ": " + symbol);
        }
    }
}
