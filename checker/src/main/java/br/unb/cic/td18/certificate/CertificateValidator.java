package br.unb.cic.td18.certificate;

import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import br.unb.cic.td18.permutation.PermutationGroups;
import br.unb.cic.td18.search.CyclicOrderOperations;
import lombok.val;

import java.util.List;

/**
 * Replays a witness and verifies only intrinsic certificate obligations.
 */
public final class CertificateValidator {

    private CertificateValidator() {
    }

    /**
     * Replays every transposition, then derives the required budget from the actual remainder.
     */
    public static int requiredAllowance(final CyclicTargetPair pair, final SortingCertificate result) {
        val transpositions = result.transpositions();
        val target = pair.getTargetCycle();
        Cycle beta = pair.getCurrentCycle();
        MulticyclePermutation omega = pair.getAlgebraicPermutation();
        for (val move : transpositions) {
            requireApplicable(beta, move);
            omega = PermutationGroups.computeProduct(omega, move.getInverse());
            beta = CyclicOrderOperations.applyTransposition(beta, move);

            val currentTarget = PermutationGroups.computeProduct(true, beta.size(), omega, beta);
            if (!currentTarget.equals(new MulticyclePermutation(target))) {
                throw new IllegalArgumentException("Certificate move does not preserve the cyclic target: " + move);
            }
        }
        if (result.kind() == SortingCertificate.Kind.COMPLETE) {
            if (!omega.isIdentity()) {
                throw new IllegalArgumentException("Certificate does not sort the algebraic permutation");
            }

            return transpositions.size();
        }

        int nonfixed = 0;
        for (int symbol = 0; symbol < beta.size(); symbol++) {
            if (omega.image(symbol) != symbol) {
                nonfixed++;
            }
        }

        final int diameter = KnownDiameters.knownDiameter(nonfixed);
        if (diameter == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Closure uses an unknown diameter");
        }

        return Math.addExact(transpositions.size(), diameter);
    }

    /**
     * Replays once, validates the upper bound, and returns it for requested-budget comparisons.
     */
    public static int validatedRequiredAllowance(final CyclicTargetPair pair, final SortingCertificate result, final int allowance) {
        if (allowance < 0) {
            throw new IllegalArgumentException("Sorting result does not close the requested move budget");
        }

        final int required = requiredAllowance(pair, result);
        if (required > allowance) {
            throw new IllegalArgumentException("Sorting result does not close the requested move budget");
        }

        return required;
    }

    private static void requireApplicable(final Cycle beta, final Cycle move) {
        if (move.size() != 3 || move.get(0) == move.get(1) || move.get(1) == move.get(2) || move.get(0) == move.get(2)) {
            throw new IllegalArgumentException("A move must contain three distinct symbols");
        }

        final int first = beta.indexOf(move.get(0));
        final int second = beta.indexOf(move.get(1));
        final int third = beta.indexOf(move.get(2));
        if (first < 0 || second < 0 || third < 0 || !(first < second && second < third)) {
            throw new IllegalArgumentException("Move is not an ordered triple in the current cyclic order: " + move);
        }
    }
}
