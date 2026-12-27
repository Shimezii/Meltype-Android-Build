// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;

/**
 * Protects normal Japanese dictionary conversions from being overtaken by:
 *   1. Forced/split "AI*" clause candidates (e.g. AI痕が, AI根が, AIコンが) on longer readings (あいこん, あいこんが)
 *      while keeping exact "あい" -> "AI" and bare-particle "AIが" usable.
 *   2. Excessive colored Lab candidates (MixedWords / ReadingIndex weak matches like ikon/eichen/eichorn/icahn)
 *      from occupying rows 1-2 ahead of normal Japanese candidates.
 */
public final class CandidateGuard {

    /** Maximum number of strong Lab candidates allowed in the upper band when normal Japanese hits exist. */
    public static final int MAX_UPPER_LAB_WITH_JP = 2;

    private static final Set<String> BARE_PARTICLES = Set.of(
        "が", "は", "の", "を", "に", "で", "と", "も", "へ", "や", "か",
        "から", "まで", "より", "です", "だ", "ね", "よ", "な", "って"
    );

    // Common grammatical and everyday forms normally written in kana.
    private static final Set<String> NATURAL_KANA = Set.of(
        "など", "などの", "などが", "などを", "などに", "などで", "などと", "などは",
        "こうして", "そうして", "どうして", "こうした", "そうした", "どうした",
        "できる", "できない", "できた", "できます", "できて", "できれば",
        "こと", "ことが", "ことを", "ことに", "ことは", "もの", "ため", "ために",
        "ほう", "ほうが", "よう", "ように", "ような", "ようです", "とき", "ところ",
        "いろいろ", "とりあえず", "なるほど", "おすすめ", "ありがとう", "よろしく",
        "すみません", "ください", "いただく", "いただきます", "あり", "なし",
        "それ", "これ", "あれ", "どれ", "こちら", "そちら", "ここ", "そこ",
        "でも", "また", "ただ", "かな", "けど", "そして", "しかし", "なので",
        "という", "って", "について", "として", "したい", "して", "しない",
        "もっと", "まだ", "すでに", "なるべく", "わかる", "わかった", "わからない"
    );

    public static boolean preferKana(String input) {
        return input != null && input.matches("[ぁ-ゖー]+") && NATURAL_KANA.contains(input);
    }

    private CandidateGuard() {}

    /** True when the candidate contains only Japanese characters (hiragana/katakana/kanji/prolonged) and no Latin. */
    public static boolean isPureJapanese(String word) {
        if (word == null || word.isEmpty()) return false;
        boolean hasJp = false;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
                (c >= 'ａ' && c <= 'ｚ') || (c >= 'Ａ' && c <= 'Ｚ')) {
                return false;
            }
            if ((c >= 'ぁ' && c <= 'ヿ') || (c >= '\u4E00' && c <= '\u9FFF') ||
                (c >= '\u3400' && c <= '\u4DBF') || c == 'ー' || c == '々') {
                hasJp = true;
            }
        }
        return hasJp;
    }

    /** True when the candidate contains at least one katakana or kanji character (i.e. an actual conversion, not raw hiragana echo). */
    public static boolean isConvertedJapanese(String word, String normalizedInput) {
        if (!isPureJapanese(word)) return false;
        if (normalizedInput != null && Words.normalize(word).equals(normalizedInput)) {
            // Exact hiragana echo (e.g. "あいこん" for "あいこん") is not a kanji/katakana conversion;
            // katakana like "アイコン" IS a converted Japanese candidate.
            boolean hasKatakanaOrKanji = false;
            for (int i = 0; i < word.length(); i++) {
                char c = word.charAt(i);
                if ((c >= 'ァ' && c <= 'ヶ') || (c >= '\u4E00' && c <= '\u9FFF') || (c >= '\u3400' && c <= '\u4DBF')) {
                    hasKatakanaOrKanji = true;
                    break;
                }
            }
            return hasKatakanaOrKanji;
        }
        return true;
    }

    /**
     * Detects forced prefix-split "AI*" candidates on longer Japanese readings such as:
     *   input="あいこん"   -> "AI根", "AI痕", "AIコン" -> true
     *   input="あいこんが" -> "AI痕が", "AI根が", "AIコンが", "AI婚が", "AIコンガ", "AI紺が" -> true
     * Does NOT flag:
     *   input="あい"       -> "AI", "ai" -> false
     *   input="あいが"     -> "AIが" -> false (bare particle after AI)
     */
    public static boolean isForcedAiSplit(String candidate, String input) {
        if (candidate == null || input == null) return false;
        String normInput = Words.normalize(input);
        if (normInput.length() < 3) return false;
        if (normInput.equals("えーあい") || normInput.equals("えいあい")) return false;
        if (!normInput.startsWith("あい")) return false;
        if (candidate.length() <= 2) return false;
        String head = candidate.substring(0, 2);
        if (!head.equalsIgnoreCase("AI")) return false;
        String rest = candidate.substring(2);
        if (BARE_PARTICLES.contains(rest)) return false;
        // Must have Japanese tail (kanji/katakana/hiragana), not an English word starting with "ai" like "airport".
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if ((c >= 'ぁ' && c <= 'ヿ') || (c >= '\u4E00' && c <= '\u9FFF') || (c >= '\u3400' && c <= '\u4DBF')) {
                return true;
            }
        }
        return false;
    }

    /**
     * Merges upstream base candidate strings with strong and weak Lab candidate strings:
     * - When input is a normal Japanese reading (hiragana/katakana) AND base contains converted Japanese
     *   dictionary hits (e.g. アイコン / アイコンが):
     *     1. Normal converted Japanese candidates come FIRST (guaranteeing Japanese #1).
     *     2. At most MAX_UPPER_LAB_WITH_JP (2) strong Lab candidates are placed after the top Japanese hit(s),
     *        preventing colored Lab candidates from hijacking rows 1-2.
     *     3. Remaining normal Japanese candidates follow.
     *     4. Demoted forced "AI*" split candidates, overflow strong Lab, and weak Lab candidates
     *        (e.g. ikon/eichen/eichorn/icahn) are placed in the tail.
     * - For NON_ROMAJI / ASCII / mixed-alnum inputs (v0.14, F1.4, a@b, gmail, outlook):
     *     Preserves existing high-priority Lab placement right after base[0].
     */
    public static List<String> mergeOrder(
        String input,
        String raw,
        List<String> baseStrings,
        List<String> strongLab,
        List<String> weakLab
    ) {
        if (baseStrings == null) baseStrings = Collections.emptyList();
        if (strongLab == null) strongLab = Collections.emptyList();
        if (weakLab == null) weakLab = Collections.emptyList();

        String normInput = input == null ? "" : Words.normalize(input);
        boolean isKanaInput = normInput.matches("[ぁ-ゖー]+");
        boolean isNonRomaji = raw != null && !raw.isEmpty() && RomajiShape.isNonRomaji(raw);

        List<String> convertedJp = new ArrayList<>();
        List<String> rawEchoJp = new ArrayList<>();
        List<String> demotedAi = new ArrayList<>();
        List<String> otherBase = new ArrayList<>();

        for (String w : baseStrings) {
            if (w == null || w.isEmpty()) continue;
            if (isForcedAiSplit(w, input)) {
                demotedAi.add(w);
            } else if (isConvertedJapanese(w, normInput)) {
                convertedJp.add(w);
            } else if (isPureJapanese(w)) {
                rawEchoJp.add(w);
            } else {
                otherBase.add(w);
            }
        }

        // Standard Japanese-first protected path
        if (isKanaInput && !isNonRomaji && !convertedJp.isEmpty()) {
            LinkedHashSet<String> out = new LinkedHashSet<>();

            // Check if exact katakana of input exists in convertedJp (e.g. "アイコン" for "あいこん", "アイコンが" for "あいこんが")
            // When forced AI* splits existed at the front of base, normal convertedJp is already promoted to index 0!
            // Keep top 1 normal Japanese candidate at index 0 strictly.
            boolean plainKana = input.matches("[ぁ-ゖー]+");
            // Preserve a good upstream literal choice; common kana forms should not
            // be converted merely because a kanji/katakana alternative exists.
            if (plainKana && (preferKana(input) || (!baseStrings.isEmpty() && input.equals(baseStrings.get(0))))) {
                out.add(input);
            }
            out.add(convertedJp.get(0));

            // Allow up to MAX_UPPER_LAB_WITH_JP strong Lab candidates (excluding forced AI splits)
            // after top Japanese candidate(s):
            // - For short 2-char readings like "あい" -> AI/ai, "くわ" -> QWERTY, "みり" -> mm,
            //   or explicit MixedWords like "えまうんと" -> eマウント/Eマウント, "えふち" -> F値/f値,
            //   putting up to 2 strong Lab candidates right after convertedJp[0] keeps them easily reachable
            //   while NEVER replacing #1 Japanese and NEVER flooding rows 1-2!
            List<String> filteredStrong = new ArrayList<>();
            for (String w : strongLab) {
                if (w != null && !w.isEmpty() && !w.equals(input) && !isForcedAiSplit(w, input)) {
                    filteredStrong.add(w);
                }
            }
            int upperLabCap = Math.min(filteredStrong.size(), MAX_UPPER_LAB_WITH_JP);
            // If there are multiple convertedJp hits AND input >= 3 chars AND no forced-exact acronym,
            // keep at least 1 convertedJp before strongLab (already added above), then up to 2 strongLab.
            for (int i = 0; i < upperLabCap; i++) {
                out.add(filteredStrong.get(i));
            }

            // Keep the original reading directly reachable, even when the upstream
            // provider did not generate it or the learned ranking prefers kanji.
            if (plainKana) out.add(input);

            // Add all remaining normal Japanese conversions, other base candidates, and hiragana echo
            for (int i = 1; i < convertedJp.size(); i++) out.add(convertedJp.get(i));
            out.addAll(otherBase);
            out.addAll(rawEchoJp);

            // Tail: overflow strong Lab, weak Lab (ikon/eichen/eichorn/icahn), and demoted AI* split candidates
            for (int i = upperLabCap; i < filteredStrong.size(); i++) {
                out.add(filteredStrong.get(i));
            }
            for (String w : weakLab) {
                if (w != null && !w.isEmpty() && !w.equals(input) && !isForcedAiSplit(w, input)) {
                    out.add(w);
                }
            }
            out.addAll(demotedAi);
            return new ArrayList<>(out);
        }

        // Non-romaji / ASCII / mixed-alnum / no converted Japanese hits: preserve existing order (base[0] + lab + rest)
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (!baseStrings.isEmpty()) {
            out.add(baseStrings.get(0));
        }
        if (isKanaInput && !isNonRomaji && input.matches("[ぁ-ゖー]+") && preferKana(input)) {
            LinkedHashSet<String> kanaFirst = new LinkedHashSet<>();
            kanaFirst.add(input);
            kanaFirst.addAll(out);
            out = kanaFirst;
        }
        for (String w : strongLab) {
            if (w != null && !w.isEmpty() && !w.equals(input)) out.add(w);
        }
        if (isKanaInput && !isNonRomaji && input.matches("[ぁ-ゖー]+")) out.add(input);
        for (String w : weakLab) {
            if (w != null && !w.isEmpty() && !w.equals(input)) out.add(w);
        }
        for (int i = 1; i < baseStrings.size(); i++) {
            String w = baseStrings.get(i);
            if (w != null && !w.isEmpty()) out.add(w);
        }
        return new ArrayList<>(out);
    }
}
