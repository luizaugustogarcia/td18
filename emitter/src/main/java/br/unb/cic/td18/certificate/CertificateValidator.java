package br.unb.cic.td18.certificate;

import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import lombok.val;

import java.util.List;

/**
 * Replays a witness and verifies only intrinsic certificate obligations.
 */
public final class CertificateValidator {

    private CertificateValidator() {
    }

    public static void validate(final CyclicTargetPair pair, final List<Cycle> transpositions, final int allowance) {
        validate(pair, SortingCertificate.complete(transpositions), allowance);
    }

    /**
     * Replays every transposition, then derives the required budget from the actual remainder.
     */
    public static int requiredAllowance(final CyclicTargetPair pair, final SortingCertificate result) {
        val transpositions = result.transpositions();
        final int n = pair.getCurrentCycle().size();
        val omega = new int[n];
        for (int symbol = 0; symbol < n; symbol++) {
            omega[symbol] = symbol;
        }
        for (val cycle : pair.getAlgebraicPermutation()) {
            final int[] symbols = cycle.getSymbols();
            for (int i = 0; i < symbols.length; i++) {
                omega[symbols[i]] = symbols[(i + 1) % symbols.length];
            }
        }

        // Allocate replay state once. Omitted algebraic symbols remain fixed points.
        final int[] beta = transpositions.isEmpty() ? null : pair.getCurrentCycle().getSymbols().clone();
        final int[] positions = transpositions.isEmpty() ? null : new int[n];
        final int[] scratch = transpositions.isEmpty() ? null : new int[n];
        final int[] target = transpositions.isEmpty() ? null : new int[n];
        if (!transpositions.isEmpty()) {
            for (int i = 0; i < n; i++) {
                positions[beta[i]] = i;
            }

            final int[] targetSymbols = pair.getTargetCycle().getSymbols();
            for (int i = 0; i < n; i++) {
                target[targetSymbols[i]] = targetSymbols[(i + 1) % n];
            }
        }
        for (val move : transpositions) {
            if (move.size() != 3) {
                throw new IllegalArgumentException("A move must contain three distinct symbols");
            }

            final int a = move.get(0), b = move.get(1), c = move.get(2);
            if (a == b || b == c || a == c) {
                throw new IllegalArgumentException("A move must contain three distinct symbols");
            }
            if (a < 0 || b < 0 || c < 0 || a >= n || b >= n || c >= n) {
                throw new IllegalArgumentException("Move is not an ordered triple in the current cyclic order: " + move);
            }

            final int first = positions[a], second = positions[b], third = positions[c];
            if (!(first < second && second < third)) {
                throw new IllegalArgumentException("Move is not an ordered triple in the current cyclic order: " + move);
            }

            // omega' = omega * (a b c)^-1; swap beta's two adjacent blocks.
            final int oldA = omega[a], oldB = omega[b];
            omega[a] = omega[c];
            omega[b] = oldA;
            omega[c] = oldB;
            System.arraycopy(beta, first, scratch, 0, third - first);
            System.arraycopy(scratch, second - first, beta, first, third - second);
            System.arraycopy(scratch, 0, beta, first + third - second, second - first);
            for (int i = first; i < third; i++) {
                positions[beta[i]] = i;
            }

            for (int i = 0; i < n; i++) {
                if (omega[beta[(i + 1) % n]] != target[beta[i]]) {
                    throw new IllegalArgumentException("Certificate move does not preserve the cyclic target: " + move);
                }
            }
        }

        int nonfixed = 0;
        for (int symbol = 0; symbol < n; symbol++) {
            if (omega[symbol] != symbol) {
                nonfixed++;
            }
        }
        if (result.kind() == SortingCertificate.Kind.COMPLETE) {
            if (nonfixed != 0) {
                throw new IllegalArgumentException("Certificate does not sort the algebraic permutation");
            }

            return transpositions.size();
        }

        final int diameter = KnownDiameters.knownDiameter(nonfixed);
        if (diameter == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Closure uses an unknown diameter");
        }

        return Math.addExact(transpositions.size(), diameter);
    }

    public static void validate(final CyclicTargetPair pair, final SortingCertificate result, final int allowance) {
        if (allowance < 0 || requiredAllowance(pair, result) > allowance) {
            throw new IllegalArgumentException("Sorting result does not close the requested move budget");
        }
    }
}
