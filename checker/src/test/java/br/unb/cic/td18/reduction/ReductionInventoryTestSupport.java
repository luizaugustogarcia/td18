package br.unb.cic.td18.reduction;

import br.unb.cic.td18.reduction.AnnotatedCycleTypes;
import br.unb.cic.td18.reduction.IntegerPartitions;
import lombok.val;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static br.unb.cic.td18.reduction.ReductionInventory.*;

/** Helpers used only by the test suite. */
public final class ReductionInventoryTestSupport {
    private ReductionInventoryTestSupport() {}

    public static long directClasses(ReductionInventory.Root self) {
            self.requireCompleteCounts();
            return Math.subtractExact(Math.addExact(self.unoriented(), self.oriented()), self.supportCleared());
        }
}
