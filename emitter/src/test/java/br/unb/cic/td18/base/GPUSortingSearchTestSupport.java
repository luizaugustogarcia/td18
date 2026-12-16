package br.unb.cic.td18.base;

import br.unb.cic.td18.reduction.KnownDiameters;
import br.unb.cic.td18.permutation.OneLinePermutation;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import static br.unb.cic.td18.base.GPUSortingSearch.*;

/** Helpers used only by the test suite. */
public final class GPUSortingSearchTestSupport {
    private GPUSortingSearchTestSupport() {}

    public static SearchOutcome search(GPUSortingSearch self, final byte[] beta, final OneLinePermutation omega, final int allowance, final boolean allowDiameterClosure) {
        return GPUSortingSearchTestSupport.search(self, beta, omega, allowance, allowDiameterClosure, 0);
    }

    public static SearchOutcome search(GPUSortingSearch self, final byte[] beta, final OneLinePermutation omega, final int allowance, final boolean allowDiameterClosure, final long maximumMillis) {
        return self.search(beta, omega, allowance, allowDiameterClosure, maximumMillis, allowance);
    }
}
