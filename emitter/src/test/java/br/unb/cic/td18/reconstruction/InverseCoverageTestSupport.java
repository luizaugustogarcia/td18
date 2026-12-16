package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.base.GpuDeviceLayout;
import br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator;
import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import lombok.val;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BiPredicate;
import java.util.function.Function;
import static br.unb.cic.td18.reconstruction.InverseCoverage.*;

/** Helpers used only by the test suite. */
public final class InverseCoverageTestSupport {
    private InverseCoverageTestSupport() {}

    public static Result resume(final Path source, final Path work, final BiPredicate<CyclicTargetPair, Integer> discharge, final Function<List<DiskStateSet.State>, boolean[]> lookup) {
        return InverseCoverageTestSupport.resume(source, work, discharge, (pair, sortingAllowance) -> false, lookup);
    }

    public static Result resume(final Path source, final Path work, final BiPredicate<CyclicTargetPair, Integer> cpu, final BiPredicate<CyclicTargetPair, Integer> gpu, final Function<List<DiskStateSet.State>, boolean[]> lookup) {
        return InverseCoverage.resume(source, work, cpu, gpu, lookup, gpu);
    }
}
