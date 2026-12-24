package lab.sumire;
public class Checks {
    public static void main(String[] args) throws Exception{
        assert KeyUsage.KEYS.size()==52;
        assert EditorPolicy.classify(0xac001,0x40000006)==EditorPolicy.Mode.READ_ONLY;
        assert EditorPolicy.classify(0x80011,0x12000002)==EditorPolicy.Mode.READ_ONLY;
        assert EditorPolicy.classify(1,0)==EditorPolicy.Mode.FULL;
        assert EditorPolicy.classify(1,0x1000000)==EditorPolicy.Mode.READ_ONLY;
        assert EditorPolicy.classify(0x11,0)==EditorPolicy.Mode.READ_ONLY;
        assert EditorPolicy.classify(0x21,0)==EditorPolicy.Mode.READ_ONLY;
        assert EditorPolicy.classify(0xd1,0)==EditorPolicy.Mode.READ_ONLY;
        for(int type:new int[]{0,2,0x12,0x81,0x91,0xe1,0x80081,0x80091,0x800e1,0xb1,0xc1})
            assert EditorPolicy.classify(type,0)==EditorPolicy.Mode.OFF : type;
        assert Words.dictionaryRaw("ｇまいｌ").equals("gmail");
        assert Words.dictionaryRaw("おうｔぉおｋ").equals("outlook");
        assert Words.dictionaryRaw("ねｔｆぃｘ").equals("netflix");
        assert Words.dictionaryRaw("っｓｄ").equals("ssd");
        assert Words.literalCandidates("おうｔぉおｋ","outlook",false).containsAll(java.util.List.of("outlook","Outlook"));
        assert Words.literalCandidates("まなかな","manakana",true).contains("manakana");
        assert Words.literalCandidates("まなかな","manakana",false).isEmpty();
        assert Words.literalCandidates("おうｔぉおｋ","unrelated",false).isEmpty();
        RawKeys keys=new RawKeys();
        String[] stages={"お","おう","おうｔ","おうｔｌ","おうｔぉ","おうｔぉお","おうｔぉおｋ"};
        String before="";
        for(int i=0;i<stages.length;i++){
            keys.record(before,stages[i],"outlook".charAt(i),false);
            before=stages[i];
        }
        assert keys.forInput(before).equals("outlook");
        assert keys.forInput("別の入力").isEmpty();
        keys.record(before,"おうｔぉお",null,true);
        assert keys.forInput("おうｔぉお").isEmpty();
        keys.record("","か",'c',false);
        keys.clear();
        assert keys.forInput("か").isEmpty();
        assert Words.dictionaryRaw("ＧＭＡＩＬ").equals("gmail");
        assert Words.dictionaryRaw("そｆｔｗ").equals("softw");
        assert Words.dictionaryRaw("あい").isEmpty();
        assert Words.dictionaryRaw("https://example.com").isEmpty();
        assert Words.suggest("Gmail","mail","",true,false,false).contains("gmail");
        assert Words.suggest("gmail","mail","",true,false,false).contains("Gmail");
        assert Words.suggest("ＧＭＡＩＬ","mail","",true,false,false).containsAll(java.util.List.of("gmail","Gmail"));
        assert Words.recoverMixed("ｇまいｌ").equals("gmail");
        assert Words.recoverMixed("そｆｔｗ").equals("softw");
        assert Words.recoverMixed("gmail").isEmpty();
        assert Words.recoverMixed("あい").isEmpty();
        assert Words.recoverMixed("gまいl@example.com").isEmpty();
        assert Words.suggest("ｇまいｌ","","",true,false,false).containsAll(java.util.List.of("gmail","Gmail"));
        assert Words.suggest("ｇまいｌ","","",false,false,false).isEmpty();
        assert Words.suggest("あい","ai","",true,false,false).containsAll(java.util.List.of("AI","ai"));
        assert Words.suggest("アイ","ai","",true,false,false).contains("AI");
        assert Words.suggest("えーぴーあい","","",true,false,false).contains("API");
        assert Words.suggest("えすえすでぃー","","",true,false,false).contains("SSD");
        assert Words.display("あい","ai").equals("あい");
        assert Words.suggest("あい","ai","",false,false,false).isEmpty();
        assert KeyUsage.preferenceKey("ja-letters","QWERTYKeySpace").equals("press.v1.ja-letters.Space");
        assert KeyUsage.preferenceKey("en-letters","QWERTYKeyShift")!=null;
        assert KeyUsage.preferenceKey("ja-symbols","QWERTYKeyA")!=null;
        assert KeyUsage.preferenceKey("ja-letters","QWERTYKeyNotSelect")==null;
        assert KeyUsage.preferenceKey("ja-letters","arbitrary private content")==null;
        assert KeyUsage.preferenceKey("unknown","QWERTYKeyA")==null;
        for(String pair:new String[]{"クワーティ QWERTY","くわ QWERTY","qwe QWERTY","ぎっと GitHub","andriod Android","gitjub GitHub","qwertt QWERTY","nihomgo 日本語","arigatouu ありがとう","nihngo 日本語","めあ me@example.invalid","あんど Android"}){
            String[] p=pair.split(" ");
            assert Words.suggest(p[0],"","めあ=me@example.invalid",true,true,false).contains(p[1]):pair;
        }
        assert Words.suggest("くわ","","",false,false,false).isEmpty();
        assert Words.suggest("あ","weather","",false,false,true).contains("weather");
        assert Words.suggest("","email","email=private",true,true,true).isEmpty();
        assert !Words.oneEdit("abzz","abcd");
        assert Words.display("っｓｄ","ssd").equals("SSD");
        assert Words.display("っｓｄ","ｓｓｄ").equals("SSD");
        assert Words.display("このっｓｄ","konossd").equals("このSSD");
        assert Words.display("きって","kitte").equals("きって");
        assert Words.display("いそ","iso").equals("いそ");
        assert Words.display("しーぴーゆー","cpu").equals("CPU");
        assert Words.display("ｃふぇｘｐれっｓ","cfexpress").equals("CFexpress");
        assert Words.suggest("ｃふぇくすぷれす","","",true,false,false).contains("CFexpress Type A");
        assert Words.suggest("CFexpress","cfexpress","",true,false,false).contains("CFexpress Type B");
        assert Live.allow("software","そｆｔわえ","software");
        assert Live.allow("githubno","ぎｔふｂの","GitHubの");
        assert Live.allow("cfexpresswo","ｃふぇｘｐれっｓを","CFexpressを");
        assert !Live.allow("kuwa","くわ","kuwa");
        assert !Live.allow("sushi","すし","sushi");
        assert !Live.allow("kyouha","きょうは","kyouha");
        assert !Live.allow("nihon","にほん","にほn");
        for(int i=0;i<5;i++){
            char vowel="aiueo".charAt(i);
            assert Live.resumeN("konn",vowel,"こん"+"あいうえお".charAt(i)).equals("こん"+"なにぬねの".charAt(i));
        }
        assert Live.resumeN("ann",'a',"あんあ").equals("あんな");
        assert Live.resumeN("konn",'ｉ',"こんい").equals("こんに");
        assert Live.resumeN("konn",'i',"こんに").equals("こんに");
        assert Live.resumeN("hannn",'o',"はんの").equals("はんの");
        assert Live.resumeN("han",'o',"はんお").equals("はんお");
        assert Live.resumeN("honn",'t',"ほんｔ").equals("ほんｔ");
        Live live=new Live();
        live.save("github","ぎｔふｂ","GitHub");
        live.save("githubn","ぎｔふｂｎ","GitHubｎ");
        assert live.deleted("githubno","GitHub").equals("github");
        assert live.deleted("githubno","Git").isEmpty();
        live.save("githubn","ぎｔふｂｎ","GitHub");
        assert live.deleted("githubno","GitHub").equals("github");
        assert !Live.allow("githubn","ぎｔふｂｎ","GitHub");
        live.clear();
        assert live.reading("github")==null;
        for(String pair:new String[]{"みり mm","ミリ mm","３５みり 35mm","24.5みりめーとる 24.5mm","67ミリ 67mm","せんち cm","１２０ふれーむぱーせかんど 120fps","256ぎがばいと 256GB","めがびっとぱーせかんど Mbps","めがばいとぱーせかんど MB/s","みりびょう ms"}){
            String[] p=pair.split(" ");
            assert Words.suggest(p[0],"","",true,false,false).contains(p[1]):pair;
        }
        assert Units.candidate("みりょく")==null;
        assert Units.candidate("きろ")==null;
        assert Units.candidate("35みりの")==null;
        assert Units.candidate("35-70みり").equals("35-70mm");
        assert !Words.suggest("みり","miri","",false,false,false).contains("mm");
        assert Words.suggest("みり","miri","みり=ミリ",true,false,false).get(0).equals("ミリ");
        assert Words.display("みり","miri").equals("みり");
        assert Units.candidate("24.5-70みり").equals("24.5-70mm");
        assert Units.candidate("2470みり").equals("2470mm");
        EnglishIndex index=new EnglishIndex(java.util.List.of("software","softwares","github","keyboard","weather","whether","hello","world","read"));
        assert index.predict("softw",true,false).contains("software");
        assert index.predict("githib",false,true).contains("GitHub");
        assert index.predict("keybaord",false,true).contains("keyboard");
        assert index.predict("weathe",false,true).contains("weather");
        assert index.predict("softw",false,false).isEmpty();
        assert index.predict("a",true,true).isEmpty();
        assert index.predict("きょうは",true,true).isEmpty();
        assert index.predict("software",false,true).isEmpty();
        assert java.util.Arrays.equals(Ranker.order(new int[]{0,0,0},false),new int[]{0,1,2});
        assert Ranker.order(new int[]{0,0,40},false)[0]==0;
        assert Ranker.order(new int[]{0,Ranker.evidence(2,0,2),0},true)[0]==1;
        assert Ranker.evidence(2,3,2)>Ranker.evidence(2,0,2);
        AdaptiveLexicon personal=new AdaptiveLexicon();
        assert personal.suggest("そｆ","sof","",true).isEmpty();
        personal.learn("そｆｔｗ","softw","software","");
        assert personal.suggest("そｆ","sof","",true).contains("software");
        assert personal.suggest("そ","so","",true).isEmpty();
        assert personal.suggest("そふｗ","sofw","",true).isEmpty();
        personal.learn("そｆｔｗ","softw","software","");
        assert personal.suggest("そふｗ","sofw","",true).contains("software");
        assert personal.suggest("そふｗ","sofw","",false).isEmpty();
        personal.learn("とうきょう","toukyou","東京都","出張");
        personal.learn("とうきょう","toukyou","東京駅","旅行");
        assert personal.suggest("とう","tou","出張",true).get(0).equals("東京都");
        assert personal.suggest("とう","tou","旅行",true).get(0).equals("東京駅");
        assert AdaptiveLexicon.decode(personal.encode()).suggest("とう","tou","旅行",true).get(0).equals("東京駅");
        personal.learn("password123","","password123","");
        assert personal.suggest("pass","pass","",true).isEmpty();
        for(int i=0;i<300;i++)personal.learn("東京"+(char)(0x4e00+i),"","東京"+(char)(0x4e00+i),"");
        assert AdaptiveLexicon.decode(personal.encode()).suggest("そｆ","sof","",true).isEmpty();
        for(int profile=0;profile<=2;profile++){
            java.util.Set<Character> seen=new java.util.HashSet<>();
            for(char c='a';c<='z';c++)seen.add(VowelLayout.remap(c,profile));
            assert seen.size()==26;
            assert VowelLayout.remap('1',profile)=='1';
            assert VowelLayout.remap('ー',profile)=='ー';
            assert VowelLayout.remap('A',profile)==Character.toUpperCase(VowelLayout.remap('a',profile));
        }
        assert VowelLayout.remap('g',2)=='a';
        assert VowelLayout.remap('h',2)=='i';
        assert VowelLayout.remap('j',2)=='u';
        assert VowelLayout.remap('k',2)=='e';
        assert VowelLayout.remap('l',2)=='o';
        assert CandidateInk.kind("CFexpress",9)==1;
        assert CandidateInk.kind("SSDの価格",9)==2;
        assert CandidateInk.kind("日本語",9)==0;
        assert CandidateInk.kind("にほんご",15)==3;
        ReadingIndex mini=new ReadingIndex(java.util.List.of("こんぴゅた\tcomputer\t0","まいくろそふと\tmicrosoft\t0"));
        assert mini.suggest("コンピューター").contains("computer");
        assert mini.suggest("まいくろそふとの").contains("Microsoftの");
        assert mini.suggest("まいくろそふと").contains("Microsoft");
        assert mini.suggest("まいくろそふと123").isEmpty();
        assert mini.suggest("あい").isEmpty();
        assert mini.suggest("パスワード!").isEmpty();
        if(args.length>0){
            ReadingIndex indexFull=new ReadingIndex(java.nio.file.Files.readAllLines(java.nio.file.Path.of(args[0])));
            assert indexFull.size()>100000;
            String[] trials={
                "まいくろそふと Microsoft","こんぴゅーたー computer","ふぉとしょっぷ Photoshop",
                "あうとるっく Outlook","ねっとふりっくす Netflix","きーぼーど keyboard",
                "ぶらうざー browser","まいくろふぉん microphone","すとりーみんぐ streaming",
                "いんたーねっと internet","そふとうぇあ software","ばってりー battery",
                "あだぷたー adapter","げーみんぐ gaming","すぴーかー speaker","ぶるーとぅーす Bluetooth",
                "いんたーふぇーす interface","へっどふぉん headphone","あっぷる apple","くらうど cloud",
                "かめら camera","れんず lens","まいくろそふとの Microsoftの"
            };
            long start=System.nanoTime();
            for(String trial:trials){
                String[] parts=trial.split(" ");
                assert indexFull.suggest(parts[0]).stream().anyMatch(w->w.equalsIgnoreCase(parts[1])) : trial+" "+indexFull.suggest(parts[0]);
            }
            System.out.println("PASS phonetic dictionary: "+trials.length+" examples, "+indexFull.size()+" rows, "+(System.nanoTime()-start)/1000000.0+" ms total");
        }
        System.out.println("Live, suggestion, and local prediction checks passed");
    }
}
