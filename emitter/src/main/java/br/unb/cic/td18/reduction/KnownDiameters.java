package br.unb.cic.td18.reduction;

/**
 * Known transposition diameters, indexed by the cyclic-target domain size.
 */
public final class KnownDiameters {

    public static final int ROOT_SYMBOLS = 19;
    public static final int MAX_ALLOWANCE = 10;
    private static final int[] TD = { 0, 0, 1, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 8, 8, 9, 9, 10 };

    private KnownDiameters() {
    }

    /**
     * Returns TD(N-1), or Integer.MAX_VALUE when no diameter is assumed.
     */
    public static int knownDiameter(final int cyclicDomain) {
        if (cyclicDomain < 0) {
            throw new IllegalArgumentException("The cyclic domain cannot be negative");
        }
        if (cyclicDomain <= 1) {
            return 0;
        }

        return cyclicDomain < ROOT_SYMBOLS ? TD[cyclicDomain - 1] : Integer.MAX_VALUE;
    }

}
