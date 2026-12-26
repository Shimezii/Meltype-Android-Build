// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.List;

/** One-tap digit/decimal/comma strip shown transiently right after ASCII digit input. */
public final class NumberStrip {
    public static final boolean DEFAULT_ENABLED = false;
    public static final long SOURCE_ID = -9100L;
    public static final List<String> ITEMS = List.of(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", ".", ","
    );

    private NumberStrip() {}

    public static boolean isAsciiDigit(char c) {
        return c >= '0' && c <= '9';
    }

    public static boolean isNumericVariationChar(Character c) {
        return c != null && (isAsciiDigit(c) || c == '.' || c == ',');
    }

    /** True only when the active preedit ends with an ASCII digit, or a digit followed by '.' / ','. */
    public static boolean shouldShow(String input) {
        if (input == null || input.isEmpty()) return false;
        char last = input.charAt(input.length() - 1);
        if (isAsciiDigit(last)) return true;
        if ((last == '.' || last == ',') && input.length() >= 2) {
            return isAsciiDigit(input.charAt(input.length() - 2));
        }
        return false;
    }
}
