package br.unb.cic.td18.base;

import lombok.val;
import java.util.Arrays;
import static br.unb.cic.td18.base.GpuSearchStats.*;

/** Helpers used only by the test suite. */
public final class GpuSearchStatsTestSupport {
    private GpuSearchStatsTestSupport() {}

    public static void released(GpuSearchStats self, final int slot, final long releasedAtNanos, final boolean failed) {
        self.released(slot, releasedAtNanos, failed, 0);
    }
}
