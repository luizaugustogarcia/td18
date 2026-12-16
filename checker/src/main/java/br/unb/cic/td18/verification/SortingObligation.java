package br.unb.cic.td18.verification;

import br.unb.cic.td18.reduction.CyclicTargetTranspositions;
import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;

import java.util.Objects;

/**
 * A contracted obligation with its explicit sorting budget.
 */
record SortingObligation(int allowance, CyclicTargetPair pair) {

    SortingObligation {
        Objects.requireNonNull(pair);
        if (allowance < 1 || allowance > KnownDiameters.MAX_ALLOWANCE) {
            throw new IllegalArgumentException("Invalid reconstruction budget");
        }
        if (CyclicTargetTranspositions.fixedSymbolCount(CyclicTargetTranspositions.algebraicImages(pair)) != 0) {
            throw new IllegalArgumentException("Reconstruction states must be contracted");
        }
    }
}
