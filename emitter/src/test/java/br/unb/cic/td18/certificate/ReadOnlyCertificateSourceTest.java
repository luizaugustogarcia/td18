package br.unb.cic.td18.certificate;

import br.unb.cic.td18.permutation.MulticyclePermutationTestSupport;

import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.permutation.Cycle;
import br.unb.cic.td18.permutation.MulticyclePermutation;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.rocksdb.FlushOptions;
import org.rocksdb.Options;
import org.rocksdb.RocksDB;
import org.rocksdb.WriteOptions;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReadOnlyCertificateSourceTest {

    @Test
    void replaysBeforeBudgetFiltering(@TempDir final Path directory) throws Exception {
        RocksDB.loadLibrary();

        val pair = CyclicTargetPair.of(MulticyclePermutationTestSupport.newMulticyclePermutation(Cycle.of(0, 1, 2)), Cycle.of(0, 1, 2));
        val transpositions = new java.util.ArrayList<Cycle>();
        for (int i = 0; i < 11; i++) {
            transpositions.add(i % 2 == 0 ? Cycle.of(0, 1, 2) : Cycle.of(1, 0, 2));
        }

        try (val options = new Options().setCreateIfMissing(true);
            val database = RocksDB.open(options, directory.toString());
            val writes = new WriteOptions().setDisableWAL(true);
            val flush = new FlushOptions().setWaitForFlush(true)) {
            database.put(writes, CertificateCodec.keyFor(pair), CertificateCodec.valueFor(transpositions));
            database.flush(flush);
        }

        try (val source = new ReadOnlyCertificateSource(directory)) {
            assertTrue(source.find(pair, 10).isEmpty());
        }

        try (val options = new Options();
            val database = RocksDB.open(options, directory.toString());
            val writes = new WriteOptions().setDisableWAL(true);
            val flush = new FlushOptions().setWaitForFlush(true)) {
            database.put(writes,
                    CertificateCodec.keyFor(pair),
                    CertificateCodec.valueFor(List.of(Cycle.of(0, 1, 2), Cycle.of(0, 1, 2), Cycle.of(0, 1, 2))));
            database.flush(flush);
        }

        try (val source = new ReadOnlyCertificateSource(directory)) {
            assertThrows(IllegalArgumentException.class, () -> source.find(pair, 1));
        }
    }
}
