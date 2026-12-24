// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;
import java.util.*;

/** Immutable, sorted phonetic dictionary. Exact folded reading and a small suffix list;
 * no substring scanning, automatic replacement, editor context or network. */
public final class ReadingIndex {
    private final String[] rows;
    public ReadingIndex(Collection<String> source){rows=source.toArray(new String[0]);}
    public int size(){return rows.length;}
    static String key(String input){
        String s=Words.normalize(input);
        if(s.length()<3 || s.length()>32 || !s.matches("[ぁ-ゖー]+"))return "";
        return s.replace("ー","").replace("っ","").replace("ゔ","ぶ");
    }
    private int lower(String prefix){
        int lo=0,hi=rows.length;
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(rows[mid].compareTo(prefix)<0)lo=mid+1;else hi=mid;
        }
        return lo;
    }
    private void find(String key,String suffix,LinkedHashSet<String> result,int limit,int minCost,int maxCost){
        if(key.length()<3 || key.length()>24)return;
        String prefix=key+"\t";
        for(int i=lower(prefix), seen=0;i<rows.length && seen<16 && result.size()<limit;i++,seen++){
            String row=rows[i];
            if(!row.startsWith(prefix))break;
            int end=row.indexOf('\t',prefix.length());
            if(end<0)continue;
            String word=row.substring(prefix.length(),end);
            if(!word.matches("[a-z]{3,24}"))continue;
            int cost;
            try{cost=Integer.parseInt(row.substring(end+1));}catch(NumberFormatException e){continue;}
            if(cost<minCost || cost>maxCost)continue;
            if(!suffix.isEmpty() && (cost>2 || word.length()<4)) continue;
            result.add(Words.canonical(word)+suffix);
        }
    }
    public List<String> suggestExact(String input){
        return suggestRange(input,0,0);
    }
    public List<String> suggestWeak(String input){
        return suggestRange(input,1,3);
    }
    public List<String> suggest(String input){
        return suggestRange(input,0,3);
    }
    private List<String> suggestRange(String input,int minCost,int maxCost){
        String normalized=Words.normalize(input);
        String reading=key(input);
        if(reading.isEmpty())return Collections.emptyList();
        LinkedHashSet<String> result=new LinkedHashSet<>();
        find(reading,"",result,4,minCost,maxCost);
        // Common particles are allowed as a literal Japanese suffix of a complete reading.
        // Do not infer arbitrary Japanese morphology or replace the user's text.
        if(result.size()<4)for(String suffix:new String[]{"まで","から","です","の","を","に","が","は","で","と","へ"}){
            if(!normalized.endsWith(suffix))continue;
            String base=key(normalized.substring(0,normalized.length()-suffix.length()));
            if(base.length()<5)continue;
            find(base,suffix,result,4,minCost,maxCost);
            if(result.size()>=4)break;
        }
        return new ArrayList<>(result);
    }
}
