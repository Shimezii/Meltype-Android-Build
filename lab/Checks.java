package lab.sumire;
public class Checks {
    public static void main(String[] args) throws Exception{
        assert KeyUsage.KEYS.size()==52;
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
        System.out.println("Live, suggestion, and local prediction checks passed");
    }
}
