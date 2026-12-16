package br.unb.cic.td18.verification;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import static br.unb.cic.td18.verification.CheckerStateSet.*;

/** Helpers used only by the test suite. */
public final class CheckerStateSetTestSupport {
    private CheckerStateSetTestSupport() {}

    public static boolean contains(CheckerStateSet self, final SortingObligation state) {
        return CheckerStateStorageTestSupport.contains(self.storage, new CheckerStateStorage.State(state.pair(), state.allowance()));
    }

    public static void forEachBatch(CheckerStateSet self, final Consumer<List<SortingObligation>> consumer) {
        CheckerStateStorageTestSupport.forEachBatch(self.storage, batch -> consumer.accept(batch.stream().map(CheckerStateSet::convert).toList()));
    }
}
