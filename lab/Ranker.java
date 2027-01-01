// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;
import java.util.*;

/** Reorder the supplied candidates only. A repeated explicit selection can overtake the first. */
public final class Ranker {
    public static int evidence(int reading,int context,int word){
        return Math.min(30,reading)*6+Math.min(30,context)*3+Math.min(10,word);
    }
    /** App evidence needs repeated explicit choices; bounded to avoid runaway preference. */
    public static int appEvidence(int count){return Math.min(12,Math.max(0,count-1))*8;}
    public static int[] order(int[] strength, boolean promote){
        Integer[] ids=new Integer[strength.length];
        for(int i=0;i<ids.length;i++)ids[i]=i;
        Arrays.sort(ids,(a,b)->{
            // Keep upstream first unless a strong exact-reading preference exists.
            int sa=score(a,strength[a],promote),sb=score(b,strength[b],promote);
            return sa==sb?Integer.compare(a,b):Integer.compare(sb,sa);
        });
        return Arrays.stream(ids).mapToInt(Integer::intValue).toArray();
    }
    private static int score(int i,int evidence,boolean promote){
        if(i==0)return promote?74+evidence:Integer.MAX_VALUE;
        return 64-Math.min(i,48)+Math.max(0,evidence);
    }
}
