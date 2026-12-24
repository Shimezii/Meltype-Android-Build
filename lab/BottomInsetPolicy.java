// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Computes safe bottom gesture padding and reclaimed key-row height without increasing total IME height. */
public final class BottomInsetPolicy {
    public static final int DEFAULT_GAP_DP = 8;
    public static final int MIN_GAP_DP = 0;
    public static final int MAX_GAP_DP = 24;

    private BottomInsetPolicy() {}

    public static int clampGapDp(int gapDp) {
        return Math.max(MIN_GAP_DP, Math.min(MAX_GAP_DP, gapDp));
    }

    public static int effectivePaddingPx(int systemBottomInsetPx, int gapDp, float density, boolean enabled) {
        if (systemBottomInsetPx <= 0) return 0;
        if (!enabled) return systemBottomInsetPx;
        int desired = Math.round(clampGapDp(gapDp) * Math.max(0.5f, density));
        return Math.min(systemBottomInsetPx, desired);
    }

    public static int reclaimedHeightPx(int systemBottomInsetPx, int gapDp, float density, boolean enabled) {
        if (systemBottomInsetPx <= 0 || !enabled) return 0;
        int pad = effectivePaddingPx(systemBottomInsetPx, gapDp, density, true);
        return Math.max(0, systemBottomInsetPx - pad);
    }
}
