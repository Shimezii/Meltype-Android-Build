// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Computes safe bottom gesture padding and reclaimed key-row height without increasing total IME height.
 * Always respects tappableElement().bottom (e.g. 3-button navigation bar) so keys never sit behind
 * clickable system buttons, while reclaiming excess gesture-nav inset into key-row height. */
public final class BottomInsetPolicy {
    public static final int DEFAULT_GAP_DP = 8;
    public static final int MIN_GAP_DP = 0;
    public static final int MAX_GAP_DP = 24;
    public static final int MIN_ROW_HEIGHT_DP = 44;

    private BottomInsetPolicy() {}

    public static int clampGapDp(int gapDp) {
        return Math.max(MIN_GAP_DP, Math.min(MAX_GAP_DP, gapDp));
    }

    public static int effectivePaddingPx(
        int systemBottomInsetPx,
        int tappableBottomInsetPx,
        int gapDp,
        float density,
        boolean enabled
    ) {
        if (systemBottomInsetPx <= 0) return 0;
        if (!enabled) return systemBottomInsetPx;
        int desired = Math.round(clampGapDp(gapDp) * Math.max(0.5f, density));
        int safeFloor = Math.max(Math.max(0, tappableBottomInsetPx), desired);
        return Math.min(systemBottomInsetPx, safeFloor);
    }

    public static int reclaimedHeightPx(
        int systemBottomInsetPx,
        int tappableBottomInsetPx,
        int gapDp,
        float density,
        boolean enabled
    ) {
        if (systemBottomInsetPx <= 0 || !enabled) return 0;
        int pad = effectivePaddingPx(systemBottomInsetPx, tappableBottomInsetPx, gapDp, density, true);
        return Math.max(0, systemBottomInsetPx - pad);
    }

    /** Ensures 5-row QWERTY (with always-on number row) never crushes individual key rows below MIN_ROW_HEIGHT_DP. */
    public static int minKeyboardHeightPx(boolean numberRowVisible, float density) {
        int rows = numberRowVisible ? 5 : 4;
        return Math.round(rows * MIN_ROW_HEIGHT_DP * Math.max(0.5f, density));
    }

    public static int effectiveKeyboardHeightPx(
        int baseHeightPx,
        int reclaimedPx,
        boolean numberRowVisible,
        float density
    ) {
        int combined = Math.max(0, baseHeightPx) + Math.max(0, reclaimedPx);
        return Math.max(combined, minKeyboardHeightPx(numberRowVisible, density));
    }
}
