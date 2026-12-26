// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.Map;

/**
 * One-time, idempotent migration from legacy Lab-only preference keys (0.16.0 and earlier)
 * and 0.17.0 stranded keys ("keyboard_height"/"keyboard_width") into the real upstream
 * Sumire preference keys:
 *   - qwerty_keyboard_height_preference / qwerty_keyboard_width_preference
 *   - independent_keyboard_size_romaji_portrait_height / independent_keyboard_size_romaji_portrait_width
 *
 * Keeps all user data, learning, 52-key statistics, clipboard group names, and custom shortcuts intact.
 */
public final class LabSettingsMigration {
    public static final String MIGRATED_KEY = "migrated_v17";
    public static final String MIGRATED_V18_KEY = "migrated_v18";
    public static final int UPSTREAM_MIN_HEIGHT_DP = 100;
    public static final int UPSTREAM_MAX_HEIGHT_DP = 420;
    public static final int UPSTREAM_MIN_WIDTH_PCT = 32;
    public static final int UPSTREAM_MAX_WIDTH_PCT = 100;

    public static final String KEY_QWERTY_HEIGHT = "qwerty_keyboard_height_preference";
    public static final String KEY_QWERTY_WIDTH = "qwerty_keyboard_width_preference";
    public static final String KEY_ROMAJI_PORTRAIT_HEIGHT = "independent_keyboard_size_romaji_portrait_height";
    public static final String KEY_ROMAJI_PORTRAIT_WIDTH = "independent_keyboard_size_romaji_portrait_width";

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
     * (default SharedPreferences) once, and recovers stranded 0.17.0 keys in {@code migrated_v18}.
     *
     * @return true if any migration step ran on this call, false if already migrated.
     */
    public static boolean migrate(Store lab, Store upstream) {
        boolean changed = false;

        if (!lab.getBoolean(MIGRATED_KEY, false)) {
            if (lab.getBoolean("size", false)) {
                if (lab.contains("height")) {
                    int h = clamp(lab.getInt("height", 280), UPSTREAM_MIN_HEIGHT_DP, UPSTREAM_MAX_HEIGHT_DP);
                    upstream.putInt(KEY_QWERTY_HEIGHT, h);
                    upstream.putInt(KEY_ROMAJI_PORTRAIT_HEIGHT, h);
                }
                if (lab.contains("width")) {
                    int w = clamp(lab.getInt("width", 100), UPSTREAM_MIN_WIDTH_PCT, UPSTREAM_MAX_WIDTH_PCT);
                    upstream.putInt(KEY_QWERTY_WIDTH, w);
                    upstream.putInt(KEY_ROMAJI_PORTRAIT_WIDTH, w);
                }
                lab.putBoolean("size", false);
            }
            lab.putBoolean(MIGRATED_KEY, true);
            changed = true;
        }

        // 0.18.0 recovery: 0.17.0 wrote to unused "keyboard_height"/"keyboard_width" instead of
        // qwerty_keyboard_*_preference and independent_keyboard_size_romaji_portrait_*.
        if (!lab.getBoolean(MIGRATED_V18_KEY, false)) {
            if (upstream.contains("keyboard_height")) {
                int h = clamp(upstream.getInt("keyboard_height", 220), UPSTREAM_MIN_HEIGHT_DP, UPSTREAM_MAX_HEIGHT_DP);
                upstream.putInt(KEY_QWERTY_HEIGHT, h);
                upstream.putInt(KEY_ROMAJI_PORTRAIT_HEIGHT, h);
            }
            if (upstream.contains("keyboard_width")) {
                int w = clamp(upstream.getInt("keyboard_width", 100), UPSTREAM_MIN_WIDTH_PCT, UPSTREAM_MAX_WIDTH_PCT);
                upstream.putInt(KEY_QWERTY_WIDTH, w);
                upstream.putInt(KEY_ROMAJI_PORTRAIT_WIDTH, w);
            }
            lab.putBoolean(MIGRATED_V18_KEY, true);
            changed = true;
        }

        return changed;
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
