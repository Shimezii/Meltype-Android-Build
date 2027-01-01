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
            "Google ぐーぐる","Outlook あうとるっく","Gmail じーめーる ぐーぐるめーる","Gboard じーぼーど","Meltype めるたいぷ","Sumire すみれ",
            "Illustrator いらすとれーたー","After Effects あふたーえふぇくつ",
            "Adobe あどび","Windows うぃんどうず","YouTube ゆーちゅーぶ",
            "Gemini じぇみに じぇみにー","Antigravity あんちぐらびてぃ あんちぐらびてぃー あんてぃぐらびてぃ",
            "Ali あり あーりー","AliExpress ありえくすぷれす ありえっくすぷれす","Claude くろーど くらうど","Anthropic あんそろぴっく",
            "OpenAI おーぷんえーあい おーぷんあい","Codex こーでっくす こでっくす","Cursor かーそる","Copilot こぱいろっと こぱいろと",
            "Perplexity ぱーぷれきしてぃ ぱーぷれきしてぃー","DeepSeek でぃーぷしーく","Qwen くうぇん くえん","Grok ぐろっく ぐろーく",
            "Ollama おらま おらーま","HuggingFace はぎんぐふぇいす はぎんぐふぇーす","GGUF じーじーゆーえふ",
            "LiteRT らいとあーるてぃー","LiteRT-LM らいとあーるてぃーえるえむ","Nazuna なずな","Zenz ぜんず ぜんつ",
            "Markdown まーくだうん","Obsidian おぶしでぃあん","Termux たーまっくす たーむっくす","SukiSU すきす すきえすゆー",
            "Magisk まじすく","Shizuku しずく","Lawnchair ろーんちぇあ","DuckDuckGo だっくだっくごー",
            "Blackmagic ぶらっくまじっく","DaVinci だびんち だゔぃんち","CaptureOne きゃぷちゃーわん","Procreate ぷろくりえいと",
            "LightroomClassic らいとるーむくらしっく","Suno すの すーの","FLAC ふらっく","Lossless ろすれす",
            "HyperOS はいぱーおーえす","POCO ぽこ","Xiaomi しゃおみ",
            "Sony そにー","Nikon にこん","SIGMA しぐま","Tamron たむろん","Bluetooth ぶるーとぅーす",
            "Instagram いんすたぐらむ","Discord でぃすこーど","Spotify すぽてぃふぁい",
            "English いんぐりっしゅ","keyboard きーぼーど","camera かめら","iPhone あいふぉん","iPad あいぱっど"
        }){
            String[] pair=row.split(" ");
            String word=pair[0].equals("After")?"After Effects":pair[0];
            latin.put(word.toLowerCase(Locale.ROOT).replace(" ",""),word);
            for(int i=word.contains(" ")?2:1;i<pair.length;i++) readings.put(pair[i],word);
        }
        for(String row:TechnicalVocabulary.ROWS){
            String[] parts=row.split("\\|");
            String word=parts[0];
            latin.putIfAbsent(word.toLowerCase(Locale.ROOT).replace(" ",""),word);
            for(int i=1;i<parts.length;i++)readings.putIfAbsent(parts[i],word);
        }
        for(String row:new String[]{"nihongo 日本語","arigatou ありがとう","konnichiha こんにちは","konnichiwa こんにちは","ohayou おはよう","yoroshiku よろしく","onegai お願い","otsukaresama お疲れ様","daijoubu 大丈夫","kyou 今日","ashita 明日","shashin 写真","henkan 変換","nyuuryoku 入力","kakunin 確認","sumimasen すみません","wakarimashita わかりました"}){
            String[] p=row.split(" "); latin.put(p[0],p[1]);
        }
    }
    // Only replace a whole composition for known, unambiguous technical spellings.
    private static final Map<String,String> exact = new HashMap<>();
    static {
        for (String spelling : ("4K 8K 2K AI API UI UX URL SSD HDD CPU GPU RAM ROM USB HDMI NVMe PCIe SATA DDR VRAM JPEG RAW JPG PNG GIF PDF HDR SDR OLED LCD RGB RGBW WiFi DNS VPN LAN WAN TCP HTTP HTTPS URL HTML CSS JSON XML APK SDK ADB NFC GPS SIM eSIM LTE RTX GTX FPS ISO AF MF DSLR EVF CMOS CFexpress QWERTY GitHub Android ChatGPT Photoshop Lightroom Gboard Meltype NVIDIA Bluetooth Google Outlook Gmail Microsoft Netflix YouTube Windows iPhone iPad USB-C UHS-II ProRes LightroomClassic Snapdragon DisplayPort OpenGL Vulkan Linux Termux Kotlin Gradle Wi-Fi").split(" "))
            exact.put(spelling.toLowerCase(Locale.ROOT),spelling);
        // Words such as "sata", "ram", "iso" and "rom" also start ordinary Japanese readings.
    }

    private static final String[] LETTER_NAMES = {
        "えー","びー","しー","でぃー","いー","えふ","じー","えいち","あい","じぇー","けー","える","えむ",
        "えぬ","おー","ぴー","きゅー","あーる","えす","てぃー","ゆー","ぶい","だぶりゅー","えっくす","わい","ぜっと"
    };
    private static final Map<String,String> acronymReadings = new LinkedHashMap<>();
    static {
        for(String word:new TreeSet<>(exact.values())){
            if(!word.matches("[A-Z]{2,6}"))continue;
            StringBuilder reading=new StringBuilder();
            for(char c:word.toCharArray())reading.append(LETTER_NAMES[c-'A']);
            acronymReadings.put(reading.toString(),word);
        }
        acronymReadings.put("えいあい","AI");
        acronymReadings.put("えいぴーあい","API");
    }

    /** Exact curated spelling only (no phonetic-prefix or edit-distance matches). */
    public static String exactTechnicalTerm(String input,String raw){
        if(input==null||input.isEmpty()||input.length()>48)return null;
        String reading=normalize(input);
        String fromReading=readings.get(reading);
        if(fromReading!=null && fromReading.matches("[A-Za-z][A-Za-z0-9 .+_:/-]{0,47}"))return fromReading;
        String key=normalize(raw==null?"":raw);
        if(key.isEmpty())key=reading;
        if(!key.matches("[a-z][a-z0-9.+_:/-]{1,47}"))return null;
        String value=exact.get(key);
        if(value==null)value=latin.get(key);
        return value!=null && value.matches("[A-Za-z][A-Za-z0-9 .+_:/-]{0,47}") ? value:null;
    }
    public static boolean technicalContextNeeded(String input){
        return input!=null && normalize(input).equals("まっく");
    }
    /** Ambiguous Mac reading: prefer the computer only with an explicit nearby platform cue. */
    public static boolean preferMac(String input,String beforeCursor){
        if(!technicalContextNeeded(input)||beforeCursor==null||beforeCursor.isEmpty())return false;
        String left=beforeCursor.endsWith(input)?beforeCursor.substring(0,beforeCursor.length()-input.length()):beforeCursor;
        left=normalize(left.substring(Math.max(0,left.length()-32)));
        if(left.matches("(?s).*(まくどなるど|ばーがー|ぽてと|食べ|飲食|昼食|夕食|朝食).*"))return false;
        return left.matches("(?s).*(?<![a-z0-9])(android|windows|macos|ios|linux|pc|chromeos)(?![a-z0-9]).*") ||
            left.matches("(?s).*(ぱそこん|すまほ|きーぼーど|あぷり|おーえす|端末|開発環境).*");
    }
    /** Preserve all original alternatives and reserve an early, explicitly selectable exact term. */
    public static List<String> rankTechnicalTerm(String input,String raw,String beforeCursor,List<String> original){
        String term=exactTechnicalTerm(input,raw);
        if(term==null||term.equals(input)||original.isEmpty())return original;
        ArrayList<String> result=new ArrayList<>(original);
        boolean first=term.equals(result.get(0)) || (term.equals("Mac") && preferMac(input,beforeCursor));
        result.removeIf(term::equals);
        result.add(first?0:Math.min(1,result.size()),term);
        return result;
    }
    public static String canonical(String word) {
        String key=word.toLowerCase(Locale.ROOT);
        String known=exact.get(key);
        if(known!=null)return known;
        String branded=latin.get(key);
        return branded!=null && branded.matches("[A-Za-z][A-Za-z0-9-]*") ? branded : word;
    }
    public static String display(String input,String typed) {
        String key=normalize(typed);
        String word=exact.get(key);
        if(word!=null && (key.matches("[a-z]{3,24}") && (!key.matches(".*[aeiou].*") ||
            key.matches("cpu|gpu|usb|hdmi|nvme|pcie|jpeg|qwerty|cfexpress|github|android|chatgpt|photoshop|lightroom|gboard|meltype|nvidia|bluetooth|google|youtube|windows|iphone|ipad"))))return word;
        // A doubled consonant can already have become small tsu before a Japanese suffix.
        String normalized=normalize(input);
        if(normalized.endsWith("っsd"))return input.substring(0,input.length()-3)+"SSD";
        return input;
    }

    private static final int[] NEAR=new int[26];
    static {
        String rows="qwertyuiopasdfghjklzxcvbnm";
        double[] start={0,9.75,18.25};
        for(int i=0;i<rows.length();i++)for(int j=0;j<rows.length();j++){
            int y=i<10?0:i<19?1:2, z=j<10?0:j<19?1:2;
            if(Math.abs(y-z)<=1 && Math.abs(i-start[y]-j+start[z])<=1.01)
                NEAR[rows.charAt(i)-'a']|=1<<(rows.charAt(j)-'a');
        }
    }
    static boolean near(char a,char b){
        return a>='a'&&a<='z'&&b>='a'&&b<='z'&&(NEAR[a-'a']&(1<<(b-'a')))!=0;
    }
    static boolean oneEdit(String a,String b){
        if(Math.abs(a.length()-b.length())>1||a.equals(b))return false;
        if(a.length()>b.length())return oneEdit(b,a);
        int i=0;
        while(i<a.length()&&a.charAt(i)==b.charAt(i))i++;
        if(a.length()<b.length())return a.regionMatches(i,b,i+1,a.length()-i);
        if(near(a.charAt(i),b.charAt(i))&&a.regionMatches(i+1,b,i+1,a.length()-i-1))return true;
        return i+1<a.length()&&a.charAt(i)==b.charAt(i+1)&&a.charAt(i+1)==b.charAt(i)&&a.regionMatches(i+2,b,i+2,a.length()-i-2);
    }
    public static String normalize(String s){
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray())b.append(c>='ァ'&&c<='ヶ'?(char)(c-96):c>='！'&&c<='～'?(char)(c-65248):c);
        return b.toString().toLowerCase(Locale.ROOT);
    }
    // Recover a candidate only from mixed Latin/kana preedit if the key trace is lost.
    // Pure Japanese is deliberately excluded; never use this to rewrite the editor.
    private static final Map<Character,String> BASIC_ROMAJI=new HashMap<>();
    static {
        String kana="あいうえおかきくけこがぎぐげごさしすせそざじずぜぞたちつてとだぢづでどなにぬねのはひふへほばびぶべぼぱぴぷぺぽまみむめもやゆよらりるれろわをん";
        String[] roman="a i u e o ka ki ku ke ko ga gi gu ge go sa si su se so za zi zu ze zo ta ti tu te to da di du de do na ni nu ne no ha hi hu he ho ba bi bu be bo pa pi pu pe po ma mi mu me mo ya yu yo ra ri ru re ro wa wo n".split(" ");
        for(int i=0;i<kana.length();i++)BASIC_ROMAJI.put(kana.charAt(i),roman[i]);
        String small="ぁぃぅぇぉゃゅょゎ";
        String[] smallRoman={"la","li","lu","le","lo","lya","lyu","lyo","lwa"};
        for(int i=0;i<small.length();i++)BASIC_ROMAJI.put(small.charAt(i),smallRoman[i]);
    }
    public static String recoverMixed(String input){
        String s=normalize(input);
        if(s.length()<3||s.length()>24)return "";
        boolean ascii=false,kana=false;
        StringBuilder out=new StringBuilder();
        for(int i=0;i<s.length();i++){
            char c=s.charAt(i);
            if(c=='っ' && i+1<s.length()){
                char next=s.charAt(i+1);
                String r=BASIC_ROMAJI.get(next);
                char first=r==null?next:r.charAt(0);
                if(first<'a'||first>'z'||"aeioun".indexOf(first)>=0)return "";
                kana=true;out.append(first);
            }else if(c>='a'&&c<='z'){ascii=true;out.append(c);}
            else{
                String r=BASIC_ROMAJI.get(c);
                if(r==null)return "";
                kana=true;out.append(r);
            }
            if(out.length()>24)return "";
        }
        return ascii&&kana?out.toString():"";
    }
    /** Only bounded Latin/mixed preedit; never inspect surrounding editor text. */
    public static String dictionaryRaw(String input){
        String normalized=normalize(input);
        if(normalized.matches("[a-z]{3,24}"))return normalized;
        return recoverMixed(input);
    }
    /** Literal key spelling is a selectable candidate, even for unknown words.
     * Never automatically replace an ambiguous Japanese reading with this spelling. */
    public static List<String> literalCandidates(String input,String raw,boolean exactTrace){
        if(raw!=null && RomajiShape.isMixedAlnumSymbol(raw)){
            if(!exactTrace && !raw.equalsIgnoreCase(normalize(input)))return Collections.emptyList();
            LinkedHashSet<String> out=new LinkedHashSet<>();
            out.add(canonical(raw));out.add(raw);
            String lower=raw.toLowerCase(Locale.ROOT);
            if(!lower.equals(raw))out.add(lower);
            out.remove(input);
            return new ArrayList<>(out);
        }
        String key=normalize(raw);
        if(!key.matches("[a-z]{2,48}"))return Collections.emptyList();
        if(!exactTrace && !key.equals(dictionaryRaw(input)))return Collections.emptyList();
        LinkedHashSet<String> out=new LinkedHashSet<>();
        out.add(canonical(key));out.add(key);
        out.remove(input);
        return new ArrayList<>(out);
    }
    public static final int MAX_SHORTCUTS = 10000;
    public static final int MAX_SHORTCUT_CHARS = MAX_SHORTCUTS * 290;
    private static final class ShortcutIndex {
        final String source;
        final Map<String,List<String>> entries = new HashMap<>();
        ShortcutIndex(String source) {
            this.source=source;
            int start=0;
            for(int seen=0;seen<MAX_SHORTCUTS&&start<=source.length();seen++){
                int end=source.indexOf('\n',start);
                if(end<0)end=source.length();
                int from=start;
                start=end+1;
                int at=from;
                while(at<end&&source.charAt(at)!='=')at++;
                if(at<=from||at>=end-1)continue;
                String code=normalize(source.substring(from,at).trim());
                String value=source.substring(at+1,end).trim();
                if(code.length()<1||code.length()>48||value.isEmpty()||value.length()>240)continue;
                entries.computeIfAbsent(code,k->new ArrayList<>()).add(value);
            }
        }
    }
    private static volatile ShortcutIndex shortcutIndex = new ShortcutIndex("");
    private static ShortcutIndex shortcuts(String source) {
        ShortcutIndex current=shortcutIndex;
        if(!current.source.equals(source)) {
            current=new ShortcutIndex(source);
            shortcutIndex=current;
        }
        return current;
    }
    private static boolean enough(Set<String> found,String input){
        return found.size()-(found.contains(input)?1:0)-(found.contains("")?1:0)>=4;
    }
    /** Opt-in via explicit user template syntax; no editor or clipboard reads. */
    static String expandShortcut(String value,Date now){
        if(!value.contains("{{"))return value;
        return value.replace("{{date}}",new java.text.SimpleDateFormat("yyyy/MM/dd",Locale.JAPAN).format(now))
            .replace("{{time}}",new java.text.SimpleDateFormat("HH:mm",Locale.JAPAN).format(now))
            .replace("{{datetime}}",new java.text.SimpleDateFormat("yyyy/MM/dd HH:mm",Locale.JAPAN).format(now));
    }
    private static void appendValues(Set<String> found,List<String> values,String input){
        for(String value:values){
            if(enough(found,input))break;
            String expanded=expandShortcut(value,new Date());
            if(expanded.length()<=240)found.add(expanded);
        }
    }
    private static void appendMatches(Set<String> found,Map<String,String> source,String prefix,String input,boolean edits){
        for(Map.Entry<String,String> entry:source.entrySet()){
            if(enough(found,input))break;
            if(edits?oneEdit(prefix,entry.getKey()):entry.getKey().startsWith(prefix))
                found.add(entry.getValue());
        }
    }
    private static List<String> finish(Set<String> found,String input){
        found.remove("");found.remove(input);
        List<String> out=new ArrayList<>(found);
        return out.subList(0,Math.min(out.size(),4));
    }
    public static List<String> suggest(String input,String raw,String custom,boolean dictionary,boolean typo,boolean english){
        if(input.isEmpty()||input.length()>48)return Collections.emptyList();
        String kana=normalize(input), key=normalize(raw.isEmpty()?input:raw);
        Set<String> found=new LinkedHashSet<>();
        ShortcutIndex customIndex=shortcuts(custom);
        appendValues(found,customIndex.entries.getOrDefault(kana,Collections.emptyList()),input);
        if(!key.equals(kana))appendValues(found,customIndex.entries.getOrDefault(key,Collections.emptyList()),input);
        if(enough(found,input))return finish(found,input);
        if(dictionary){
            // Japanese words such as 愛 remain normal conversion candidates.
            // Do not automatically rewrite ambiguous two-letter input.
            if(kana.equals("あい") || kana.equals("えーあい") || kana.equals("えいあい")){
                found.add("AI");
                found.add("ai");
            }
            if(key.equals("gmail") || kana.equals("gmail") || kana.equals("じーめーる") || recoverMixed(kana).equals("gmail")){
                found.add("gmail");
                found.add("Gmail");
            }
            String acronym=acronymReadings.get(kana);
            if(acronym!=null)found.add(acronym);
            String unit = Units.candidate(input);
            if(unit!=null)found.add(unit);
            if (key.equals("cfexpress") || key.equals("cf") || key.equals("cfa") || key.equals("cfb")
                || kana.equals("cfえくすぷれす") || kana.equals("cふぇくすぷれす")
                || kana.equals("しーえふえくすぷれす") || kana.equals("しーえふ")){
                if(!key.equals("cfb"))found.add("CFexpress Type A");
                if(!key.equals("cfa"))found.add("CFexpress Type B");
                found.add("CFexpress");
            }
            if(exact.containsKey(key))found.add(exact.get(key));
            String latinExact=latin.get(key);
            if(latinExact!=null)found.add(latinExact);
            if(key.matches("[bcdfghjklmnpqrstvwxyz]{3,8}"))found.add(key.toUpperCase(Locale.ROOT));
            // Exact pronunciations first, then bounded prefix completion.
            String readExact=readings.get(kana);
            if(readExact!=null)found.add(readExact);
            if(kana.length()>=2)appendMatches(found,readings,kana,input,false);
            if(key.length()>=3)appendMatches(found,latin,key,input,false);
        }
        if(typo&&key.length()>=4&&key.length()<=20)
            appendMatches(found,latin,key,input,true);
        if(english&&!raw.isEmpty())found.add(raw);
        return finish(found,input);
    }
}


