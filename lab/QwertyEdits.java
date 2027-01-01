// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/** Bounded noisy-channel hypotheses for an exact QWERTY key trace.
 * No model inference, editor access, learning, or logging here. The real converter
 * validates kana, the installed dictionary shortlists readings, and Nazuna ranks
 * the resulting Viterbi candidates. Costs are heuristic edit priors, not probabilities.
 */
public final class QwertyEdits {
    private QwertyEdits() {}
    public static final int MAX_RAW=28, MAX_INPUT=16, MAX_PROBES=96, MAX_READINGS=3;
    public static final class Reading {
        public final String reading;
        public final int cost;
        Reading(String reading,int cost){this.reading=reading;this.cost=cost;}
    }
    private static boolean ascii(String s){
        if(s==null||s.length()<4||s.length()>MAX_RAW)return false;
        for(int i=0;i<s.length();i++)if(s.charAt(i)<'a'||s.charAt(i)>'z')return false;
        return true;
    }
    private static boolean kana(String s){
        if(s==null||s.length()<2||s.length()>MAX_INPUT)return false;
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if((c<'ぁ'||c>'ゖ')&&c!='ー')return false;
        }
        return true;
    }
    public static boolean eligible(String raw,String input){
        return ascii(raw)&&input!=null&&input.length()>=3&&kana(Words.normalize(input));
    }
    private static void add(Map<String,Integer> variants,String raw,String edited,int cost){
        if(!edited.equals(raw)&&ascii(edited))variants.merge(edited,cost,Math::min);
    }
    /** One keyboard edit: accidental repeat, transposition, nearby substitution,
     * deletion, or missing vowel. Order by error prior, then most recent key.
     */
    static Map<String,Integer> variants(String raw){
        Map<String,Integer> result=new LinkedHashMap<>();
        if(!ascii(raw))return result;
        int n=raw.length();
        for(int i=n-1;i>=1;i--){
            char c=raw.charAt(i);
            if(c==raw.charAt(i-1)){
                boolean triple=c=='n' && (i>=2&&raw.charAt(i-2)=='n' || i+1<n&&raw.charAt(i+1)=='n');
                add(result,raw,raw.substring(0,i)+raw.substring(i+1),triple?1:3);
            }
        }
        for(int i=n-2;i>=0;i--){
            if(raw.charAt(i)!=raw.charAt(i+1))
                add(result,raw,raw.substring(0,i)+raw.charAt(i+1)+raw.charAt(i)+raw.substring(i+2),3);
        }
        for(int i=n-1;i>=0;i--){
            char typed=raw.charAt(i);
            for(char c='a';c<='z';c++){
                if(c!=typed&&Words.near(typed,c))
                    add(result,raw,raw.substring(0,i)+c+raw.substring(i+1),4);
            }
        }
        for(int i=n-1;i>=0;i--)
            add(result,raw,raw.substring(0,i)+raw.substring(i+1),5);
        for(int i=n;i>=0;i--)
            for(char c:new char[]{'a','i','u','e','o','n'})
                add(result,raw,raw.substring(0,i)+c+raw.substring(i),5);
        return result;
    }

    /** Up to three distinct readings. An extra-n structural rescue may be a
     * multi-token phrase, so reserve at most one non-unigram branch; all other
     * branches must have an exact system dictionary reading.
     */
    public static List<Reading> select(String raw,String input,
            Function<String,String> decode,Predicate<String> exactReading){
        if(!eligible(raw,input))return Collections.emptyList();
        String original=Words.normalize(input);
        String decoded=decode.apply(raw);
        if(decoded==null||!original.equals(Words.normalize(decoded)))return Collections.emptyList();
        List<Map.Entry<String,Integer>> variants=new ArrayList<>(variants(raw).entrySet());
        variants.sort(Comparator.comparingInt(Map.Entry::getValue));
        List<Reading> selected=new ArrayList<>(MAX_READINGS);
        Set<String> tried=new HashSet<>();
        int probes=0;
        boolean structural=false;
        for(Map.Entry<String,Integer> v:variants){
            if(probes++>=MAX_PROBES||selected.size()>=MAX_READINGS)break;
            String converted=decode.apply(v.getKey());
            if(converted==null)continue;
            String reading=Words.normalize(converted);
            if(!kana(reading)||reading.equals(original)||Math.abs(reading.length()-original.length())>2||
                !tried.add(reading))continue;
            boolean exact=exactReading.test(reading);
            if(exact||(v.getValue()==1&&!structural)){
                if(!exact)structural=true;
                selected.add(new Reading(reading,v.getValue()));
            }
        }
        return selected;
    }

    /** Conservative initial calibration. Context scoring still has to beat the
     * existing clean-reading guard; these costs never dictate the winner alone. */
    public static int viterbiOffset(int cost){return cost==1?800:cost==3?1400:1800;}
    /** A repeated explicit correction can moderately reduce only its channel penalty. */
    public static float personalChannelCost(int cost,int confirmations){
        return channelCost(cost)-Math.min(4,Math.max(0,confirmations-1))*0.05f;
    }
    public static float channelCost(int cost){return cost==1?0.55f:cost==3?0.85f:1.15f;}
}
