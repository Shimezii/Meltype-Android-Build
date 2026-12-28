// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;

/** Short-lived snapshots, one per typed letter. Never infer a reading after arbitrary edits. */
public final class Live {
    public static final int MAX_SNAPSHOTS=128;
    private static final class Snapshot {
        final String reading, display;
        Snapshot(String reading,String display){this.reading=reading;this.display=display;}
    }
    private final Map<String,Snapshot> entries = new LinkedHashMap<>();
    public void clear(){ entries.clear(); }
    public String reading(String raw){Snapshot value=entries.get(raw);return value==null?null:value.reading;}
    int size(){return entries.size();}
    public void save(String raw,String kana,String display){
        if(raw.isEmpty() || raw.length()>48 || kana.isEmpty() || kana.length()>72)return;
        entries.put(raw,new Snapshot(kana,display));
        if(entries.size()>MAX_SNAPSHOTS){
            // Keep active deletion prefixes even after many edits within one composition.
            Iterator<String> it=entries.keySet().iterator();
            while(it.hasNext()){if(!raw.startsWith(it.next())){it.remove();break;}}
        }
    }
    public String deleted(String raw,String after){
        if(!after.isEmpty()){
            // An unfinished syllable may have shared its display with the last
            // complete word. Prefer a literal Latin prefix over hidden letters.
            String literal=after.toLowerCase(Locale.ROOT);
            if(literal.matches("[a-z]+") && raw.startsWith(literal) && entries.containsKey(literal))
                return literal;
            for(int i=raw.length()-1;i>0;i--){
                String key=raw.substring(0,i);
                Snapshot value=entries.get(key);
                if(value!=null && (after.equals(value.display) || after.equals(value.reading)))return key;
            }
        }
        return "";
    }
    // The incremental converter consumes both n taps as ん. Before a vowel,
    // the second n also starts the next syllable. Never infer this from kana alone.
    static String resumeN(String raw, char key, String kana) {
        if (!raw.endsWith("nn") || raw.endsWith("nnn")) return kana;
        int i = "aiueo".indexOf(key >= 'ａ' && key <= 'ｚ' ? key - 65248 : key);
        if (i < 0 || !kana.endsWith("ん" + "あいうえお".charAt(i))) return kana;
        return kana.substring(0, kana.length()-1) + "なにぬねの".charAt(i);
    }
    public static boolean allow(String raw,String kana,String display){
        if(raw.length()<3 || !raw.matches("[a-z]{3,48}") || display.isEmpty() ||
           display.length()>48 || !display.matches("[a-zA-Zぁ-ゖー]+"))return false;
        if(display.matches("[a-zA-Z]+") && !display.equalsIgnoreCase(raw))return false;
        // Short romanized readings (e.g. "kuwa") should stay Japanese.
        if(display.equalsIgnoreCase(raw)){
            if(!Words.canonical(raw).equals(raw))return true;
            return raw.length()>=5 && !kana.matches("[ぁ-ゖー]+");
        }
        // Avoid converting a single trailing consonant or an incomplete syllable.
        return display.matches(".*[a-zA-Z]{3,}.*") && !kana.matches("[ぁ-ゖー]+");
    }
}
