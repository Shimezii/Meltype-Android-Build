// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.function.Predicate;

/** General Latin-prefix + Japanese/katakana/kanji mixed-word candidate generator.
 * Supports:
 *   1. Direct ASCII letter + validated katakana tail (cどらいぶ -> Cドライブ) or short kanji suffix (fち -> F値/f値).
 *   2. 2+ char kana letter reading + 3+ char validated katakana tail (いーまうんと -> eマウント/Eマウント, しーどらいぶ -> Cドライブ).
 *   3. 2+ char kana letter reading + 1-2 char technical/unit kanji suffix (えふち -> F値/f値, びーがた -> B型, えっくすせん -> X線),
 *      resolved via upstream baseCandidates kanji suffix extraction and a general single-kanji suffix reading table.
 *   4. Single-vowel kana prefix + 3+ char phonetic loanword tail (えまうんと -> eマウント/Eマウント).
 * Never replaces the top Japanese candidate or rewrites preedit automatically. */
public final class MixedWords {
    private static final String[][] LETTER_READINGS = {
        {"だぶりゅー", "W"}, {"えっくす", "X"}, {"えいち", "H"}, {"あーる", "R"},
        {"でぃー", "D"}, {"じぇー", "J"}, {"きゅー", "Q"}, {"てぃー", "T"}, {"ぜっと", "Z"},
        {"えー", "A"}, {"びー", "B"}, {"しー", "C"}, {"いー", "E"}, {"えふ", "F"},
        {"じー", "G"}, {"けー", "K"}, {"える", "L"}, {"えむ", "M"}, {"えぬ", "N"},
        {"おー", "O"}, {"ぴー", "P"}, {"えす", "S"}, {"ゆー", "U"}, {"ぶい", "V"}, {"わい", "Y"}
    };

    private static final String[][] VOWEL_KANA = {
        {"え", "e"}, {"あ", "A"}, {"い", "i"}, {"う", "U"}, {"お", "O"}
    };

    // General single-kanji technical, unit, and classification suffix readings (not whole words).
    private static final Map<String, String> SHORT_KANJI_SUFFIXES = new LinkedHashMap<>();
    static {
        String[] pairs = {
            "ち 値", "がた 型", "ばん 版", "そう 層", "きゅう 級", "れつ 列",
            "せん 線", "めん 面", "じく 軸", "かく 角", "てん 点", "たい 帯",
            "は 波", "けい 系", "ど 度", "りつ 率", "すう 数", "しゅ 種",
            "ぐん 群", "きょく 極", "じ 字"
        };
        for (String p : pairs) {
            int sp = p.indexOf(' ');
            SHORT_KANJI_SUFFIXES.put(p.substring(0, sp), p.substring(sp + 1));
        }
    }

    private static final String LOWERCASE_COMMON_FOR_KANJI = "efptxyznk";
    private static final String INVALID_TAIL_STARTS = "んっーぁぃぅぇぉゃゅょゎ";

    private MixedWords() {}

    public static String toKatakana(String hiragana) {
        StringBuilder sb = new StringBuilder(hiragana.length());
        for (int i = 0; i < hiragana.length(); i++) {
            char c = hiragana.charAt(i);
            if (c >= 'ぁ' && c <= 'ゖ') {
                sb.append((char) (c + 0x60));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static boolean isKanji(char c) {
        return c >= '\u4E00' && c <= '\u9FFF';
    }

    private static boolean validLongTail(String tail) {
        if (tail.length() < 3 || tail.length() > 20) return false;
        if (INVALID_TAIL_STARTS.indexOf(tail.charAt(0)) >= 0) return false;
        for (int i = 0; i < tail.length(); i++) {
            char c = tail.charAt(i);
            if (!((c >= 'ぁ' && c <= 'ゖ') || c == 'ー')) return false;
        }
        return true;
    }

    private static void addKatakanaForms(LinkedHashSet<String> out, char letter, String tailKata) {
        char upper = Character.toUpperCase(letter);
        char lower = Character.toLowerCase(letter);
        if (lower == 'e' || lower == 'i') {
            out.add(lower + tailKata);
            out.add(upper + tailKata);
        } else {
            out.add(upper + tailKata);
        }
    }

    private static void addKanjiForms(LinkedHashSet<String> out, char letter, String kanjiSuffix) {
        char upper = Character.toUpperCase(letter);
        char lower = Character.toLowerCase(letter);
        out.add(upper + kanjiSuffix);
        if (LOWERCASE_COMMON_FOR_KANJI.indexOf(lower) >= 0) {
            out.add(lower + kanjiSuffix);
        }
    }

    /** Extract a 1-2 char kanji suffix from upstream candidates when prefixed by the letter or its kana reading. */
    private static void extractKanjiSuffixesFromBase(
        LinkedHashSet<String> out,
        char letter,
        String prefixKana,
        List<String> baseCandidates
    ) {
        if (baseCandidates == null || baseCandidates.isEmpty()) return;
        String prefixKata = prefixKana.isEmpty() ? "" : toKatakana(prefixKana);
        String upper = String.valueOf(Character.toUpperCase(letter));
        String lower = String.valueOf(Character.toLowerCase(letter));
        for (String cand : baseCandidates) {
            if (cand == null || cand.length() < 2) continue;
            String rest = null;
            if (!prefixKata.isEmpty() && cand.startsWith(prefixKata)) {
                rest = cand.substring(prefixKata.length());
            } else if (!prefixKana.isEmpty() && cand.startsWith(prefixKana)) {
                rest = cand.substring(prefixKana.length());
            } else if (cand.startsWith(upper) || cand.startsWith(lower)) {
                rest = cand.substring(1);
            }
            if (rest != null && rest.length() >= 1 && rest.length() <= 2) {
                boolean allKanji = true;
                for (int i = 0; i < rest.length(); i++) {
                    if (!isKanji(rest.charAt(i))) { allKanji = false; break; }
                }
                if (allKanji) {
                    addKanjiForms(out, letter, rest);
                }
            }
        }
    }

    public static List<String> suggest(
        String input,
        String raw,
        List<String> baseCandidates,
        Predicate<String> hasPhoneticReading
    ) {
        if (input == null || input.length() < 2 || input.length() > 32) {
            return Collections.emptyList();
        }
        String norm = Words.normalize(input);
        if (norm.length() < 2) return Collections.emptyList();

        LinkedHashSet<String> out = new LinkedHashSet<>();

        // 1. Direct single ASCII letter + kana tail (e.g. "cどらいぶ", "tしゃつ", "fち").
        char first = norm.charAt(0);
        if (first >= 'a' && first <= 'z' && norm.length() >= 2) {
            String tail = norm.substring(1);
            boolean consonantPrefix = "aeiou".indexOf(first) < 0;
            if (validLongTail(tail)) {
                if (consonantPrefix || hasPhoneticReading.test(tail)) {
                    addKatakanaForms(out, first, toKatakana(tail));
                }
            } else if (consonantPrefix && tail.length() >= 1 && tail.length() <= 3 && tail.matches("[ぁ-ゖ]+")) {
                extractKanjiSuffixesFromBase(out, first, "", baseCandidates);
                String kanji = SHORT_KANJI_SUFFIXES.get(tail);
                if (kanji != null) {
                    addKanjiForms(out, first, kanji);
                }
            }
        }

        // 2. Two-or-more-char kana letter reading + tail (long katakana OR short kanji suffix).
        if (norm.matches("[ぁ-ゖー]+")) {
            for (String[] pair : LETTER_READINGS) {
                String prefix = pair[0];
                if (!norm.startsWith(prefix)) continue;
                String tail = norm.substring(prefix.length());
                if (tail.isEmpty()) break;
                char letter = pair[1].charAt(0);
                if (validLongTail(tail)) {
                    String tailKata = toKatakana(tail);
                    boolean supported = hasPhoneticReading.test(tail);
                    if (!supported && baseCandidates != null) {
                        for (String cand : baseCandidates) {
                            if (cand != null && cand.endsWith(tailKata) && cand.length() > tailKata.length()) {
                                supported = true;
                                break;
                            }
                        }
                    }
                    if (supported) {
                        addKatakanaForms(out, letter, tailKata);
                    }
                } else if (tail.length() >= 1 && tail.length() <= 3) {
                    // Short 1-2 mora technical/unit kanji suffix (e.g. えふち -> F値/f値, びーがた -> B型).
                    extractKanjiSuffixesFromBase(out, letter, prefix, baseCandidates);
                    String kanji = SHORT_KANJI_SUFFIXES.get(tail);
                    if (kanji != null) {
                        addKanjiForms(out, letter, kanji);
                    }
                }
                break;
            }

            // 3. Single-vowel kana prefix (e.g. "えまうんと" -> "eマウント", "eチケット"),
            // strictly requiring a 3+ char known loanword tail. Never used for short kanji suffixes.
            if (out.isEmpty() && norm.length() >= 4) {
                String normRaw = raw == null ? "" : Words.normalize(raw);
                for (String[] pair : VOWEL_KANA) {
                    String prefix = pair[0];
                    if (!norm.startsWith(prefix)) continue;
                    char letter = pair[1].charAt(0);
                    if (!normRaw.isEmpty() && Character.toLowerCase(normRaw.charAt(0)) != Character.toLowerCase(letter)) {
                        continue;
                    }
                    String tail = norm.substring(prefix.length());
                    if (validLongTail(tail) && hasPhoneticReading.test(tail)) {
                        addKatakanaForms(out, letter, toKatakana(tail));
                    }
                    break;
                }
            }
        }

        out.remove(input);
        List<String> list = new ArrayList<>(out);
        return list.size() <= 4 ? list : list.subList(0, 4);
    }
}
