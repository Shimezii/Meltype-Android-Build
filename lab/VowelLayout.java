// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** A reversible permutation of letter positions; all other keys are unchanged. */
public final class VowelLayout {
    public static final String STANDARD="qwertyuiopasdfghjklzxcvbnm";
    public static final String GROUPED ="qwhrtyjglpksdfaiueozxcvbnm";
    public static final String LIGHT ="qwprtauioeysdfghjklzxcvbnm";
    public static char remap(char c, int profile){
        String layout=profile==1?LIGHT:profile==2?GROUPED:STANDARD;
        char lower=Character.toLowerCase(c);
        boolean wide=lower>='ａ'&&lower<='ｚ';
        if(wide)lower=(char)(lower-0xfee0);
        int index=STANDARD.indexOf(lower);
        if(index<0)return c;
        char mapped=layout.charAt(index);
        if(Character.isUpperCase(c))mapped=Character.toUpperCase(mapped);
        return wide?(char)(mapped+0xfee0):mapped;
    }
    private VowelLayout(){}
}
