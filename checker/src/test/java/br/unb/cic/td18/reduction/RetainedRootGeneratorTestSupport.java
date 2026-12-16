package br.unb.cic.td18.reduction;

import br.unb.cic.td18.certificate.CertificateCodec;
import br.unb.cic.td18.model.CyclicTargetPair;
import lombok.val;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Consumer;
import static br.unb.cic.td18.reduction.RetainedRootGenerator.*;

/** Helpers used only by the test suite. */
public final class RetainedRootGeneratorTestSupport {
    private RetainedRootGeneratorTestSupport() {}

    public static long direct(RetainedRootGenerator.Counts self) {
            return Math.subtractExact(Math.addExact(self.unoriented(), self.oriented()), self.supportCleared());
        }

    public static Counts count(final int[] partition, final int workers, final LongAdder progress) throws Exception {
        return execute(partition, workers, () -> {
        }, null, progress);
    }
}
