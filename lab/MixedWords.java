// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.function.Predicate;

/** General Latin-prefix + Japanese/katakana mixed-word candidate generator.
 * Relies on phonetic reading validation rather than individual hand-registered compounds.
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

    private static boolean validTail(String tail) {
        if (tail.length() < 3 || tail.length() > 20) return false;
        if (INVALID_TAIL_STARTS.indexOf(tail.charAt(0)) >= 0) return false;
        for (int i = 0; i < tail.length(); i++) {
            char c = tail.charAt(i);
            if (!((c >= 'ぁ' && c <= 'ゖ') || c == 'ー')) return false;
        }
        return true;
    }

    private static void addForms(LinkedHashSet<String> out, char letter, String tailKata) {
        char upper = Character.toUpperCase(letter);
        char lower = Character.toLowerCase(letter);
        if (lower == 'e' || lower == 'i') {
            out.add(lower + tailKata);
            out.add(upper + tailKata);
        } else {
            out.add(upper + tailKata);
        }
    }

    public static List<String> suggest(
        String input,
        String raw,
        List<String> baseCandidates,
        Predicate<String> hasPhoneticReading
    ) {
        if (input == null || input.length() < 4 || input.length() > 32) {
            return Collections.emptyList();
        }
        String norm = Words.normalize(input);
        if (norm.length() < 4) return Collections.emptyList();

        LinkedHashSet<String> out = new LinkedHashSet<>();

        // 1. Direct single ASCII letter + pure hiragana tail (e.g. "cどらいぶ", "tしゃつ", "eまうんと").
        char first = norm.charAt(0);
        if (first >= 'a' && first <= 'z') {
            String tail = norm.substring(1);
            if (validTail(tail)) {
                boolean consonantPrefix = "aeiou".indexOf(first) < 0;
                if (consonantPrefix || hasPhoneticReading.test(tail)) {
                    addForms(out, first, toKatakana(tail));
                }
            }
        }

        // 2. Two-or-more-char kana letter reading + validated tail (e.g. "いーまうんと", "しーどらいぶ", "てぃーしゃつ").
        if (norm.matches("[ぁ-ゖー]+")) {
            for (String[] pair : LETTER_READINGS) {
                String prefix = pair[0];
                if (!norm.startsWith(prefix)) continue;
                String tail = norm.substring(prefix.length());
                if (!validTail(tail)) continue;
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
                    addForms(out, pair[1].charAt(0), tailKata);
                }
                break;
            }

            // 3. Single-vowel kana prefix (e.g. "えまうんと" -> "eマウント", "eチケット"),
            // strictly requiring the tail to be a known loanword (len >= 3).
            if (out.isEmpty()) {
                String normRaw = raw == null ? "" : Words.normalize(raw);
                for (String[] pair : VOWEL_KANA) {
                    String prefix = pair[0];
                    if (!norm.startsWith(prefix)) continue;
                    char letter = pair[1].charAt(0);
                    if (!normRaw.isEmpty() && Character.toLowerCase(normRaw.charAt(0)) != Character.toLowerCase(letter)) {
                        continue;
                    }
                    String tail = norm.substring(prefix.length());
                    if (validTail(tail) && hasPhoneticReading.test(tail)) {
                        addForms(out, letter, toKatakana(tail));
                    }
                    break;
                }
            }
        }

        out.remove(input);
        List<String> list = new ArrayList<>(out);
        return list.size() <= 3 ? list : list.subList(0, 3);
    }
}
