package br.unb.cic.td18.reduction;

/**
 * The active two-sided three-transposition reduction; checkpoint identity includes its allowances.
 */
public final class ThreeTranspositionReductionRule {

    public static final String ID = "td18-eriksson-three-v1";
    public static final int ROOT_SYMBOLS = KnownDiameters.ROOT_SYMBOLS;
    public static final int ROOT_ALLOWANCE = KnownDiameters.MAX_ALLOWANCE;
    public static final int ROOT_PARTITIONS = 53;
    public static final int REDUCED_PAIR_SYMBOLS = ROOT_SYMBOLS - 5;
    public static final int REDUCED_PAIR_ALLOWANCE = ROOT_ALLOWANCE - 3;
    public static final int REDUCED_PAIR_TYPES = 74;

    private ThreeTranspositionReductionRule() {
    }
}
