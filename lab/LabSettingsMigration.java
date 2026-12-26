// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.Map;

/**
 * One-time, idempotent migration from legacy Lab-only preference keys (0.16.0 and earlier)
 * into the unified Sumire settings model introduced in 0.17.0.
 *
 * Keeps all user data, learning, 52-key statistics, clipboard group names, and custom shortcuts intact.
 */
public final class LabSettingsMigration {
    public static final String MIGRATED_KEY = "migrated_v17";
    public static final int UPSTREAM_MIN_HEIGHT_DP = 180;
    public static final int UPSTREAM_MAX_HEIGHT_DP = 380;
    public static final int UPSTREAM_MIN_WIDTH_PCT = 75;
    public static final int UPSTREAM_MAX_WIDTH_PCT = 100;

    private LabSettingsMigration() {}

    public interface Store {
        boolean contains(String key);
        boolean getBoolean(String key, boolean def);
        int getInt(String key, int def);
        void putBoolean(String key, boolean value);
        void putInt(String key, int value);
    }

    /**
     * Migrates overlapping legacy keys from {@code lab} ("lab01") into {@code upstream}
     * (default SharedPreferences) once. Safe to call multiple times.
     *
     * @return true if migration ran on this call, false if already migrated.
     */
    public static boolean migrate(Store lab, Store upstream) {
        if (lab.getBoolean(MIGRATED_KEY, false)) return false;

        // 1. Legacy Lab keyboard size override ("size", "height", "width") ->
        //    upstream master keys ("keyboard_height", "keyboard_width").
        if (lab.getBoolean("size", false)) {
            if (lab.contains("height")) {
                int h = clamp(lab.getInt("height", 280), UPSTREAM_MIN_HEIGHT_DP, UPSTREAM_MAX_HEIGHT_DP);
                upstream.putInt("keyboard_height", h);
            }
            if (lab.contains("width")) {
                int w = clamp(lab.getInt("width", 100), UPSTREAM_MIN_WIDTH_PCT, UPSTREAM_MAX_WIDTH_PCT);
                upstream.putInt("keyboard_width", w);
            }
            // Clear the legacy override flag so upstream size is the single source of truth.
            lab.putBoolean("size", false);
        }

        // 2. Number strip default changed from true -> false in 0.17.0.
        //    Existing users who explicitly wrote "numStrip" keep their saved choice;
        //    users who never set it inherit the new default (false) automatically.

        lab.putBoolean(MIGRATED_KEY, true);
        return true;
    }

    /** Utility adapter for unit tests using plain Maps. */
    public static Store mapStore(final Map<String, Object> map) {
        return new Store() {
            @Override public boolean contains(String key) { return map.containsKey(key); }
            @Override public boolean getBoolean(String key, boolean def) {
                Object v = map.get(key);
                return v instanceof Boolean ? (Boolean) v : def;
            }
            @Override public int getInt(String key, int def) {
                Object v = map.get(key);
                return v instanceof Number ? ((Number) v).intValue() : def;
            }
            @Override public void putBoolean(String key, boolean value) { map.put(key, value); }
            @Override public void putInt(String key, int value) { map.put(key, value); }
        };
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
