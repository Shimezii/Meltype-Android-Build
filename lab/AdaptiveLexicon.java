// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;
import java.io.*;

/** Small on-device example-based predictor. No network or platform dependencies. */
public final class AdaptiveLexicon {
    static final int LIMIT=256;
    private static final class Entry {
        final String reading, raw, word;
        String context;
        int count, contextCount;
        Entry(String r,String a,String w,String c,int n,int cn){
            reading=r; raw=a; word=w; context=c; count=n; contextCount=cn;
        }
    }
    private final List<Entry> entries=new ArrayList<>();
    static boolean valid(String s){
        return s!=null && s.length()>=1 && s.length()<=48 &&
            s.codePoints().allMatch(c->Character.isLetter(c)||c==' '||c=='ー');
    }
    private static boolean roman(String s){return s.matches("[a-z]{1,48}");}
    // Only remove a grammatical suffix when both reading and surface agree and
    // the remaining surface is a single uninterrupted kanji/kana/Latin stem.
    // Inflected forms (読んで, 見て, まで, etc.) remain intact.
    public static String[] learningUnit(String reading,String word){
        if(reading==null||word==null)return new String[]{reading,word};
        String r=Words.normalize(reading);
        for(String suffix:new String[]{"について","として","からの","までの","での","への","との","から","まで","で","が","を","に","の","は","へ","と","も","や"}){
            if(!r.endsWith(suffix)||!word.endsWith(suffix))continue;
            String stem=word.substring(0,word.length()-suffix.length());
            String yomi=r.substring(0,r.length()-suffix.length());
            // No arbitrary cuts of hiragana, conjugations, or multiword phrases.
            if(yomi.length()<2 || !yomi.matches("[ぁ-ゖー]+") ||
                    !stem.matches("[\\p{IsHan}ァ-ヺーA-Za-z]+") ||
                    stem.matches("[A-Za-z]{1}") || stem.matches("[ァ-ヺー]{1}"))continue;
            return new String[]{yomi,stem};
        }
        return new String[]{r,word};
    }
    public synchronized void learn(String reading,String raw,String word,String previous){
        if(!valid(reading)||!valid(word))return;
        String[] unit=learningUnit(reading,word);
        if(!unit[1].equals(word))raw="";
        reading=unit[0];word=unit[1];
        raw=Words.normalize(raw==null?"":raw);
        if(!roman(raw))raw="";
        if(!valid(previous))previous="";
        Entry match=null;
        for(Entry e:entries)if(e.reading.equals(reading)&&e.raw.equals(raw)&&e.word.equals(word)){match=e;break;}
        if(match==null)match=new Entry(reading,raw,word,previous,0,0);
        else entries.remove(match);
        match.count=Math.min(30,match.count+1);
        if(match.context.equals(previous))match.contextCount=Math.min(30,match.contextCount+1);
        else if(!previous.isEmpty()){
            if(match.contextCount<=1){ match.context=previous; match.contextCount=1; }
            else match.contextCount--;
        }
        entries.add(match);
        if(entries.size()>LIMIT)entries.remove(0);
    }
    public synchronized List<String> suggest(String reading,String raw,String previous,boolean typo){
        if(!valid(reading))return Collections.emptyList();
        String r=Words.normalize(reading), a=Words.normalize(raw==null?"":raw);
        boolean useRaw=roman(a)&&a.length()>=3;
        boolean readingPrefix=r.length()>=(roman(r)?3:2);
        boolean allowCorrection=typo&&useRaw&&a.length()>=4;
        Map<String,Integer> result=new LinkedHashMap<>();
        for(int i=entries.size()-1;i>=0;i--){
            Entry e=entries.get(i);
            boolean exact=r.equals(e.reading)||(useRaw&&a.equals(e.raw));
            boolean prefix=(readingPrefix&&e.reading.startsWith(r))||
                (useRaw&&e.raw.startsWith(a));
            boolean correction=!exact&&!prefix&&allowCorrection&&e.count>=2&&e.raw.length()>=4&&Words.oneEdit(a,e.raw);
            if(!exact&&!prefix&&!correction)continue;
            // Never replace composition; expose at most three suggestions.
            int score=(exact?100:prefix?70:40)+Math.min(15,e.count*3);
            if(previous!=null&&!previous.isEmpty()&&previous.equals(e.context))score+=Math.min(18,e.contextCount*6);
            result.merge(e.word,score,Math::max);
        }
        return result.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
            .limit(3).map(Map.Entry::getKey).collect(java.util.stream.Collectors.toList());
    }
    /** Next-word suggestions require repeated observed adjacency, never fabricated text. */
    public synchronized List<String> next(String previous){
        if(!valid(previous))return Collections.emptyList();
        Map<String,Integer> scores=new LinkedHashMap<>();
        for(int i=entries.size()-1;i>=0;i--){
            Entry e=entries.get(i);
            if(!previous.equals(e.context)||e.contextCount<2||e.word.equals(previous)||
                e.word.length()>24||!e.word.matches("[\\p{IsHan}ぁ-ゖァ-ヺー]+"))continue;
            scores.merge(e.word,e.contextCount,Math::max);
        }
        return scores.entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed())
            .limit(3).map(Map.Entry::getKey).collect(java.util.stream.Collectors.toList());
    }
    public synchronized byte[] encode() throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream o=new DataOutputStream(b)){
            o.writeInt(1);o.writeInt(entries.size());
            for(Entry e:entries){
                o.writeUTF(e.reading);o.writeUTF(e.raw);o.writeUTF(e.word);o.writeUTF(e.context);
                o.writeInt(e.count);o.writeInt(e.contextCount);
            }
        }
        return b.toByteArray();
    }
    public static AdaptiveLexicon decode(byte[] bytes) throws IOException{
        if(bytes.length>262144)throw new IOException("size");
        AdaptiveLexicon model=new AdaptiveLexicon();
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
            if(in.readInt()!=1)throw new IOException("version");
            int n=in.readInt();
            if(n<0||n>LIMIT)throw new IOException("count");
            for(int i=0;i<n;i++){
                String r=in.readUTF(),a=in.readUTF(),w=in.readUTF(),c=in.readUTF();
                int count=in.readInt(),cn=in.readInt();
                if(!valid(r)||(!a.isEmpty()&&!roman(a))||!valid(w)||(!c.isEmpty()&&!valid(c))||
                    count<1||count>30||cn<0||cn>30)throw new IOException("entry");
                String[] unit=learningUnit(r,w);
                model.entries.add(new Entry(unit[0],unit[1].equals(w)?a:"",unit[1],c,count,cn));
            }
            if(in.read()!=-1)throw new IOException("trailing");
        }
        return model;
    }
}

