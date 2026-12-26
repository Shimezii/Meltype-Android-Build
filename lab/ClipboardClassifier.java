// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.Locale;
import java.util.regex.Pattern;

/** Offline lightweight rule-based classifier for clipboard items into 4 groups.
 * Priority:
 *   0: Links & contacts (URL, email, phone number)
 *   1: Codes, numbers & model IDs (4-8 digit OTP, paths/commands, alphanumeric model/ID)
 *   2: Text & memos (normal Japanese / English text)
 *   3: Other / manual pin (images, short fragments, symbols only, unclassified)
 * Returns -1 for sensitive items (EXTRA_IS_SENSITIVE), which are excluded from auto-organization.
 */
public final class ClipboardClassifier {
    public static final int SLOT_LINK_CONTACT = 0;
    public static final int SLOT_CODE_NUM = 1;
    public static final int SLOT_TEXT_MEMO = 2;
    public static final int SLOT_OTHER = 3;

    private static final Pattern URL = Pattern.compile("(?i)(https?://|ftp://|www\\.)\\S+");
    private static final Pattern EMAIL = Pattern.compile("(?i)(^|\\s|<)[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}(\\s|>|$)");
    private static final Pattern PHONE = Pattern.compile("^(?:\\+?[0-9]{1,4}[-\\s]?)?(?:\\(?0[0-9]{1,4}\\)?[-\\s]?[0-9]{1,4}[-\\s]?[0-9]{3,4}|0[0-9]{9,10}|\\+[0-9]{7,15})$");
    private static final Pattern OTP_DIGITS = Pattern.compile("^(?:[0-9]{4,8}|[0-9]{3}[-\\s][0-9]{3}|[0-9]{4}[-\\s][0-9]{4})$");
    private static final Pattern PATH_LIKE = Pattern.compile("^(?:~?/|\\.{1,2}/|[A-Za-z]:\\\\)\\S+$");
    private static final Pattern REL_PATH = Pattern.compile("^[A-Za-z0-9._-]+/[A-Za-z0-9._/-]+$");
    private static final Pattern COMMAND_PREFIX = Pattern.compile("^(?:adb|git|ssh|scp|curl|wget|sudo|apt|apt-get|npm|pnpm|yarn|python3?|pip3?|node|java|javac|gradle|gradlew|docker|kubectl|ls|cd|cat|rg|grep|find|chmod|mkdir|rm|cp|mv|pm|am)\\s+.+$");
    private static final Pattern UUID_OR_HEX = Pattern.compile("^(?:[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}|(?=[0-9a-fA-F]{7,64}$)(?=.*[0-9])(?=.*[a-fA-F])[0-9a-fA-F]+)$");
    private static final Pattern MODEL_ID = Pattern.compile("^(?=[A-Za-z0-9._/-]{3,32}$)(?=.*[A-Z])(?=.*[0-9])[A-Z0-9][A-Za-z0-9._/-]*$");

    private ClipboardClassifier() {}

    private static String normalizeDigitsAndHyphens(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '０' && c <= '９') sb.append((char) (c - '０' + '0'));
            else if (c == '＋') sb.append('+');
            else if (c == '（') sb.append('(');
            else if (c == '）') sb.append(')');
            else if (c == '‐' || c == 'ー' || c == '−' || c == '－') sb.append('-');
            else sb.append(c);
        }
        return sb.toString();
    }

    private static boolean hasJapanese(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'ぁ' && c <= 'ゖ') || (c >= 'ァ' && c <= 'ヶ') || (c >= '\u4E00' && c <= '\u9FFF')) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLetterOrJapanese(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetter(c)) return true;
        }
        return false;
    }

    public static int classify(String text, boolean isImage, boolean isSensitive) {
        if (isSensitive) return -1;
        if (isImage) return SLOT_OTHER;
        if (text == null) return SLOT_OTHER;
        String trimmed = text.trim();
        if (trimmed.isEmpty()) return SLOT_OTHER;

        // 1. Links & contacts: URL, email, phone number
        if (URL.matcher(trimmed).find() || EMAIL.matcher(trimmed).find()) {
            return SLOT_LINK_CONTACT;
        }
        String normNum = normalizeDigitsAndHyphens(trimmed);
        if (!trimmed.contains("\n") && PHONE.matcher(normNum).matches()) {
            return SLOT_LINK_CONTACT;
        }

        // 2. Codes, numbers & model IDs: 4-8 digit OTP, paths/commands, uppercase+digit/hyphen IDs
        if (!trimmed.contains("\n")) {
            if (OTP_DIGITS.matcher(normNum).matches()) return SLOT_CODE_NUM;
            if (PATH_LIKE.matcher(trimmed).matches() || REL_PATH.matcher(trimmed).matches()) return SLOT_CODE_NUM;
            if (COMMAND_PREFIX.matcher(trimmed).matches()) return SLOT_CODE_NUM;
            if (UUID_OR_HEX.matcher(trimmed).matches()) return SLOT_CODE_NUM;
            if (MODEL_ID.matcher(trimmed).matches()) return SLOT_CODE_NUM;
        }

        // 4 (early guard). Short fragments or symbols only -> Other
        if (!hasLetterOrJapanese(trimmed)) return SLOT_OTHER;
        if (trimmed.length() <= 2 && !hasJapanese(trimmed)) return SLOT_OTHER;
        if (trimmed.length() == 1) return SLOT_OTHER;

        // 3. Normal Japanese / English text & memos
        return SLOT_TEXT_MEMO;
    }

    /** Operational rule: never overwrite pinned/manual items, and exclude sensitive items. */
    public static boolean shouldAutoAssign(boolean autoEnabled, boolean isPinned, boolean isManual, boolean isSensitive) {
        return autoEnabled && !isPinned && !isManual && !isSensitive;
    }

    /** Operational rule: never auto-delete pinned or manually classified items. */
    public static boolean canAutoDelete(boolean isPinned, boolean isManual) {
        return !isPinned && !isManual;
    }

    /** Operational rule: detect exact duplicate text in existing history so caller promotes it instead of inserting. */
    public static int findDuplicateIndex(java.util.List<String> existingTexts, String incoming) {
        if (existingTexts == null || incoming == null) return -1;
        for (int i = 0; i < existingTexts.size(); i++) {
            if (incoming.equals(existingTexts.get(i))) return i;
        }
        return -1;
    }

    /** Lightweight entry for unit-testing All-tab ordering (pinned first, newest first, no genre headers). */
    public static final class AllTabItem {
        public final long id;
        public final boolean pinned;
        public final long timestamp;
        public final int slot;
        public AllTabItem(long id, boolean pinned, long timestamp, int slot) {
            this.id = id;
            this.pinned = pinned;
            this.timestamp = timestamp;
            this.slot = slot;
        }
    }

    /**
     * Orders items for the "すべて" (All) tab:
     * - No genre section headers (flat list).
     * - Pinned items come first (newest timestamp first).
     * - Normal items follow (newest timestamp first).
     */
    public static java.util.List<AllTabItem> orderAllTab(java.util.List<AllTabItem> items) {
        if (items == null || items.isEmpty()) return java.util.Collections.emptyList();
        java.util.List<AllTabItem> pinned = new java.util.ArrayList<>();
        java.util.List<AllTabItem> normal = new java.util.ArrayList<>();
        for (AllTabItem item : items) {
            if (item == null) continue;
            if (item.pinned) pinned.add(item);
            else normal.add(item);
        }
        java.util.Comparator<AllTabItem> newestFirst = (a, b) -> {
            int cmp = Long.compare(b.timestamp, a.timestamp);
            return cmp != 0 ? cmp : Long.compare(b.id, a.id);
        };
        pinned.sort(newestFirst);
        normal.sort(newestFirst);
        java.util.List<AllTabItem> out = new java.util.ArrayList<>(pinned.size() + normal.size());
        out.addAll(pinned);
        out.addAll(normal);
        return out;
    }
}
