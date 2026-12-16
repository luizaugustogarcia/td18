package br.unb.cic.td18.search;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.base.GPUSortingSearch;
import br.unb.cic.td18.certificate.AsyncCertificateWriter;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "td18.gpuSmoke", matches = "true")
class GpuReconstructionSearchTest {

    @Test
    void realCudaSearchPersistsAReplayedClosureWithoutCpuSorting(@TempDir final Path directory) {
        GPUSortingSearch.init(new int[] { 0 }, 2, 32L * 1024 * 1024);

        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation("(0 1 2)(3 4 5)"), Cycle.of(0, 1, 2, 3, 4, 5)).canonicalRepresentative();
        final String previous = System.getProperty("td18.cpuPrefixDepth");
        System.setProperty("td18.cpuPrefixDepth", "-1");

        try (val writer = new AsyncCertificateWriter(directory, 60)) {
            TranspositionSequenceSearch.installWriter(writer);

            try {
                val result = TranspositionSequenceSearchTestSupport.searchGpu(pair, 2);
                assertEquals(TranspositionSequenceSearch.Disposition.DIAMETER_CLOSURE, result.disposition());
                writer.flush();
                assertEquals(result.transpositions(), writer.find(pair, 2).orElseThrow());
            } finally {
                TranspositionSequenceSearch.uninstallWriter(writer);
                TranspositionSequenceSearch.shutdownGpuStats();
            }
        } finally {
            if (previous == null) {
                System.clearProperty("td18.cpuPrefixDepth");
            } else {
                System.setProperty("td18.cpuPrefixDepth", previous);
            }
        }
    }
}
