package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.model.CyclicTargetPairTestSupport;

import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.model.ExtendedToricClassKey;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class InverseCoverageTest {

    @Test
    void everyResumedWaveChecksItsCountDuringProcessing(@TempDir final Path directory) throws Exception {
        for (val stage : InverseCoverageCheckpoint.Stage.values()) {
            final Path source = Files.createDirectory(directory.resolve(stage.name()));
            final String name = switch(stage) {
                case AFTER_TWO ->
                    "after-two";
                case AFTER_ONE ->
                    "after-one";
                case ROOTS ->
                    "roots";
            };
            final int symbols = stage == InverseCoverageCheckpoint.Stage.AFTER_TWO ? ThreeTranspositionReductionRule.ROOT_SYMBOLS - 3 : ThreeTranspositionReductionRule.ROOT_SYMBOLS;
            final int sortingAllowance = switch(stage) {
                case AFTER_TWO ->
                    ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 2;
                case AFTER_ONE ->
                    ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1;
                case ROOTS ->
                    ThreeTranspositionReductionRule.ROOT_ALLOWANCE;
            };

            try (val set = new DiskStateSet(source.resolve(name))) {
                set.add(pair(symbols), sortingAllowance);
                assertEquals(1, set.seal());
            }

            val checkpoint = switch(stage) {
                case AFTER_TWO ->
                    new InverseCoverageCheckpoint(stage, 1, 2, -1, -1);
                case AFTER_ONE ->
                    new InverseCoverageCheckpoint(stage, 1, 1, 2, -1);
                case ROOTS ->
                    new InverseCoverageCheckpoint(stage, 1, 1, 1, 2);
            };
            checkpoint.write(source);

            val processed = new java.util.concurrent.atomic.AtomicInteger();
            final Path work = Files.createDirectory(directory.resolve(stage.name() + "-work"));
            assertThrows(IllegalStateException.class,
                    () -> InverseCoverageTestSupport.resume(source, work, (p, b) -> {
                                assertEquals(sortingAllowance, b);
                                processed.incrementAndGet();

                                return true;
                            }, null));
            assertEquals(1,
                    processed.get(),
                    "The mandatory scan must process records before rejecting the count mismatch: " + stage);
            assertEquals(checkpoint, InverseCoverageCheckpoint.read(source));
            assertThrows(IllegalStateException.class, () -> InverseCoverageCheckpoint.read(work));
        }
    }

    @Test
    void splitStagesPreserveEveryRootInBothInverseBranches(@TempDir final Path directory) throws Exception {
        final Path source = Files.createDirectory(directory.resolve("source"));

        try (val set = new DiskStateSet(source.resolve("after-one"))) {
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1), ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1);
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS), ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1);
            assertEquals(2, set.seal());
        }

        new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.AFTER_ONE, 1, 1, 2, -1).write(source);

        final Set<ExtendedToricClassKey> expected = ConcurrentHashMap.newKeySet(), actual = ConcurrentHashMap.newKeySet();
        val baseline = InverseCoverageTestSupport.resume(source, Files.createDirectory(directory.resolve("baseline")), (p, b) -> {
                    if (b < ThreeTranspositionReductionRule.ROOT_ALLOWANCE) {
                        return false;
                    }

                    assertTrue(expected.add(CyclicTargetPairTestSupport.extendedToricClassKey(p)));

                    return true;
                }, null);
        val split = InverseCoverageTestSupport.resume(source, Files.createDirectory(directory.resolve("split")), (p, b) -> false, (p, b) -> {
                    if (b < ThreeTranspositionReductionRule.ROOT_ALLOWANCE) {
                        return false;
                    }

                    // Advisory prefetch may check a class before the mandatory final scan.
                    actual.add(CyclicTargetPairTestSupport.extendedToricClassKey(p));

                    return true;
                }, null);
        assertFalse(expected.isEmpty());
        assertEquals(expected, actual);
        assertEquals(baseline, split);
    }

    @Test
    void resumedAfterTwoWaveProducesBothAfterOneDomains(@TempDir final Path directory) throws Exception {
        final Path source = Files.createDirectory(directory.resolve("source")), work = Files.createDirectory(directory.resolve("next"));

        try (val set = new DiskStateSet(source.resolve("after-two"))) {
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS - 3), ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 2);
            assertEquals(1, set.seal());
        }

        new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.AFTER_TWO, 1, 1, -1, -1).write(source);

        final Set<Integer> domains = ConcurrentHashMap.newKeySet();
        val result = InverseCoverageTestSupport.resume(source, work, (p, b) -> {
                    if (b == ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 2) {
                        return false;
                    }

                    assertEquals(ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1, b);
                    domains.add(p.getCurrentCycle().size());

                    return true;
                }, null);
        assertEquals(Set.of(ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1, ThreeTranspositionReductionRule.ROOT_SYMBOLS), domains);
        assertTrue(result.afterOne() > 1);
        assertEquals(0, result.roots());
        assertEquals(0, result.unresolved());

        val resumed = InverseCoverageTestSupport.resume(work, Files.createDirectory(directory.resolve("again")), (p, b) -> {
                    fail("Empty sealed root wave must not generate work");
                    return false;
                }, null);
        assertEquals(result, resumed);
    }

    @Test
    void resumedMixedAfterOneWaveReversesGainOneAndGainZero(@TempDir final Path directory) throws Exception {
        final Path source = Files.createDirectory(directory.resolve("source")), work = Files.createDirectory(directory.resolve("next"));

        try (val set = new DiskStateSet(source.resolve("after-one"))) {
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1), ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1);
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS), ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1);
            assertEquals(2, set.seal());
        }

        new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.AFTER_ONE, 1, 1, 2, -1).write(source);

        final Set<Integer> domains = ConcurrentHashMap.newKeySet();
        val result = InverseCoverageTestSupport.resume(source, work, (p, b) -> {
                    if (b == ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1) {
                        domains.add(p.getCurrentCycle().size());
                        return false;
                    }

                    assertEquals(ThreeTranspositionReductionRule.ROOT_ALLOWANCE, b);
                    assertEquals(ThreeTranspositionReductionRule.ROOT_SYMBOLS, p.getCurrentCycle().size());

                    return true;
                }, null);
        assertEquals(Set.of(ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1, ThreeTranspositionReductionRule.ROOT_SYMBOLS), domains);
        assertTrue(result.roots() > 0);
        assertEquals(0, result.unresolved());
    }

    @Test
    void oldCheckpointsMissingSetsAndWrongBudgetsCannotResume(@TempDir final Path directory) throws Exception {
        Files.writeString(directory.resolve("reconstruction-checkpoint.txt"), "incompatible checkpoint");
        assertThrows(IllegalStateException.class, () -> InverseCoverageCheckpoint.read(directory));

        val checkpoint = new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.ROOTS, 1, 1, 1, 1);
        checkpoint.write(directory);
        assertEquals(checkpoint, InverseCoverageCheckpoint.read(directory));
        assertThrows(IllegalStateException.class,
                () -> InverseCoverageTestSupport.resume(directory, directory.resolve("work"), (p, b) -> true, null));
        assertThrows(IllegalArgumentException.class,
                () -> new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.AFTER_TWO, 1, 1, 0, -1));

        final Path source = Files.createDirectory(directory.resolve("wrong")), work = Files.createDirectory(directory.resolve("wrong-next"));

        try (val set = new DiskStateSet(source.resolve("after-one"))) {
            set.add(pair(ThreeTranspositionReductionRule.ROOT_SYMBOLS), ThreeTranspositionReductionRule.ROOT_ALLOWANCE);
            set.seal();
        }

        new InverseCoverageCheckpoint(InverseCoverageCheckpoint.Stage.AFTER_ONE, 1, 1, 1, -1).write(source);
        assertThrows(IllegalStateException.class, () -> InverseCoverageTestSupport.resume(source, work, (p, b) -> true, null));
    }

    static CyclicTargetPair pair(final int n) {
        int shift = 1;
        while (gcd(shift + 1, n) != 1) {
            shift++;
        }

        final int[] image = new int[n], beta = new int[n];
        for (int i = 0; i < n; i++) {
            image[i] = (i + shift) % n;
            beta[i] = i;
        }

        val omega = new MulticyclePermutation();
        val seen = new boolean[n];
        for (int x = 0; x < n; x++) {
            if (!seen[x]) {
                final List<Integer> symbols = new ArrayList<>();
                int y = x;
                do {
                    symbols.add(y);
                    seen[y] = true;
                    y = image[y];
                } while (y != x);

                omega.add(Cycle.of(symbols.stream().mapToInt(Integer::intValue).toArray()));
            }
        }

        return CyclicTargetPair.ofOwned(omega, Cycle.of(beta)).canonicalRepresentative();
    }

    static int gcd(int a, int b) {
        while (b != 0) {
            final int t = a % b;
            a = b;
            b = t;
        }

        return a;
    }
}
