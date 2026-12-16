package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.model.CyclicTargetPairTestSupport;

import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataInputStream;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class DiskStateQueueTest {

    @Test
    void preservesDomainBudgetAndClassAndRecordsFinalCount(@TempDir final Path directory) throws Exception {
        final Path path = directory.resolve("pending.queue");
        val expected = new ArrayList<DiskStateSet.State>();

        try (val queue = new DiskStateQueue(path)) {
            for (final int n : new int[] { 7, ThreeTranspositionReductionRule.ROOT_SYMBOLS - 3, ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1, ThreeTranspositionReductionRule.ROOT_SYMBOLS }) {
                val state = new DiskStateSet.State(InverseCoverageTest.pair(n),
                        n == ThreeTranspositionReductionRule.ROOT_SYMBOLS ? ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 1 : ThreeTranspositionReductionRule.ROOT_ALLOWANCE - 2);
                expected.add(state);
                queue.add(state);
            }

            queue.finish();
            for (val state : expected) {
                val found = queue.take();
                assertEquals(state.allowance(), found.allowance());
                assertEquals(state.pair().getCurrentCycle().size(), found.pair().getCurrentCycle().size());
                assertEquals(CyclicTargetPairTestSupport.extendedToricClassKey(state.pair()), CyclicTargetPairTestSupport.extendedToricClassKey(found.pair()));
            }

            assertNull(queue.take());
            assertEquals(4, queue.appended());
            assertThrows(IllegalStateException.class, () -> queue.add(expected.getFirst()));
        }

        try (val input = new DataInputStream(Files.newInputStream(path))) {
            assertEquals("td-reconstruction-queue-v1", input.readUTF());
            assertEquals(ThreeTranspositionReductionRule.ID, input.readUTF());
            assertEquals(ThreeTranspositionReductionRule.ROOT_SYMBOLS, input.readInt());
            assertEquals(ThreeTranspositionReductionRule.ROOT_ALLOWANCE, input.readInt());

            final int recordBytes = input.readInt();
            assertEquals(4, input.readLong());
            assertEquals(recordBytes * 4, input.readAllBytes().length);
        }

        assertThrows(IllegalStateException.class, () -> new DiskStateQueue(path));
    }

    @Test
    void missingQueueRecordsAreErrors(@TempDir final Path directory) throws Exception {
        final Path path = directory.resolve("truncated.queue");

        try (val queue = new DiskStateQueue(path)) {
            queue.add(new DiskStateSet.State(InverseCoverageTest.pair(7), 8));
            queue.finish();

            try (val file = FileChannel.open(path, StandardOpenOption.WRITE)) {
                file.truncate(Files.size(path) - 1);
            }

            assertThrows(IllegalStateException.class, queue::take);
        }
    }
}
