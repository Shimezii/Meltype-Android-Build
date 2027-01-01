// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;
import java.text.Normalizer;
import java.util.Locale;
/** Full text match, independent of clipboard UI. No additional persisted index. */
public final class ClipboardSearch {
    private ClipboardSearch(){}
    private static String fold(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);}
    public static boolean matches(String query,String text){
        if(query==null||text==null||query.length()>128||query.trim().isEmpty())return false;
        String source=fold(text);
        for(String token:fold(query).trim().split("[\\s\\p{Z}]+"))
            if(!source.contains(token))return false;
        return true;
    }
}
