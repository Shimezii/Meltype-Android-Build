// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.regex.*;

/** Exact readings only; candidates, never an automatic rewrite of Japanese text. */
public final class Units {
    private static final Map<String,String> VALUES=new LinkedHashMap<>();
    private static final Pattern NUMBER=Pattern.compile("^([+-]?[0-9]+(?:\\.[0-9]+)?(?:-[0-9]+(?:\\.[0-9]+)?)?)[ \\u3000]*(.+)$");
    private static final Pattern MONEY = Pattern.compile("^([0-9]{1,12}(?:\\.[0-9]{1,4})?)[ \\u3000]*まん(えん|ねん)$");
    private static final Pattern MONEY_CONTEXT = Pattern.compile("(?:予算|価格|値段|金額|費用|代金|総額|購入額|支払額|出費|よさん|かかく|ねだん|きんがく|ひよう)(?:は|が|の|で|を|約|およそ|:|：|[ \\u3000]){0,8}\\z");
    static {
        for(String row:new String[]{
            "mm みり みりめーとる","cm せんち せんちめーとる","m めーとる",
            "km きろめーとる","μm まいくろめーとる","nm なのめーとる",
            "g ぐらむ","kg きろぐらむ","mg みりぐらむ",
            "ms みりびょう みりせかんど","s びょう せかんど",
            "Hz へるつ","kHz きろへるつ","MHz めがへるつ","GHz ぎがへるつ",
            "fps えふぴーえす ふれーむぱーせかんど",
            "KB きろばいと","MB めがばいと","GB ぎがばいと","TB てらばいと",
            "kbps きろびっとぱーせかんど","Mbps めがびっとぱーせかんど",
            "Gbps ぎがびっとぱーせかんど","MB/s めがばいとぱーせかんど",
            "W わっと","kW きろわっと","V ぼると","A あんぺあ","mAh みりあんぺああわー",
            "px ぴくせる","MP めがぴくせる","% ぱーせんと","℃ せっし"
        }){
            String[] fields=row.split(" ");
            for(int i=1;i<fields.length;i++)VALUES.put(fields[i],fields[0]);
        }
    }
    /** Bounded candidate-only correction. A valid "万年" is never rewritten. */
    public static boolean ambiguousMoney(String input) {
        if (input == null || input.length() > 48) return false;
        Matcher m = MONEY.matcher(Words.normalize(input));
        return m.matches() && m.group(2).equals("ねん");
    }
    public static String moneyCandidate(String input, boolean typo) {
        if (input == null || input.length() > 48) return null;
        Matcher m = MONEY.matcher(Words.normalize(input));
        if (!m.matches() || (!typo && m.group(2).equals("ねん"))) return null;
        return m.group(1) + "万円";
    }
    public static boolean monetaryContext(String input, String beforeCursor) {
        if (input == null || beforeCursor == null || beforeCursor.isEmpty()) return false;
        // Some editors include the active composing span; others return committed text only.
        String before = Words.normalize(beforeCursor).endsWith(Words.normalize(input))
            ? beforeCursor.substring(0, beforeCursor.length() - input.length()) : beforeCursor;
        // Do not search arbitrary earlier sentences or across line breaks.
        before = before.substring(Math.max(0, before.length() - 32));
        return MONEY_CONTEXT.matcher(before).find();
    }
    public static List<String> rankMoney(String input, String beforeCursor, boolean typo, List<String> candidates) {
        String money = moneyCandidate(input, typo);
        if (money == null || candidates.isEmpty()) return candidates;
        ArrayList<String> out = new ArrayList<>(candidates);
        out.removeIf(money::equals);
        boolean first = !ambiguousMoney(input) || monetaryContext(input, beforeCursor);
        // Keep the normal conversion first unless the reading or nearby context is explicit.
        out.add(first ? 0 : Math.min(1, out.size()), money);
        return out;
    }

    public static String candidate(String input){
        String text=Words.normalize(input);
        String unit=VALUES.get(text);
        if(unit!=null)return unit;
        Matcher m=NUMBER.matcher(text);
        if(!m.matches())return null;
        unit=VALUES.get(m.group(2));
        return unit==null?null:m.group(1)+unit;
    }
}

