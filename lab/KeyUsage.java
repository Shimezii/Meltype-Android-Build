// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;

/** Counts of fixed UI positions only. Never store output characters or event sequences. */
public final class KeyUsage {
    public static final List<String> LAYERS = Collections.unmodifiableList(Arrays.asList("ja-letters","en-letters","ja-numbers","en-numbers","ja-symbols","en-symbols"));
    public static final List<String> KEYS;
    private static final Map<String,String> NAMES=new HashMap<>();
    static {
        NAMES.put("AtMark","@・長音");
        NAMES.put("Shift","Shift");
        NAMES.put("Delete","BackSpace");
        NAMES.put("SwitchDefaultLayout","配列切替");
        NAMES.put("Emoji","絵文字");
        NAMES.put("SwitchMode","数字・記号切替");
        NAMES.put("Space","空白・変換");
        NAMES.put("Return","確定・Enter");
        NAMES.put("Kuten","句点");
        NAMES.put("Touten","読点");
        NAMES.put("CursorLeft","カーソル左");
        NAMES.put("CursorRight","カーソル右");
        NAMES.put("CursorUp","カーソル上");
        NAMES.put("CursorDown","カーソル下");
        NAMES.put("SwitchRomajiEnglish","あ / A");
        NAMES.put("SwitchNumberKey","数字配列切替");

        List<String> keys=new ArrayList<>();
        for(char c='A';c<='Z';c++)keys.add(String.valueOf(c));
        for(char c='0';c<='9';c++)keys.add(String.valueOf(c));
        keys.addAll(Arrays.asList("AtMark","Shift","Delete","SwitchDefaultLayout","Emoji","SwitchMode","Space","Return",
            "Kuten","Touten","CursorLeft","CursorRight","CursorUp","CursorDown","SwitchRomajiEnglish","SwitchNumberKey"));
        KEYS=Collections.unmodifiableList(keys);
    }
    public static String preferenceKey(String layer,String key) {
        if(!LAYERS.contains(layer)||!key.startsWith("QWERTYKey"))return null;
        String suffix=key.substring("QWERTYKey".length());
        return KEYS.contains(suffix) ? "press.v1."+layer+"."+suffix : null;
    }
    public static String label(String key){return NAMES.containsKey(key) ? NAMES.get(key) : key;}
    public static String layerLabel(String layer){
        return (layer.startsWith("ja-")?"日":"英")+
            (layer.endsWith("letters")?"字":layer.endsWith("numbers")?"数":"記");
    }
    private KeyUsage(){}
}
