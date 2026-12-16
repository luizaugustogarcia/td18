package br.unb.cic.td18.emission;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.bracelet.DirectTwistedBraceletGeneratorTestSupport;

import br.unb.cic.td18.reconstruction.DiskStateSet;
import br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator;
import br.unb.cic.td18.certificate.AsyncCertificateWriter;
import br.unb.cic.td18.reduction.ReductionInventory;
import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import br.unb.cic.td18.search.TranspositionSequenceSearch;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.*;

class SortingCertificateEmitterTest {

    @Test
    void missingReducedPairCertificatesPopulateFinalWorkWithoutMarkers(@TempDir final Path directory) {
        final int[] partition = { 3, 2, 2 };
        final long expected = DirectTwistedBraceletGeneratorTestSupport.countRepresentatives(partition, new boolean[3]);
        val reducedPair = new ReductionInventory.ReducedPairType(1, partition, new boolean[3]);

        try (val states = new DiskStateSet(directory.resolve("states"));
            val progress = new SortingCertificateEmitter.Progress()) {
            SortingCertificateEmitter.emitReducedPairObligations(reducedPair,
                    (pair, sortingAllowance) -> {
                        assertEquals(ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE, sortingAllowance);
                        return false;
                    },
                    states,
                    progress);
            assertTrue(expected > 0);
            assertEquals(reducedPair.isSettledByElementaryBound() ? 0 : expected, states.seal());
        }
    }

    @Test
    void malformedScopeIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> SortingCertificateEmitter.Options.parse(new String[] { "--partitions=0-1" }, Path.of(".")));
        assertThrows(IllegalArgumentException.class,
                () -> SortingCertificateEmitter.Options.parse(new String[] { "--phase=unknown" }, Path.of(".")));
        assertThrows(IllegalArgumentException.class,
                () -> SortingCertificateEmitter.Options.parse(new String[] { "--resume-work=old" }, Path.of(".")));
        assertThrows(IllegalArgumentException.class,
                () -> SortingCertificateEmitter.Options.parse(new String[] { "--phase=inverse-reconstruction", "--resume-work=old", "--reduced-pairs=8-12" }, Path.of(".")));
        assertEquals(Path.of("old").toAbsolutePath().normalize(),
                SortingCertificateEmitter.Options.parse(new String[] { "--phase=inverse-reconstruction", "--resume-work=old" }, Path.of(".")).resumeWork());
    }

    @Test
    void reconstructedRootUsesCpuPrefixAndPersistsItsClosure(@TempDir final Path directory) {
        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 1 2)(3 4 5)"),
                Cycle.of(0, 1, 2, 3, 4, 5)).canonicalRepresentative();

        try (val writer = new AsyncCertificateWriter(directory.resolve("certificates"), 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                assertTrue(SortingCertificateEmitter.settleReconstructedCpu(pair, 2));
                writer.flush();
                assertEquals(1, writer.findResult(pair, 2).orElseThrow().transpositions().size());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
            }
        }
    }
}
