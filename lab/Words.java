// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire;

import java.util.*;

/** Bounded suggestion engine. Never edits the editor or replaces the first result. */
public final class Words {
    private static final Map<String,String> readings = new LinkedHashMap<>();
    private static final Map<String,String> latin = new LinkedHashMap<>();
    static {
        for(String row: new String[]{
            "QWERTY くわーてぃ くわーてぃー くうぇるてぃ くぉーてぃ くわてぃ",
            "Android あんどろいど","GitHub ぎっとはぶ","ChatGPT ちゃっとじーぴーてぃー ちゃっとじーぴーてぃ",
            "Lightroom らいとるーむ","Photoshop ふぉとしょっぷ","NVIDIA えぬびでぃあ",
            "Google ぐーぐる","Gboard じーぼーど","Meltype めるたいぷ","Sumire すみれ",
            "Illustrator いらすとれーたー","After Effects あふたーえふぇくつ",
            "Adobe あどび","Windows うぃんどうず","YouTube ゆーちゅーぶ",
            "Gemini じぇみに","HyperOS はいぱーおーえす","POCO ぽこ","Xiaomi しゃおみ",
            "Sony そにー","Nikon にこん","SIGMA しぐま","Tamron たむろん","Bluetooth ぶるーとぅーす",
            "Instagram いんすたぐらむ","Discord でぃすこーど","Spotify すぽてぃふぁい",
            "English いんぐりっしゅ","keyboard きーぼーど","camera かめら","iPhone あいふぉん","iPad あいぱっど"
        }){
            String[] pair=row.split(" ");
            String word=pair[0].equals("After")?"After Effects":pair[0];
            latin.put(word.toLowerCase(Locale.ROOT).replace(" ",""),word);
            for(int i=word.contains(" ")?2:1;i<pair.length;i++) readings.put(pair[i],word);
        }
        for(String row:new String[]{"nihongo 日本語","arigatou ありがとう","konnichiha こんにちは","konnichiwa こんにちは","ohayou おはよう","yoroshiku よろしく","onegai お願い","otsukaresama お疲れ様","daijoubu 大丈夫","kyou 今日","ashita 明日","shashin 写真","henkan 変換","nyuuryoku 入力","kakunin 確認","sumimasen すみません","wakarimashita わかりました"}){
            String[] p=row.split(" "); latin.put(p[0],p[1]);
        }
    }
    static boolean near(char a,char b){
        String rows="qwertyuiopasdfghjklzxcvbnm";
        int i=rows.indexOf(a),j=rows.indexOf(b);
        if(i<0||j<0)return false;
        int y=i<10?0:i<19?1:2, z=j<10?0:j<19?1:2;
        double[] start={0,9.75,18.25};
        return Math.abs(y-z)<=1 && Math.abs(i-start[y]-j+start[z])<=1.01;
    }
    static boolean oneEdit(String a,String b){
        if(Math.abs(a.length()-b.length())>1||a.equals(b))return false;
        if(a.length()>b.length())return oneEdit(b,a);
        int i=0;
        while(i<a.length()&&a.charAt(i)==b.charAt(i))i++;
        if(a.length()<b.length())return a.substring(i).equals(b.substring(i+1));
        if(near(a.charAt(i),b.charAt(i))&&a.substring(i+1).equals(b.substring(i+1)))return true;
        return i+1<a.length()&&a.charAt(i)==b.charAt(i+1)&&a.charAt(i+1)==b.charAt(i)&&a.substring(i+2).equals(b.substring(i+2));
    }
    public static String normalize(String s){
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray())b.append(c>='ァ'&&c<='ヶ'?(char)(c-96):c>='！'&&c<='～'?(char)(c-65248):c);
        return b.toString().toLowerCase(Locale.ROOT);
    }
    public static List<String> suggest(String input,String raw,String custom,boolean dictionary,boolean typo,boolean english){
        if(input.isEmpty()||input.length()>48)return Collections.emptyList();
        String kana=normalize(input), key=normalize(raw.isEmpty()?input:raw);
        Set<String> found=new LinkedHashSet<>();
        for(String line:custom.split("\n",101)){
            int at=line.indexOf('=');
            if(at<=0||at==line.length()-1)continue;
            String code=normalize(line.substring(0,at).trim());
            if(!code.isEmpty()&&(code.equals(kana)||code.equals(key)))found.add(line.substring(at+1).trim());
        }
        if(dictionary){
            if(kana.length()>=2)readings.forEach((k,v)->{if(k.startsWith(kana))found.add(v);});
            if(key.length()>=3)latin.forEach((k,v)->{if(k.startsWith(key))found.add(v);});
        }
        if(typo&&key.length()>=4&&key.length()<=20)
            latin.forEach((k,v)->{if(oneEdit(key,k))found.add(v);});
        if(english&&!raw.isEmpty())found.add(raw);
        found.remove(""); found.remove(input);
        List<String> out=new ArrayList<>(found);
        return out.subList(0,Math.min(out.size(),4));
    }
}
