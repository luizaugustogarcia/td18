package br.unb.cic.td18.reconstruction;

import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;

import java.nio.file.*;
import java.util.*;

/**
 * Optional emitter state, never a proof input. Only the latest sealed wave is resumed.
 */
public record InverseCoverageCheckpoint(Stage stage, long reducedPairs, long afterTwo, long afterOne, long roots) {

    public enum Stage {

        AFTER_TWO, AFTER_ONE, ROOTS
    }

    private static final String FILE = "eriksson-reconstruction-v1.txt";

    public InverseCoverageCheckpoint {
        Objects.requireNonNull(stage);
        if (reducedPairs < 0
                || afterTwo < 0
                || stage != Stage.AFTER_TWO
                && afterOne < 0
                || stage == Stage.ROOTS
                && roots < 0
                || stage == Stage.AFTER_TWO
                && (afterOne != -1
                || roots != -1)
                || stage == Stage.AFTER_ONE
                && roots != -1) {
            throw new IllegalArgumentException("Incomplete or inconsistent sealed-wave inventory");
        }
    }

    public void write(final Path directory) {
        Path temporary = null;

        try {
            temporary = Files.createTempFile(directory, ".eriksson-checkpoint-", ".tmp");
            Files.write(temporary,
                    List.of("td-eriksson-reconstruction-v1",
                            "route=" + ThreeTranspositionReductionRule.ID,
                            "rootSymbols=" + ThreeTranspositionReductionRule.ROOT_SYMBOLS,
                            "rootBudget=" + ThreeTranspositionReductionRule.ROOT_ALLOWANCE,
                            "stage=" + stage,
                            "endpoints=" + reducedPairs,
                            "afterTwo=" + afterTwo,
                            "afterOne=" + afterOne,
                            "roots=" + roots));
            Files.move(temporary, directory.resolve(FILE), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (final Exception error) {
            throw new IllegalStateException("Cannot persist sealed three-transposition reduction wave", error);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (final Exception ignored) {
                }
            }
        }
    }

    public static InverseCoverageCheckpoint read(final Path directory) {
        try {
            final List<String> values = Files.readAllLines(directory.resolve(FILE));
            if (values.size() != 9
                    || !values.get(0).equals("td-eriksson-reconstruction-v1")
                    || !values.get(1).equals("route=" + ThreeTranspositionReductionRule.ID)
                    || !values.get(2).equals("rootSymbols=" + ThreeTranspositionReductionRule.ROOT_SYMBOLS)
                    || !values.get(3).equals("rootBudget=" + ThreeTranspositionReductionRule.ROOT_ALLOWANCE)) {
                throw new IllegalArgumentException("Checkpoint belongs to a different route or budget");
            }

            final String[] keys = { "stage", "endpoints", "afterTwo", "afterOne", "roots" };
            for (int i = 0; i < keys.length; i++) {
                if (!values.get(i + 4).startsWith(keys[i] + "=")) {
                    throw new IllegalArgumentException("Missing checkpoint field: " + keys[i]);
                }
            }

            return new InverseCoverageCheckpoint(Stage.valueOf(values.get(4).substring(6)),
                    Long.parseLong(values.get(5).substring(10)),
                    Long.parseLong(values.get(6).substring(9)),
                    Long.parseLong(values.get(7).substring(9)),
                    Long.parseLong(values.get(8).substring(6)));
        } catch (final Exception error) {
            throw new IllegalStateException("Missing or incompatible three-transposition reduction checkpoint", error);
        }
    }
}
