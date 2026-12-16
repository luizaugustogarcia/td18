package br.unb.cic.td18.verification;

import br.unb.cic.td18.bracelet.DirectTwistedBraceletGenerator;
import br.unb.cic.td18.certificate.CertificateStore;
import br.unb.cic.td18.reduction.ReductionInventory;
import br.unb.cic.td18.reduction.InverseReconstruction;
import br.unb.cic.td18.reduction.RetainedRootGenerator;
import br.unb.cic.td18.reduction.ThreeTranspositionReductionRule;
import br.unb.cic.td18.reduction.SupportClearing;
import br.unb.cic.td18.model.CyclicTargetPair;
import br.unb.cic.td18.runtime.CheckerParallelism;
import br.unb.cic.td18.runtime.ProjectPaths;
import lombok.val;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * CPU-only regeneration of all requested obligations, followed by witness replay.
 */
public final class FiniteVerification {

    private FiniteVerification() {
    }

    public static void main(final String[] arguments) throws IOException {
        val options = Options.parse(arguments, ProjectPaths.root(Path.of("")));
        if (options.help) {
            usage();
            return;
        }

        val inventory = ReductionInventory.roots();
        val reducedPairs = ReductionInventory.reducedPairTypes();
        System.out.printf("reduction inventory checked: rootPartitions=%d reducedPairTypes=%d elementaryReducedPairs=%d%n",
                inventory.size(),
                reducedPairs.size(),
                reducedPairs.stream().filter(ReductionInventory.ReducedPairType::isSettledByElementaryBound).count());
        System.out.printf("checker parallelism: workers=%d braceletWorkers=%d lookupBatch=%d lookupPipelines=%d reconstructionBufferKeys=%d%n",
                CheckerParallelism.workers(),
                DirectTwistedBraceletGenerator.configuredWorkerCount(),
                CheckerParallelism.lookupBatchSize(),
                CheckerParallelism.lookupPipelines(),
                CheckerParallelism.reconstructionBufferKeys());
        if (options.structuralOnly) {
            System.out.println("Structural inventory checks only; sorting certificates and final inverse reconstruction remain unchecked.");
            return;
        }

        try (val progress = new VerificationProgress();
            val certificates = new CertificateStore(options.database);
            val residuals = new CheckerStateSet(options.work.resolve("endpoint-residuals"))) {
            if (options.roots()) {
                for (val row : inventory) if (options.includesPartition(row.number())) {
                    verifyRetainedRootObligations(row, certificates, progress);
                }
            }
            if (options.reducedPairs() || options.inverseCoverage()) {
                for (val reducedPair : reducedPairs) if (options.includesReducedPairType(reducedPair.number())) {
                    verifyReducedPairObligations(reducedPair, certificates, residuals, progress);
                }
            }

            final long residualCount = residuals.seal().count();
            if (options.inverseCoverage()) {
                verifyInverseCoverage(certificates, residuals, options.work, progress);
            } else if (residualCount > 0) {
                System.out.printf("Reduced pair failures requiring final inverse reconstruction: %d%n", residualCount);
            }
            if (options.completeScope()) {
                System.out.println("All regenerated obligations in the complete reduction scope are verified.");
            } else {
                System.out.println("Requested partial verification scope completed; this is not a complete TD(18) certificate check.");
            }
        } finally {
            DirectTwistedBraceletGenerator.shutdownExecutor();
        }
    }

    static void verifyRetainedRootObligations(final ReductionInventory.Root row, final CertificateStore certificates, final VerificationProgress progress) {
        row.requireCompleteCounts();
        progress.phase("independent three-transposition reduction root partition " + row.number());

        try (val verifier = required(certificates, ThreeTranspositionReductionRule.ROOT_ALLOWANCE)) {
            val counts = RetainedRootGenerator.generate(row.partition(),
                    CheckerParallelism.workers(),
                    verifier::check,
                    pair -> {
                        if (!SupportClearing.isSettledBySupportClearing(pair)) {
                            verifier.accept(pair);
                        }
                    });
            if (counts.unoriented() != row.unoriented()
                    || counts.oriented() != row.oriented()
                    || counts.supportCleared() != row.supportCleared()) {
                throw new IllegalStateException("Independent active root counts disagree at partition " + row.number());
            }
        } catch (final RuntimeException | Error error) {
            throw error;
        } catch (final Exception error) {
            throw new IllegalStateException("Independent root regeneration failed", error);
        }
    }

    static void verifyReducedPairObligations(final ReductionInventory.ReducedPairType reducedPair,
            final CertificateStore certificates,
            final CheckerStateSet residuals,
            final VerificationProgress progress) {
        if (reducedPair.isSettledByElementaryBound()) {
            return;
        }

        progress.phase("independent Burnside count for reduced pair " + reducedPair.number());

        final long expected = DirectTwistedBraceletGenerator.countRepresentativesByBurnside(reducedPair.partition(), reducedPair.orientedByPart());
        val generated = new LongAdder();
        val residual = new LongAdder();
        progress.phase(() -> "reduced pair " + reducedPair.number() + ": regenerated=" + generated.sum() + " residual=" + residual.sum());

        try (val verifier = new CertificateBatchVerifier(certificates,
                ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE,
                pair -> {
                    residuals.add(new SortingObligation(ThreeTranspositionReductionRule.REDUCED_PAIR_ALLOWANCE, pair));
                    residual.increment();
                })) {
            DirectTwistedBraceletGenerator.generateRepresentativesConcurrently(reducedPair.partition(),
                    reducedPair.orientedByPart(),
                    verifier::check,
                    pair -> {
                        generated.increment();
                        verifier.accept(pair);
                    });
        }
        if (generated.sum() != expected) {
            throw new IllegalStateException("Reduced pair generation count disagrees with Burnside: reducedPair=" + reducedPair.number() + " generated=" + generated.sum() + " expected=" + expected);
        }

        System.out.printf("reduced pair %d checked: generated=%d residuals=%d%n", reducedPair.number(), generated.sum(), residual.sum());
    }

    static void verifyInverseCoverage(final CertificateStore certificates,
            final CheckerStateSet reducedPairs,
            final Path work,
            final VerificationProgress progress) {
        final int workers = CheckerParallelism.workers(), sortingAllowance = ThreeTranspositionReductionRule.ROOT_ALLOWANCE;

        try (val afterTwo = new CheckerStateSet(work.resolve("after-two"));
            val afterOne = new CheckerStateSet(work.resolve("after-one"));
            val roots = new CheckerStateSet(work.resolve("roots"))) {
            final long reducedPairCount = reducedPairs.seal().count();
            progress.phase("regenerating third-transposition inverse supports");
            reducedPairs.forEachConcurrently(workers,
                    state -> {
                        requireStage(state, 0);
                        InverseReconstruction.generatePredecessors(state.pair(), 2, parent -> afterTwo.add(new SortingObligation(sortingAllowance - 2, parent)));
                    });

            final long twoCount = afterTwo.seal().count();
            progress.phase("checking after-two states and both second-transposition inverse branches");
            afterTwo.forEachConcurrently(workers,
                    batch -> {
                        batch.forEach(state -> requireStage(state, 1));
                        return certificates.findAll(batch.stream().map(SortingObligation::pair).toList(), sortingAllowance - 2);
                    },
                    state -> {
                    },
                    state -> {
                        for (final int gain : new int[] { 2, 3 }) {
                            InverseReconstruction.generatePredecessors(state.pair(),
                                    gain,
                                    parent -> afterOne.add(new SortingObligation(sortingAllowance - 1, parent)));
                        }
                    });

            final long oneCount = afterOne.seal().count();
            progress.phase("checking after-one states and reversing gains zero and one");
            afterOne.forEachConcurrently(workers,
                    batch -> {
                        batch.forEach(state -> requireStage(state, 2));
                        return certificates.findAll(batch.stream().map(SortingObligation::pair).toList(), sortingAllowance - 1);
                    },
                    state -> {
                    },
                    state -> {
                        final int gain = state.pair().getCurrentCycle().size() == ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1 ? 1 : 0;
                        InverseReconstruction.generatePredecessors(state.pair(), gain, parent -> roots.add(new SortingObligation(sortingAllowance, parent)));
                    });

            final long rootCount = roots.seal().count();
            progress.phase("verifying reconstructed roots");
            roots.forEachConcurrently(workers,
                    batch -> {
                        batch.forEach(state -> requireStage(state, 3));
                        return certificates.findAll(batch.stream().map(SortingObligation::pair).toList(), sortingAllowance);
                    },
                    state -> {
                    },
                    state -> {
                        throw missing(state.pair(), sortingAllowance);
                    });
            System.out.printf("three-transposition reduction inverse reconstruction verified: reducedPairs=%d afterTwo=%d afterOne=%d roots=%d%n",
                    reducedPairCount,
                    twoCount,
                    oneCount,
                    rootCount);
        }
    }

    private static void requireStage(final SortingObligation state, final int stage) {
        final int n = state.pair().getCurrentCycle().size(), sortingAllowance = ThreeTranspositionReductionRule.ROOT_ALLOWANCE;
        final boolean valid = switch(stage) {
            case 0 ->
                n == ThreeTranspositionReductionRule.REDUCED_PAIR_SYMBOLS && state.allowance() == sortingAllowance - 3;
            case 1 ->
                n == ThreeTranspositionReductionRule.ROOT_SYMBOLS - 3 && state.allowance() == sortingAllowance - 2;
            case 2 ->
                (n == ThreeTranspositionReductionRule.ROOT_SYMBOLS - 1 || n == ThreeTranspositionReductionRule.ROOT_SYMBOLS) && state.allowance() == sortingAllowance - 1;
            case 3 ->
                n == ThreeTranspositionReductionRule.ROOT_SYMBOLS && state.allowance() == sortingAllowance;
            default ->
                false;
        };
        if (!valid) {
            throw new IllegalStateException("Wrong independent inverse domain or budget at stage " + stage);
        }
    }

    private static CertificateBatchVerifier required(final CertificateStore certificates, final int allowance) {
        return new CertificateBatchVerifier(certificates, allowance, pair -> {
            throw missing(pair, allowance);
        });
    }

    private static IllegalStateException missing(final CyclicTargetPair pair, final int allowance) {
        return new IllegalStateException("Missing sorting certificate: classKey=" + pair.extendedToricClassKey() + ", maximumMoves=" + allowance);
    }

    private static void usage() {
        System.out.println("CertificateChecker [--phase=roots|reduced-pairs|inverse-reconstruction|all] [--partitions=FIRST-LAST]" + " [--reduced-pairs=FIRST-LAST] [--database=PATH] [--work=PATH] [--structural-only]");
    }

    record Options(Path database, Path work, String phase, int firstPartition, int lastPartition, int firstReducedPairType, int lastReducedPairType, boolean structuralOnly, boolean help) {

        static Options parse(final String[] args, final Path root) throws IOException {
            Path database = Path.of(System.getProperty("td18.certificateDb", root.resolve("certificates").toString()));
            Path work = root.resolve("checker/target/finite-verification-" + ProcessHandle.current().pid() + "-" + System.nanoTime());
            String phase = "all";
            int firstPartition = 1, lastPartition = ThreeTranspositionReductionRule.ROOT_PARTITIONS, firstReducedPairType = 1, lastReducedPairType = ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES;
            boolean structural = false, help = false;
            for (val arg : args) {
                if (arg.equals("--help")) {
                    help = true;
                } else if (arg.equals("--structural-only")) {
                    structural = true;
                } else if (arg.startsWith("--phase=")) {
                    phase = arg.substring(8);

                } else if (arg.startsWith("--database=")) {
                    database = Path.of(arg.substring(11));
                } else if (arg.startsWith("--work=")) {
                    work = Path.of(arg.substring(7));
                } else if (arg.startsWith("--partitions=")) {
                    final int[] r = range(arg.substring(13), ThreeTranspositionReductionRule.ROOT_PARTITIONS);
                    firstPartition = r[0];
                    lastPartition = r[1];
                } else if (arg.startsWith("--reduced-pairs=")) {
                    final int[] r = range(arg.substring(16), ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES);
                    firstReducedPairType = r[0];
                    lastReducedPairType = r[1];
                } else {
                    throw new IllegalArgumentException("Unknown argument: " + arg);
                }
            }
            if (!List.of("roots", "reduced-pairs", "inverse-reconstruction", "all").contains(phase)) {
                throw new IllegalArgumentException("Invalid checker phase");
            }

            database = database.toAbsolutePath().normalize();
            work = work.toAbsolutePath().normalize();
            if (!help && !structural) {
                val db = database.toRealPath();
                Files.createDirectories(work.getParent());

                val actualWork = work.getParent().toRealPath().resolve(work.getFileName());
                if (actualWork.startsWith(db) || db.startsWith(actualWork) || Files.exists(work)) {
                    throw new IllegalArgumentException("Checker work must be fresh and outside the certificate database");
                }

                Files.createDirectory(work);
            }

            return new Options(database, work, phase, firstPartition, lastPartition, firstReducedPairType, lastReducedPairType, structural, help);
        }

        private static int[] range(final String value, final int maximum) {
            val parts = value.split("-", -1);
            if (parts.length != 2) {
                throw new IllegalArgumentException("Expected FIRST-LAST range");
            }

            final int first = Integer.parseInt(parts[0]), last = Integer.parseInt(parts[1]);
            if (first < 1 || last < first || last > maximum) {
                throw new IllegalArgumentException("Invalid range");
            }

            return new int[] { first, last };
        }

        boolean roots() {
            return phase.equals("all") || phase.equals("roots");
        }

        boolean reducedPairs() {
            return phase.equals("all") || phase.equals("reduced-pairs");
        }

        boolean inverseCoverage() {
            return phase.equals("all") || phase.equals("inverse-reconstruction");
        }

        boolean includesPartition(final int n) {
            return firstPartition <= n && n <= lastPartition;
        }

        boolean includesReducedPairType(final int n) {
            return firstReducedPairType <= n && n <= lastReducedPairType;
        }

        boolean completeScope() {
            return phase.equals("all")
                    && firstPartition == 1
                    && lastPartition == ThreeTranspositionReductionRule.ROOT_PARTITIONS
                    && firstReducedPairType == 1
                    && lastReducedPairType == ThreeTranspositionReductionRule.REDUCED_PAIR_TYPES;
        }
    }
}
