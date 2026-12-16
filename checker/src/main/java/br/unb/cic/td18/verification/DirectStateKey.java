package br.unb.cic.td18.verification;

import br.unb.cic.td18.certificate.CertificateCodec;
import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import lombok.val;

/**
 * Version-2 reconstruction keys. Contract every fixed point before admission.
 */
public final class DirectStateKey {

    private DirectStateKey() {
    }

    public static byte[] encode(final CyclicTargetPair pair, final int allowance) {
        if (allowance < 1 || allowance > ThreeTranspositionReductionRule.ROOT_ALLOWANCE) {
            throw new IllegalArgumentException("Budget must be 1..10");
        }

        final int n = pair.getCurrentCycle().size();
        val key = new byte[3 + CertificateCodec.keyLength(n)];
        key[0] = CheckerStateStorage.VERSION;
        key[1] = (byte) allowance;
        key[2] = (byte) n;
        CertificateCodec.writeFixedPointFreeCanonicalKey(pair, key, 3);

        return key;
    }
}
