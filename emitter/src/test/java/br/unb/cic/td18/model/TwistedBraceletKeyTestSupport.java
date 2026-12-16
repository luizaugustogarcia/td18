package br.unb.cic.td18.model;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.val;
import java.util.Arrays;
import java.util.Objects;
import static br.unb.cic.td18.model.TwistedBraceletKey.*;

/** Helpers used only by the test suite. */
public final class TwistedBraceletKeyTestSupport {
    private TwistedBraceletKeyTestSupport() {}

    public static CyclicTargetCandidate canonicalRepresentative(TwistedBraceletKey self) {
        return CyclicTargetCandidateTestSupport.fromEncodingWord(self.canonicalWord);
    }
}
