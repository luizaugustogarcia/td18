package br.unb.cic.td18.certificate;

import br.unb.cic.td18.permutation.Cycle;
import java.util.List;
import java.util.Objects;
import static br.unb.cic.td18.certificate.SortingCertificate.*;

/** Helpers used only by the test suite. */
public final class SortingCertificateTestSupport {
    private SortingCertificateTestSupport() {}

    public static SortingCertificate complete(final List<Cycle> transpositions) {
        return new SortingCertificate(Kind.COMPLETE, transpositions);
    }

    public static SortingCertificate closure(final List<Cycle> transpositions) {
        return new SortingCertificate(Kind.DIAMETER_CLOSURE, transpositions);
    }
}
