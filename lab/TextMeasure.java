// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.regex.*;

/** Local Unicode code point count, not UTF-16 length or language model tokens. */
public final class TextMeasure {
    private TextMeasure(){}
    public static final String COUNT_ID="sumire_lab_local_count";
    public static final String PROOFREAD_ID="sumire_lab_local_proofread";
    public static final int MAX_SELECTION=100_000;
    private static final Pattern NUMBER=Pattern.compile("\\p{Nd}+(?:[.,．，:/：-]\\p{Nd}+)*");
    private static final Pattern URL=Pattern.compile("(?i)https?://[^\\s\\p{Z}]+");
    public static int characters(String s){return s.codePointCount(0,s.length());}
    public static int nonWhitespace(String s){
        return (int)s.codePoints().filter(c->!(Character.isWhitespace(c)||Character.isSpaceChar(c))).count();
    }
    public static int lines(String s){
        if(s.isEmpty())return 0;
        int n=1;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='\r'){n++;if(i+1<s.length()&&s.charAt(i+1)=='\n')i++;}
            else if(c=='\n'||c=='\u2028'||c=='\u2029')n++;
        }
        return n;
    }
    public static String summary(String s){
        return "文字数 "+characters(s)+"（空白・改行を除く "+nonWhitespace(s)+"） / "+lines(s)+"行";
    }
    private static List<String> matches(Pattern pattern,String s){
        ArrayList<String> found=new ArrayList<>();Matcher m=pattern.matcher(s);
        while(m.find())found.add(m.group());
        return found;
    }
    /** Reject obvious numerical/URL changes in proofreading; not a semantic guarantee. */
    public static boolean safeProofread(String before,String after){
        return before!=null&&after!=null&&!after.isBlank()&&
            matches(NUMBER,before).equals(matches(NUMBER,after))&&matches(URL,before).equals(matches(URL,after));
    }
}
