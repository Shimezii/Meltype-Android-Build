// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

/** Immutable UTF-8 phonetic dictionary. Retain one byte array plus line offsets,
 * not a Java String and backing array for every pronunciation. Generated rows
 * are sorted by BMP kana reading (UTF-8 order equals UTF-16 order here).
 * No substring scanning, automatic replacement, editor context or network. */
public final class ReadingIndex {
    private static final Pattern KANA=Pattern.compile("[ぁ-ゖー]+");
    private static final Pattern ENGLISH=Pattern.compile("[a-z]{3,24}");
    private static final String[] SUFFIXES={"まで","から","です","の","を","に","が","は","で","と","へ"};
    private final byte[] data;
    private final int[] offsets;

    public ReadingIndex(Collection<String> source){this(pack(source));}
    /** Caller owns the stream. APK assets are UTF-8 TSV, with LF line endings. */
    public ReadingIndex(InputStream source) throws IOException {this(read(source));}
    private ReadingIndex(byte[] data){
        this.data=data;
        int count=0;
        for(byte b:data)if(b=='\n')count++;
        if(data.length>0 && data[data.length-1]!='\n')count++;
        offsets=new int[count+1];
        int n=0;
        for(int i=0;i<data.length;i++)if(data[i]=='\n')offsets[++n]=i+1;
        if(n<count)offsets[++n]=data.length;
    }
    private static byte[] pack(Collection<String> source){
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        for(String row:source){
            byte[] bytes=row.getBytes(StandardCharsets.UTF_8);
            out.write(bytes,0,bytes.length);
            out.write('\n');
        }
        return out.toByteArray();
    }
    private static byte[] read(InputStream source) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[65536];
        int n;
        while((n=source.read(buffer))!=-1)out.write(buffer,0,n);
        return out.toByteArray();
    }
    public int size(){return offsets.length-1;}
    static String key(String input){return folded(Words.normalize(input));}
    private static String folded(String s){
        if(s.length()<3 || s.length()>32 || !KANA.matcher(s).matches())return "";
        return s.replace("ー","").replace("っ","").replace("ゔ","ぶ");
    }
    private int end(int row){
        int end=offsets[row+1];
        if(end>offsets[row] && data[end-1]=='\n')end--;
        if(end>offsets[row] && data[end-1]=='\r')end--;
        return end;
    }
    private int comparePrefix(int row,byte[] prefix){
        int start=offsets[row],end=end(row);
        for(int i=0;i<prefix.length;i++){
            if(start+i>=end)return -1;
            int diff=(data[start+i]&255)-(prefix[i]&255);
            if(diff!=0)return diff;
        }
        return 0;
    }
    private int lower(byte[] prefix){
        int lo=0,hi=size();
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(comparePrefix(mid,prefix)<0)lo=mid+1;else hi=mid;
        }
        return lo;
    }
    private void find(String key,String suffix,LinkedHashSet<String> result,int limit,int minCost,int maxCost){
        if(key.length()<3 || key.length()>24)return;
        byte[] prefix=(key+"\t").getBytes(StandardCharsets.UTF_8);
        for(int i=lower(prefix),seen=0;i<size() && seen<16 && result.size()<limit;i++,seen++){
            if(comparePrefix(i,prefix)!=0)break;
            int start=offsets[i]+prefix.length,end=end(i);
            int tab=start;
            while(tab<end && data[tab]!='\t')tab++;
            if(tab==end)continue;
            String word=new String(data,start,tab-start,StandardCharsets.UTF_8);
            if(!ENGLISH.matcher(word).matches())continue;
            int cost;
            try{cost=Integer.parseInt(new String(data,tab+1,end-tab-1,StandardCharsets.UTF_8));}
            catch(NumberFormatException e){continue;}
            if(cost<minCost || cost>maxCost)continue;
            if(!suffix.isEmpty() && (cost>2 || word.length()<4))continue;
            result.add(Words.canonical(word)+suffix);
        }
    }
    public List<String> suggestExact(String input){return suggestRange(input,0,0,4);}
    public List<String> suggestWeak(String input){return suggestRange(input,1,3,4);}
    public List<String> suggest(String input){return suggestRange(input,0,3,4);}
    public boolean hasReading(String input){return !suggestRange(input,0,3,1).isEmpty();}
    private List<String> suggestRange(String input,int minCost,int maxCost,int limit){
        String normalized=Words.normalize(input);
        String reading=folded(normalized);
        if(reading.isEmpty())return Collections.emptyList();
        LinkedHashSet<String> result=new LinkedHashSet<>();
        find(reading,"",result,limit,minCost,maxCost);
        // Keep the same particle suffix order and candidate limits as before.
        if(result.size()<limit)for(String suffix:SUFFIXES){
            if(!normalized.endsWith(suffix))continue;
            String base=folded(normalized.substring(0,normalized.length()-suffix.length()));
            if(base.length()<5)continue;
            find(base,suffix,result,limit,minCost,maxCost);
            if(result.size()>=limit)break;
        }
        return new ArrayList<>(result);
    }
}
