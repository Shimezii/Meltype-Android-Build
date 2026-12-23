package lab.sumire;
public class Checks {
    public static void main(String[] args){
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
        assert Units.candidate("35-70みり")==null;
        assert !Words.suggest("みり","miri","",false,false,false).contains("mm");
        assert Words.suggest("みり","miri","みり=ミリ",true,false,false).get(0).equals("ミリ");
        assert Words.display("みり","miri").equals("みり");
        System.out.println("Live and suggestion checks passed");
    }
}
