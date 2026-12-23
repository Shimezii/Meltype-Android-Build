// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

/** Candidate appearance only. No ranking, selection, or commit behavior. */
public final class CandidateInk {
    public static int kind(String word, int type){
        if(type==15)return 3; // upstream reading correction
        boolean latin=false,japanese=false;
        for(int i=0;i<word.length();i++){
            char c=word.charAt(i);
            if(c>='a'&&c<='z'||c>='A'&&c<='Z'||c>='Ａ'&&c<='Ｚ'||c>='ａ'&&c<='ｚ')latin=true;
            if(c>='ぁ'&&c<='ヿ'||c>='一'&&c<='龯'||c>='㐀'&&c<='䶿'||c>='ｦ'&&c<='ﾟ')japanese=true;
        }
        return latin?(japanese?2:1):0;
    }
    private CandidateInk(){}
}
