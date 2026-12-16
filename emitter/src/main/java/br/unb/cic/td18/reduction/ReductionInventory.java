package br.unb.cic.td18.reduction;

import br.unb.cic.td18.reduction.AnnotatedCycleTypes;
import br.unb.cic.td18.reduction.IntegerPartitions;
import lombok.val;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Built-in reduction inventory. Every required row must be present and valid.
 */
public final class ReductionInventory {

    private ReductionInventory() {
    }

    public record Root(int number, int[] partition, long unoriented, long oriented, long supportCleared) {

        public Root {
            partition = partition.clone();

            final boolean pending = unoriented == -1 && oriented == -1 && supportCleared == -1;
            if (number < 1 || !pending && (unoriented < 0 || oriented < 0 || supportCleared < 0 || supportCleared > oriented)) {
                throw new IllegalArgumentException("Invalid three-transposition reduction root counts");
            }
        }

        @Override
        public int[] partition() {
            return partition.clone();
        }

        public boolean countsComplete() {
            return unoriented >= 0;
        }

        public void requireCompleteCounts() {
            if (!countsComplete()) {
                throw new IllegalStateException("Pending three-transposition reduction count at partition " + number);
            }
        }

        public long directClasses() {
            requireCompleteCounts();
            return Math.subtractExact(Math.addExact(unoriented, oriented), supportCleared);
        }
    }

    public record ReducedPairType(int number, int[] partition, boolean[] orientedByPart) {

        public ReducedPairType {
            partition = partition.clone();
            orientedByPart = orientedByPart.clone();
        }

        @Override
        public int[] partition() {
            return partition.clone();
        }

        @Override
        public boolean[] orientedByPart() {
            return orientedByPart.clone();
        }

        public boolean isSettledByElementaryBound() {
            if (KnownDiameters.knownDiameter(ThreeTranspositionReductionRule.REDUCED_PAIR_SYMBOLS) <= ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE) {
                return true;
            }
            for (int i = 0; i < partition.length; i++) {
                if (partition[i] == 3 && orientedByPart[i]) {
                    return 1 + KnownDiameters.knownDiameter(ThreeTranspositionReductionRule.REDUCED_PAIR_SYMBOLS - 3) <= ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE;
                }
            }

            return false;
        }
    }

    /**
     * Complete retained-root census for the reduction gaining five fixed
     * symbols in three transpositions.
     */
    public static List<Root> roots() {
        final List<Root> rows = List.of(
                new Root(1, new int[] { 19 }, 0, 0, 0),
                new Root(2, new int[] { 15, 2, 2 }, 0, 0, 0),
                new Root(3, new int[] { 14, 3, 2 }, 0, 0, 0),
                new Root(4, new int[] { 13, 4, 2 }, 0, 0, 0),
                new Root(5, new int[] { 13, 3, 3 }, 0, 0, 0),
                new Root(6, new int[] { 12, 5, 2 }, 0, 0, 0),
                new Root(7, new int[] { 12, 4, 3 }, 0, 0, 0),
                new Root(8, new int[] { 11, 6, 2 }, 0, 0, 0),
                new Root(9, new int[] { 11, 5, 3 }, 0, 0, 0),
                new Root(10, new int[] { 11, 4, 4 }, 0, 1, 0),
                new Root(11, new int[] { 11, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(12, new int[] { 10, 7, 2 }, 0, 0, 0),
                new Root(13, new int[] { 10, 6, 3 }, 0, 0, 0),
                new Root(14, new int[] { 10, 5, 4 }, 0, 0, 0),
                new Root(15, new int[] { 10, 3, 2, 2, 2 }, 0, 0, 0),
                new Root(16, new int[] { 9, 8, 2 }, 0, 0, 0),
                new Root(17, new int[] { 9, 7, 3 }, 0, 0, 0),
                new Root(18, new int[] { 9, 6, 4 }, 0, 0, 0),
                new Root(19, new int[] { 9, 5, 5 }, 0, 1, 1),
                new Root(20, new int[] { 9, 4, 2, 2, 2 }, 0, 0, 0),
                new Root(21, new int[] { 9, 3, 3, 2, 2 }, 0, 0, 0),
                new Root(22, new int[] { 8, 8, 3 }, 0, 0, 0),
                new Root(23, new int[] { 8, 7, 4 }, 0, 0, 0),
                new Root(24, new int[] { 8, 6, 5 }, 0, 0, 0),
                new Root(25, new int[] { 8, 5, 2, 2, 2 }, 0, 0, 0),
                new Root(26, new int[] { 8, 4, 3, 2, 2 }, 0, 0, 0),
                new Root(27, new int[] { 8, 3, 3, 3, 2 }, 0, 0, 0),
                new Root(28, new int[] { 7, 7, 5 }, 0, 0, 0),
                new Root(29, new int[] { 7, 6, 6 }, 0, 1, 0),
                new Root(30, new int[] { 7, 6, 2, 2, 2 }, 0, 0, 0),
                new Root(31, new int[] { 7, 5, 3, 2, 2 }, 0, 0, 0),
                new Root(32, new int[] { 7, 4, 4, 2, 2 }, 0, 0, 0),
                new Root(33, new int[] { 7, 4, 3, 3, 2 }, 0, 0, 0),
                new Root(34, new int[] { 7, 3, 3, 3, 3 }, 0, 0, 0),
                new Root(35, new int[] { 7, 2, 2, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(36, new int[] { 6, 6, 3, 2, 2 }, 0, 0, 0),
                new Root(37, new int[] { 6, 5, 4, 2, 2 }, 0, 0, 0),
                new Root(38, new int[] { 6, 5, 3, 3, 2 }, 0, 0, 0),
                new Root(39, new int[] { 6, 4, 4, 3, 2 }, 0, 0, 0),
                new Root(40, new int[] { 6, 4, 3, 3, 3 }, 0, 0, 0),
                new Root(41, new int[] { 6, 3, 2, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(42, new int[] { 5, 5, 5, 2, 2 }, 0, 0, 0),
                new Root(43, new int[] { 5, 5, 4, 3, 2 }, 0, 0, 0),
                new Root(44, new int[] { 5, 5, 3, 3, 3 }, 0, 0, 0),
                new Root(45, new int[] { 5, 4, 4, 4, 2 }, 0, 0, 0),
                new Root(46, new int[] { 5, 4, 4, 3, 3 }, 0, 0, 0),
                new Root(47, new int[] { 5, 4, 2, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(48, new int[] { 5, 3, 3, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(49, new int[] { 4, 4, 4, 4, 3 }, 0, 0, 0),
                new Root(50, new int[] { 4, 4, 3, 2, 2, 2, 2 }, 0, 0, 0),
                new Root(51, new int[] { 4, 3, 3, 3, 2, 2, 2 }, 0, 0, 0),
                new Root(52, new int[] { 3, 3, 3, 3, 3, 2, 2 }, 0, 0, 0),
                new Root(53, new int[] { 3, 2, 2, 2, 2, 2, 2, 2, 2 }, 0, 0, 0));
        val expected = IntegerPartitions.generateAdmissibleCycleTypes(ThreeTranspositionReductionRule.ROOT_SYMBOLS);
        if (rows.size() != ThreeTranspositionReductionRule.ROOT_PARTITIONS || rows.size() != expected.size()) {
            throw new IllegalStateException("Incomplete retained-root inventory");
        }
        for (int i = 0; i < rows.size(); i++) {
            val row = rows.get(i);
            if (row.number() != i + 1 || !Arrays.equals(row.partition(), expected.get(i))) {
                throw new IllegalStateException("Missing, duplicate or out-of-order retained-root row");
            }
            row.requireCompleteCounts();
        }

        return rows;
    }

    public static List<ReducedPairType> reducedPairTypes() {
        final List<ReducedPairType> rows = new ArrayList<>();
        for (final int[] part : IntegerPartitions.generateAdmissibleCycleTypes(ThreeTranspositionReductionRule.REDUCED_PAIR_SYMBOLS)) {
            for (val annotation : AnnotatedCycleTypes.of(part)) {
                rows.add(new ReducedPairType(rows.size() + 1, part, annotation.oriented()));
            }
        }
        if (rows.size() != ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES) {
            throw new IllegalStateException("Wrong reduced-pair inventory");
        }

        return List.copyOf(rows);
    }
}
