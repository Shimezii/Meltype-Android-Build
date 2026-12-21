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
        System.out.println("16 prediction checks passed");
    }
}
