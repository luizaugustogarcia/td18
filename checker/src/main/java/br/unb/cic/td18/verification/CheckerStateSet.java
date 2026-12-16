package br.unb.cic.td18.verification;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Independent checker-owned scratch storage; certificate databases remain read-only.
 */
final class CheckerStateSet implements AutoCloseable {

    final CheckerStateStorage storage;

    record Inventory(long count) {
    }

    CheckerStateSet(final Path directory) {
        storage = new CheckerStateStorage(directory);
    }

    void add(final SortingObligation state) {
        storage.addGenerated(state.allowance(), output -> output.accept(state.pair()));
    }

    Inventory seal() {
        return new Inventory(storage.seal());
    }

    static SortingObligation convert(final CheckerStateStorage.State state) {
        return new SortingObligation(state.allowance(), state.pair());
    }

    void forEachConcurrently(final int workers, final Consumer<SortingObligation> consumer) {
        storage.forEachConcurrently(workers, state -> consumer.accept(convert(state)));
    }

    void forEachConcurrently(final int workers,
            final Function<List<SortingObligation>, boolean[]> lookup,
            final Consumer<SortingObligation> present,
            final Consumer<SortingObligation> missing) {
        storage.forEachConcurrently(workers,
                batch -> lookup.apply(batch.stream().map(CheckerStateSet::convert).toList()),
                state -> present.accept(convert(state)),
                state -> missing.accept(convert(state)));
    }

    @Override
    public void close() {
        storage.close();
    }
}
