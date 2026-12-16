package br.unb.cic.td18.certificate;

import br.unb.cic.td18.permutation.Cycle;

import java.util.List;
import java.util.Objects;

/**
 * A complete witness or a replayable prefix closed by an established diameter.
 */
public record SortingCertificate(Kind kind, List<Cycle> transpositions) {

    public enum Kind {

        COMPLETE, DIAMETER_CLOSURE
    }

    public SortingCertificate {
        Objects.requireNonNull(kind);
        transpositions = List.copyOf(transpositions);
    }

    public static SortingCertificate complete(final List<Cycle> transpositions) {
        return new SortingCertificate(Kind.COMPLETE, transpositions);
    }

    public static SortingCertificate closure(final List<Cycle> transpositions) {
        return new SortingCertificate(Kind.DIAMETER_CLOSURE, transpositions);
    }
}
