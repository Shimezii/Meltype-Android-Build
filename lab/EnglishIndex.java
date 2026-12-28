// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;
import java.util.*;

/** Immutable sorted lexicon. Work per lookup is bounded by input length and prefix window. */
public final class EnglishIndex {
    private final String[] words;
    public EnglishIndex(Collection<String> source){
        java.util.regex.Pattern p=java.util.regex.Pattern.compile("[a-z]{3,24}");
        words=source.stream().filter(w->p.matcher(w).matches()).distinct().sorted().toArray(String[]::new);
    }
    public boolean contains(String w){return Arrays.binarySearch(words,w)>=0;}
    private int lower(String key){
        int i=Arrays.binarySearch(words,key);
        return i>=0?i:-i-1;
    }
    public List<String> predict(String key, boolean prefix, boolean typo) {
        if(key.length()<4 || key.length()>24)return Collections.emptyList();
        for(int i=0;i<key.length();i++)if(key.charAt(i)<'a'||key.charAt(i)>'z')return Collections.emptyList();
        LinkedHashSet<String> result=new LinkedHashSet<>();
        if(!prefix && !typo)return Collections.emptyList();
        if(prefix){
            List<String> completions=new ArrayList<>();
            for(int i=lower(key),n=0;i<words.length && n<128 && words[i].startsWith(key);i++,n++)
                if(!words[i].equals(key))completions.add(words[i]);
            completions.sort(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
            for(String w:completions.subList(0,Math.min(4,completions.size())))result.add(w);
        }
        // One adjacent swap/substitution, dropped key or extra key. Never rewrite automatically.
        if(typo && !contains(key)){
            Set<String> edits=new TreeSet<>();
            for(int i=0;i<key.length();i++){
                String left=key.substring(0,i),right=key.substring(i+1);
                if(key.length()>4)add(edits,left+right);
                if(i+1<key.length())add(edits,left+key.charAt(i+1)+key.charAt(i)+key.substring(i+2));
                for(char c='a';c<='z';c++)if(c!=key.charAt(i)&&Words.near(c,key.charAt(i)))add(edits,left+c+right);
            }
            if(key.length()<24)for(int i=0;i<=key.length();i++)
                for(char c='a';c<='z';c++)add(edits,key.substring(0,i)+c+key.substring(i));
            List<String> ordered=new ArrayList<>(edits);
            ordered.sort(Comparator.comparingInt((String v)->Math.abs(v.length()-key.length())).thenComparing(Comparator.naturalOrder()));
            for(String w:ordered.subList(0,Math.min(4,ordered.size())))result.add(w);
        }
        List<String> out=new ArrayList<>();
        for(String w:result)out.add(Words.canonical(w));
        return out;
    }
    private void add(Set<String> out,String w){if(w.length()>=4 && contains(w))out.add(w);}
}
