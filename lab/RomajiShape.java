// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.Locale;
import java.util.Set;

/** Structural character/keystroke classifier based on Japanese romaji phonotactics.
 * Runs before dictionary lookup:
 *   NON_ROMAJI: invalid consonant clusters (st, pr, ssd, cf, th, ph, ck, ...),
 *               non-'n' trailing consonant, non-romaji letters (q, v, ungrouped l/x),
 *               or letter + digit/symbol mix (v0.14, F1.4, a@b).
 *   ROMAJI:     segmentable into standard Japanese romaji morae (emaunnto, manakana, kyouha).
 *   OTHER:      empty, pure digits/symbols, spaces, or non-ASCII text.
 */
public final class RomajiShape {
    public enum Kind { NON_ROMAJI, ROMAJI, OTHER }

    private static final Set<String> THREE = Set.of(
        "sha", "shi", "shu", "she", "sho",
        "cha", "chi", "chu", "che", "cho",
        "tsu", "tsa", "tsi", "tse", "tso",
        "kya", "kyi", "kyu", "kye", "kyo",
        "gya", "gyi", "gyu", "gye", "gyo",
        "sya", "syi", "syu", "sye", "syo",
        "zya", "zyi", "zyu", "zye", "zyo",
        "jya", "jyi", "jyu", "jye", "jyo",
        "tya", "tyi", "tyu", "tye", "tyo",
        "dya", "dyi", "dyu", "dye", "dyo",
        "nya", "nyi", "nyu", "nye", "nyo",
        "hya", "hyi", "hyu", "hye", "hyo",
        "bya", "byi", "byu", "bye", "byo",
        "pya", "pyi", "pyu", "pye", "pyo",
        "mya", "myi", "myu", "mye", "myo",
        "rya", "ryi", "ryu", "rye", "ryo",
        "tha", "thi", "thu", "the", "tho",
        "dha", "dhi", "dhu", "dhe", "dho",
        "wha", "whi", "whu", "whe", "who",
        "fya", "fyu", "fyo", "kwa", "gwa",
        "lya", "lyu", "lyo", "lwa", "ltu", "lka", "lke",
        "xya", "xyu", "xyo", "xwa", "xtu", "xka", "xke"
    );

    private static final Set<String> FOUR = Set.of("ltsu", "xtsu");
    private static final String VOWELS = "aeiou";
    private static final String SINGLE_ONSETS = "kstnhmyrwgzdbpfj";
    private static final String SOKUON_CONSONANTS = "kstcpbdfghjmrwzy";
    private static final String INLINE_SYMBOLS = "._-@/+:#";

    private RomajiShape() {}

    public static boolean isMixedAlnumSymbol(String s) {
        if (s == null || s.length() < 2 || s.length() > 48) return false;
        boolean hasLetter = false;
        boolean hasDigitOrSym = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                hasLetter = true;
            } else if ((c >= '0' && c <= '9') || INLINE_SYMBOLS.indexOf(c) >= 0) {
                hasDigitOrSym = true;
            } else {
                return false;
            }
        }
        return hasLetter && hasDigitOrSym;
    }

    public static Kind classify(String raw) {
        if (raw == null || raw.length() < 2 || raw.length() > 48) return Kind.OTHER;
        if (isMixedAlnumSymbol(raw)) {
            // Pure romaji with long-vowel '-' (e.g. "su-pa-") can still be romaji.
            if (raw.matches("[a-zA-Z]+-[a-zA-Z-]*") && isValidRomaji(raw.toLowerCase(Locale.ROOT))) {
                return Kind.ROMAJI;
            }
            return Kind.NON_ROMAJI;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c < 'a' || c > 'z') return Kind.OTHER;
        }
        return isValidRomaji(lower) ? Kind.ROMAJI : Kind.NON_ROMAJI;
    }

    public static boolean isNonRomaji(String raw) {
        return classify(raw) == Kind.NON_ROMAJI;
    }

    public static boolean isValidRomaji(String s) {
        if (s == null || s.isEmpty()) return false;
        int n = s.length();
        boolean[] dp = new boolean[n + 1];
        dp[0] = true;
        for (int i = 0; i < n; i++) {
            if (!dp[i]) continue;
            char c = s.charAt(i);
            // Vowels and long-vowel hyphen.
            if (VOWELS.indexOf(c) >= 0 || c == '-') {
                dp[i + 1] = true;
            }
            // Syllabic 'n': "nn" or 'n' at end or 'n' before non-vowel/non-y.
            if (c == 'n') {
                if (i + 1 == n) {
                    dp[i + 1] = true;
                } else {
                    char next = s.charAt(i + 1);
                    if (next == 'n') {
                        dp[i + 2] = true;
                    } else if (VOWELS.indexOf(next) < 0 && next != 'y') {
                        dp[i + 1] = true;
                    }
                }
            }
            // Sokuon: doubled consonant (e.g. "tt" in "kitte", "ss" in "massugu").
            if (i + 2 < n && c == s.charAt(i + 1) && SOKUON_CONSONANTS.indexOf(c) >= 0) {
                dp[i + 1] = true;
            }
            // 2-char CV or small vowel (la/li/lu/le/lo, xa/xi/xu/xe/xo).
            if (i + 2 <= n) {
                char c2 = s.charAt(i + 1);
                if (VOWELS.indexOf(c2) >= 0 && (SINGLE_ONSETS.indexOf(c) >= 0 || c == 'l' || c == 'x')) {
                    dp[i + 2] = true;
                }
            }
            // 3-char romaji morae.
            if (i + 3 <= n && THREE.contains(s.substring(i, i + 3))) {
                dp[i + 3] = true;
            }
            // 4-char romaji morae (ltsu, xtsu).
            if (i + 4 <= n && FOUR.contains(s.substring(i, i + 4))) {
                dp[i + 4] = true;
            }
        }
        return dp[n];
    }

    /** Assemble Lab candidates with structural romaji priority:
     *  - NON_ROMAJI raw literals rank high (right after core/alternate), even without dictionary hits.
     *  - MixedWords outrank weak-vowel/penalized ReadingIndex hits (e.g. eマウント above amount).
     *  - Valid-romaji raw literals (e.g. emaunnto) are omitted when dict/mixed/phonetic hits exist,
     *    and only kept at lowest priority when no structured hit exists and showRawRomajiLiteral is ON.
     */
    public static java.util.List<String> assemble(
        String input,
        String raw,
        java.util.List<String> coreAndAlt,
        java.util.List<String> dictWords,
        java.util.List<String> soundExact,
        java.util.List<String> mixed,
        java.util.List<String> soundWeak,
        java.util.List<String> literal,
        java.util.List<String> englishMore,
        boolean showRawRomajiLiteral,
        int limit
    ) {
        Kind kind = classify(raw);
        boolean hasStructuredHit = !dictWords.isEmpty() || !soundExact.isEmpty() || !mixed.isEmpty() || !soundWeak.isEmpty();
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        out.addAll(coreAndAlt);
        if (kind == Kind.NON_ROMAJI) {
            out.addAll(literal);
        }
        out.addAll(dictWords);
        out.addAll(soundExact);
        out.addAll(mixed);
        out.addAll(soundWeak);
        out.addAll(englishMore);
        if (kind != Kind.NON_ROMAJI && showRawRomajiLiteral && !hasStructuredHit) {
            out.addAll(literal);
        }
        out.remove("");
        if (input != null) out.remove(input);
        java.util.List<String> list = new java.util.ArrayList<>(out);
        return list.size() <= limit ? list : list.subList(0, limit);
    }
}
