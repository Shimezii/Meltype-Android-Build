package lab.sumire;
public class Checks {
    private static boolean originalNear(char a,char b){
        String rows="qwertyuiopasdfghjklzxcvbnm";
        int i=rows.indexOf(a),j=rows.indexOf(b);
        if(i<0||j<0)return false;
        int y=i<10?0:i<19?1:2,z=j<10?0:j<19?1:2;
        double[] start={0,9.75,18.25};
        return Math.abs(y-z)<=1 && Math.abs(i-start[y]-j+start[z])<=1.01;
    }
    private static boolean originalEdit(String a,String b){
        if(Math.abs(a.length()-b.length())>1||a.equals(b))return false;
        if(a.length()>b.length())return originalEdit(b,a);
        int i=0;
        while(i<a.length()&&a.charAt(i)==b.charAt(i))i++;
        if(a.length()<b.length())return a.substring(i).equals(b.substring(i+1));
        if(originalNear(a.charAt(i),b.charAt(i))&&a.substring(i+1).equals(b.substring(i+1)))return true;
        return i+1<a.length()&&a.charAt(i)==b.charAt(i+1)&&a.charAt(i+1)==b.charAt(i)&&a.substring(i+2).equals(b.substring(i+2));
    }
    private static void await(java.util.concurrent.CountDownLatch latch) {
        try {
            if(!latch.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("queue timeout");
        } catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    private static void latestQueueChecks() throws Exception {
        var queue=new LatestWorkQueue();
        var started=new java.util.concurrent.CountDownLatch(1);
        var unblock=new java.util.concurrent.CountDownLatch(1);
        var latest=new java.util.concurrent.CountDownLatch(1);
        var events=new java.util.concurrent.CopyOnWriteArrayList<Integer>();
        try {
            queue.submitLatest(()->{started.countDown();await(unblock);events.add(-1);});
            await(started);
            for(int i=0;i<500;i++){
                final int n=i;
                queue.submitLatest(()->{events.add(n);if(n==499)latest.countDown();});
            }
            unblock.countDown();
            await(latest);
            assert events.equals(java.util.List.of(-1,499)):events;
            var started2=new java.util.concurrent.CountDownLatch(1);
            var unblock2=new java.util.concurrent.CountDownLatch(1);
            var done=new java.util.concurrent.CountDownLatch(1);
            queue.submitLatest(()->{started2.countDown();await(unblock2);});
            await(started2);
            queue.submitLatest(()->events.add(500));
            queue.discard();
            queue.submitLatest(()->events.add(501));
            queue.barrier(()->events.add(502));
            queue.submitLatest(()->{events.add(503);done.countDown();});
            unblock2.countDown();
            await(done);
            assert events.equals(java.util.List.of(-1,499,502,503)):events;
        } finally {
            unblock.countDown();queue.shutdown();
            assert queue.awaitTermination(6,java.util.concurrent.TimeUnit.SECONDS);
        }
    }
    public static void main(String[] args) throws Exception{
        latestQueueChecks();
        var profileFlags = new java.util.HashMap<String,Boolean>();
        assert SettingsGroup.state(SettingsGroup.ENGLISH,k->profileFlags.getOrDefault(k,true))==SettingsGroup.STANDARD;
        profileFlags.put("exactTechnical",false);
        assert SettingsGroup.state(SettingsGroup.ENGLISH,k->profileFlags.getOrDefault(k,true))==SettingsGroup.CUSTOM;
        assert profileFlags.size()==1;
        assert SettingsGroup.updates(SettingsGroup.ENGLISH,SettingsGroup.CUSTOM).isEmpty();
        profileFlags.putAll(SettingsGroup.updates(SettingsGroup.ENGLISH,SettingsGroup.OFF));
        assert SettingsGroup.state(SettingsGroup.ENGLISH,k->profileFlags.getOrDefault(k,true))==SettingsGroup.OFF;
        assert !profileFlags.containsKey("qwertyContextOptIn") && !profileFlags.containsKey("typo");
        profileFlags.putAll(SettingsGroup.updates(SettingsGroup.ENGLISH,SettingsGroup.STANDARD));
        assert SettingsGroup.state(SettingsGroup.ENGLISH,k->profileFlags.getOrDefault(k,true))==SettingsGroup.STANDARD;
        var coreProfile=new java.util.HashMap<>(java.util.Map.of("core",true,"realtime",true));
        coreProfile.putAll(SettingsGroup.coreUpdates(0));
        assert !coreProfile.get("core") && coreProfile.get("realtime");
        coreProfile.putAll(SettingsGroup.coreUpdates(1));
        assert SettingsGroup.coreMode(coreProfile.get("core"),coreProfile.get("realtime"))==1;
        assert SettingsGroup.updates(SettingsGroup.CORRECTION,SettingsGroup.OFF).size()==3;

        var macBase=java.util.List.of("マック","まっく","待っく");
        assert Words.suggest("まっく","makku","",true,true,false).contains("Mac");
        assert "Mac".equals(Words.exactTechnicalTerm("まっく","makku"));
        assert "MacBook".equals(Words.exactTechnicalTerm("まっくぶっく",""));
        assert Words.exactTechnicalTerm("まっ","mat")==null;
        assert Words.rankTechnicalTerm("まっく","makku","最近Androidでまっく",macBase).get(0).equals("Mac");
        assert Words.rankTechnicalTerm("まっく","makku","最近Androidでまっく",macBase).containsAll(macBase);
        assert Words.rankTechnicalTerm("まっく","makku","",macBase).get(1).equals("Mac");
        assert Words.rankTechnicalTerm("まっく","makku","Androidでハンバーガーを検索してまっく",macBase).get(0).equals("マック");
        assert TextMeasure.characters("A😀あ\r\n　")==6;
        assert TextMeasure.nonWhitespace("A😀あ\r\n　")==3;
        assert TextMeasure.lines("A😀あ\r\n　")==2;
        assert TextMeasure.lines("")==0;
        assert TextMeasure.safeProofread("55万円の物を買た https://example.com","55万円の物を買った https://example.com");
        assert !TextMeasure.safeProofread("55万円","56万円");
        assert !TextMeasure.safeProofread("https://example.com","https://example.org");
        assert !TextMeasure.safeProofread("文章"," ");

        // The opt-in accepts ordinary chat editors that merely discourage suggestions,
        // never private/no-personalized-learning, URI, email, password, or numeric editors.
        assert EditorPolicy.contextOptInEligible(0xac001,0x40000006);
        assert !EditorPolicy.contextOptInEligible(0xac001,0x1000000);
        assert !EditorPolicy.contextOptInEligible(0x80011,0);
        assert !EditorPolicy.contextOptInEligible(0x80021,0);
        assert !EditorPolicy.contextOptInEligible(0x80081,0);
        assert !EditorPolicy.contextOptInEligible(2,0);
        assert !EditorPolicy.contextOptInEligible(1,0);
        // Deterministic injected decoder/dictionary, not a simulated neural score.
        var qwerty=QwertyEdits.select("nannnenn","なんねん",
            key->key.equals("nannnenn")?"なんねん":key.equals("nannenn")?"なんえん":"raw",
            reading->false);
        assert qwerty.size()==1 && qwerty.get(0).reading.equals("なんえん") && qwerty.get(0).cost==1;
        var swap=QwertyEdits.select("ohyaou","おひゃおう",
            key->key.equals("ohyaou")?"おひゃおう":key.equals("ohayou")?"おはよう":"raw",
            reading->reading.equals("おはよう"));
        assert swap.size()==1 && swap.get(0).reading.equals("おはよう") && swap.get(0).cost==3;
        assert QwertyEdits.select("ohyaou","おひゃおう",
            key->key.equals("ohyaou")?"おひゃおう":key.equals("ohayou")?"おはよう":"raw",
            reading->false).isEmpty();
        assert QwertyEdits.select("nannnenn","別の入力",key->"なんねん",reading->true).isEmpty();
        assert QwertyEdits.select("nannnenn","なんねん",key->"なんえん",reading->true).isEmpty();
        assert QwertyEdits.variants("githun").containsKey("github");
        assert QwertyEdits.variants("konnnichiha").containsKey("konnichiha");
        assert QwertyEdits.variants("ohyaou").containsKey("ohayou");
        assert QwertyEdits.variants("konnchiha").containsKey("konnichiha");
        assert QwertyEdits.variants("https://example.com").isEmpty();
        assert !QwertyEdits.eligible("a".repeat(29),"あいう");
        var count=new java.util.concurrent.atomic.AtomicInteger();
        var capped=QwertyEdits.select("abcdefghijklmnopqrstuvwxyz","あいう",
            key->{count.incrementAndGet();return key.equals("abcdefghijklmnopqrstuvwxyz")?"あいう":"unknown";},
            reading->true);
        assert capped.isEmpty() && count.get()<=QwertyEdits.MAX_PROBES+1;
        assert QwertyEdits.viterbiOffset(1)<QwertyEdits.viterbiOffset(4);
        assert QwertyEdits.channelCost(1)<QwertyEdits.channelCost(4);

        assert QwertyEdits.personalChannelCost(3,1)==QwertyEdits.channelCost(3);
        assert QwertyEdits.personalChannelCost(3,2)<QwertyEdits.channelCost(3);
        assert QwertyEdits.personalChannelCost(3,100)==QwertyEdits.personalChannelCost(3,5);
        assert QwertyEdits.personalChannelCost(1,100)>0;
        assert Ranker.appEvidence(0)==0 && Ranker.appEvidence(1)==0;
        assert Ranker.appEvidence(3)>Ranker.appEvidence(2) && Ranker.appEvidence(100)==Ranker.appEvidence(13);
        assert ClipboardSearch.matches("ＳＳＤ カメラ","予算のカメラとssdについて");
        assert !ClipboardSearch.matches("ssd レンズ","SSD カメラ");
        assert !ClipboardSearch.matches("  ","anything");
        assert Words.literalCandidates("4k","4k",true).contains("4K");
        assert Words.expandShortcut("日付={{date}},時刻={{time}},{{unknown}}",new java.util.Date(0))
            .matches("日付=\\d{4}/\\d{2}/\\d{2},時刻=\\d{2}:\\d{2},\\{\\{unknown\\}\\}");
        var nextModel=new AdaptiveLexicon();
        nextModel.learn("こうにゅう","kounyuu","購入","カメラ");
        assert nextModel.next("カメラ").isEmpty();
        nextModel.learn("こうにゅう","kounyuu","購入","カメラ");
        assert nextModel.next("カメラ").equals(java.util.List.of("購入"));
        assert nextModel.next("レンズ").isEmpty();
        assert AdaptiveLexicon.decode(nextModel.encode()).next("カメラ").equals(java.util.List.of("購入"));
        nextModel.learn("software","software","software","カメラ");
        nextModel.learn("software","software","software","カメラ");
        assert !nextModel.next("カメラ").contains("software");
        assert TextActions.size()==11;
        var actionKeys=new java.util.HashSet<String>();
        for(int i=0;i<TextActions.size();i++){
            assert actionKeys.add(TextActions.key(i));
            assert !TextActions.title(i).isBlank() && !TextActions.instruction(i).isBlank();
        }
        for(char a='a';a<='z';a++)for(char b='a';b<='z';b++)
            assert Words.near(a,b)==originalNear(a,b);
        var random=new java.util.Random(111);
        String alphabet="abcqwertyuiop012あ";
        for(int n=0;n<10000;n++){
            StringBuilder a=new StringBuilder(),b=new StringBuilder();
            for(int i=random.nextInt(8);i>0;i--)a.append(alphabet.charAt(random.nextInt(alphabet.length())));
            for(int i=random.nextInt(8);i>0;i--)b.append(alphabet.charAt(random.nextInt(alphabet.length())));
            assert Words.oneEdit(a.toString(),b.toString())==originalEdit(a.toString(),b.toString());
        }
        assert Words.suggest("test","test","invalid\n=wrong\ntest=first\n\ntest=second\n",false,false,false).equals(java.util.List.of("first","second"));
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
        assert Words.suggest("だびんちりぞるぶ","","",true,false,false).contains("DaVinci Resolve");
        assert Words.suggest("えすろぐすりー","","",true,false,false).contains("S-Log3");
        assert Words.suggest("しーえふえくすぷれすたいぷえー","","",true,false,false).contains("CFexpress Type A");
        assert Words.suggest("らましーぴーぴー","","",true,false,false).contains("llama.cpp");
        RetryBackoff retry=new RetryBackoff();
        assert retry.ready(0);
        retry.failure(0);
        assert !retry.ready(499) && retry.ready(500);
        retry.failure(500);
        assert !retry.ready(1499) && retry.ready(1500);
        for(int i=0;i<20;i++)retry.failure(2000);
        assert !retry.ready(31999) && retry.ready(32000);
        retry.success();
        assert retry.ready(0);
        Live bounded=new Live();
        bounded.save("a","あ","a");
        bounded.save("ab","あb","ab");
        for(int i=0;i<400;i++)bounded.save("ab"+i,"あb"+i,"display"+i);
        assert bounded.size()<=Live.MAX_SNAPSHOTS;
        assert bounded.reading("a").equals("あ") && bounded.reading("ab").equals("あb");
        assert bounded.deleted("ab399","ab").equals("ab");
        assert Units.candidate("みりょく")==null;
        assert Units.candidate("きろ")==null;
        assert Units.candidate("35みりの")==null;
        assert Units.candidate("35-70みり").equals("35-70mm");
        assert !Words.suggest("みり","miri","",false,false,false).contains("mm");
        assert Words.suggest("みり","miri","みり=ミリ",true,false,false).get(0).equals("ミリ");
        assert Words.display("みり","miri").equals("みり");
        assert Units.candidate("24.5-70みり").equals("24.5-70mm");
        assert Units.candidate("2470みり").equals("2470mm");
        var year=java.util.List.of("55万年","55万ねん","55まんねん");
        assert Units.moneyCandidate("55まんねん",true).equals("55万円");
        assert Units.moneyCandidate("５５マンネン",true).equals("55万円");
        assert Units.moneyCandidate("1.5まんえん",false).equals("1.5万円");
        assert Units.moneyCandidate("55まんねん",false)==null;
        assert Units.moneyCandidate("55まんねんまえ",true)==null;
        assert Units.moneyCandidate("まんねん",true)==null;
        assert Units.rankMoney("55まんねん","ちなみにα7Vと24-70などの予算55まんねん",true,year).get(0).equals("55万円");
        assert Units.rankMoney("55まんねん","予算は約",true,year).get(0).equals("55万円");
        assert Units.rankMoney("55まんねん","地球の歴史55まんねん",true,year).equals(java.util.List.of("55万年","55万円","55万ねん","55まんねん"));
        assert Units.rankMoney("55まんねん","予算\n",true,year).get(0).equals("55万年");
        assert Units.rankMoney("55まんねん","予算",false,year).equals(year);
        assert Units.rankMoney("55まんねん","",true,year).contains("55万年");
        assert Units.rankMoney("55まんえん","",false,year).get(0).equals("55万円");
        // 0.24.0 user report: "SSDは今買おうと思うとなんねん".
        var questionYears=java.util.List.of("何年","なんねん","なん年","何ねん");
        assert Units.ambiguousMoney("なんねん");
        assert Units.ambiguousMoney("ナンネン");
        assert !Units.ambiguousMoney("なんえん");
        assert Units.moneyCandidate("なんねん",true).equals("何円");
        assert Units.moneyCandidate("なんえん",false).equals("何円");
        assert Units.moneyCandidate("なんねん",false)==null;
        assert Units.moneyCandidate("なんねんまえ",true)==null;
        assert Units.moneyCandidate("なんまんねん",true).equals("何万円");
        assert Units.moneyCandidate("なんせんねん",true).equals("何千円");
        assert Units.moneyCandidate("なんおくえん",false).equals("何億円");
        assert Units.rankMoney("なんねん","ではそれで\nSSDは今買おうと思うとなんねん",true,questionYears).equals(java.util.List.of("何円","何年","なんねん","なん年","何ねん"));
        assert Units.rankMoney("なんねん","SSDは今買おうと思うと",true,questionYears).get(0).equals("何円");
        assert Units.rankMoney("なんねん","SSDの値段は",true,questionYears).get(0).equals("何円");
        assert Units.rankMoney("なんねん","今買うと",true,questionYears).get(0).equals("何円");
        assert Units.rankMoney("なんねん","SSDを買ってから",true,questionYears).equals(java.util.List.of("何年","何円","なんねん","なん年","何ねん"));
        assert Units.rankMoney("なんねん","",true,questionYears).get(0).equals("何年");
        assert Units.rankMoney("なんねん","",true,questionYears).get(1).equals("何円");
        assert Units.rankMoney("なんねん","値段は\n何年",true,questionYears).get(0).equals("何年");
        assert Units.rankMoney("なんねん","SSDの値段は",false,questionYears).equals(questionYears);
        assert Units.rankMoney("なんえん","",false,questionYears).get(0).equals("何円");
        assert Units.rankMoney("なんねん","",true,java.util.List.of("何円","何年")).equals(java.util.List.of("何円","何年"));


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
        // Exercise the actual asset-stream path, cost ordering, CRLF, and no final newline.
        String sampleRows="こんぴゅた\tcomputer\t0\r\nこんぴゅた\tcomputers\t2\r\nまいくろそふと\tmicrosoft\t0";
        ReadingIndex packed=new ReadingIndex(new java.io.ByteArrayInputStream(sampleRows.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assert packed.size()==3;
        assert packed.suggestExact("コンピューター").equals(java.util.List.of("computer"));
        assert packed.suggestWeak("コンピューター").equals(java.util.List.of("computers"));
        assert packed.suggest("まいくろそふとの").equals(java.util.List.of("Microsoftの"));
        for(String q:java.util.List.of("コンピューター","まいくろそふとの","あい","パスワード!"))
            assert packed.hasReading(q)==!packed.suggest(q).isEmpty();
        assert new ReadingIndex(new java.io.ByteArrayInputStream(new byte[0])).size()==0;

        // NumberStrip: 1-tap bar only after ASCII digits (or digit + '.'/','), never double-tap replacing.
        assert NumberStrip.ITEMS.size()==12 && NumberStrip.ITEMS.get(0).equals("1") && NumberStrip.ITEMS.get(10).equals(".") && NumberStrip.ITEMS.get(11).equals(",");
        assert NumberStrip.shouldShow("1") && NumberStrip.shouldShow("00") && NumberStrip.shouldShow("100");
        assert NumberStrip.shouldShow("12.") && NumberStrip.shouldShow("1,") && NumberStrip.shouldShow("あ5");
        assert !NumberStrip.shouldShow("") && !NumberStrip.shouldShow("くわ") && !NumberStrip.shouldShow("１");
        assert !NumberStrip.shouldShow("35みり") && !NumberStrip.shouldShow("100。") && !NumberStrip.shouldShow("12..");
        assert NumberStrip.isNumericVariationChar('0') && NumberStrip.isNumericVariationChar('9') && NumberStrip.isNumericVariationChar('.') && NumberStrip.isNumericVariationChar(',');
        assert !NumberStrip.isNumericVariationChar('a') && !NumberStrip.isNumericVariationChar('。') && !NumberStrip.isNumericVariationChar(null);

        // ClipboardClassifier: offline 4-group priority rules, deduplication, protection, and sensitive exclusion.
        assert ClipboardClassifier.classify("https://github.com/Shimezii/Meltype-Android-Build",false,false)==ClipboardClassifier.SLOT_LINK_CONTACT;
        assert ClipboardClassifier.classify("user.name+tag@example.com",false,false)==ClipboardClassifier.SLOT_LINK_CONTACT;
        assert ClipboardClassifier.classify("090-1234-5678",false,false)==ClipboardClassifier.SLOT_LINK_CONTACT;
        assert ClipboardClassifier.classify("0312345678",false,false)==ClipboardClassifier.SLOT_LINK_CONTACT;
        assert ClipboardClassifier.classify("123456",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("4829",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("123-456",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("/sdcard/Download/Sumire-Lab.apk",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("adb install -r candidate.apk",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("ILCE-7M4",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("SEL2470GM2",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("550e8400-e29b-41d4-a716-446655440000",false,false)==ClipboardClassifier.SLOT_CODE_NUM;
        assert ClipboardClassifier.classify("明日の会議は10時から開始します。",false,false)==ClipboardClassifier.SLOT_TEXT_MEMO;
        assert ClipboardClassifier.classify("Offline clipboard classification works locally.",false,false)==ClipboardClassifier.SLOT_TEXT_MEMO;
        assert ClipboardClassifier.classify(null,true,false)==ClipboardClassifier.SLOT_OTHER;
        assert ClipboardClassifier.classify("!!!",false,false)==ClipboardClassifier.SLOT_OTHER;
        assert ClipboardClassifier.classify("ok",false,false)==ClipboardClassifier.SLOT_OTHER;
        assert ClipboardClassifier.classify("",false,false)==ClipboardClassifier.SLOT_OTHER;
        assert ClipboardClassifier.classify("https://example.com",false,true)==-1;
        assert ClipboardClassifier.classify("123456",false,true)==-1;
        assert ClipboardClassifier.classify(null,true,true)==-1;
        assert ClipboardClassifier.shouldAutoAssign(true,false,false,false);
        assert !ClipboardClassifier.shouldAutoAssign(false,false,false,false);
        assert !ClipboardClassifier.shouldAutoAssign(true,true,false,false);
        assert !ClipboardClassifier.shouldAutoAssign(true,false,true,false);
        assert !ClipboardClassifier.shouldAutoAssign(true,false,false,true);
        assert ClipboardClassifier.canAutoDelete(false,false);
        assert !ClipboardClassifier.canAutoDelete(true,false);
        assert !ClipboardClassifier.canAutoDelete(false,true);
        assert !ClipboardClassifier.canAutoDelete(true,true);
        assert ClipboardClassifier.findDuplicateIndex(java.util.List.of("first","second","third"),"second")==1;
        assert ClipboardClassifier.findDuplicateIndex(java.util.List.of("first","second"),"missing")==-1;

        // BottomInsetPolicy: reclaimed height + effective padding == systemBottomInset, clamped to [0..24]dp,
        // and never shrinks below tappableElement().bottom (3-button navigation bar).
        assert BottomInsetPolicy.effectivePaddingPx(120,0,8,3.0f,true)==24;
        assert BottomInsetPolicy.reclaimedHeightPx(120,0,8,3.0f,true)==96;
        assert BottomInsetPolicy.effectivePaddingPx(120,0,8,3.0f,true)+BottomInsetPolicy.reclaimedHeightPx(120,0,8,3.0f,true)==120;
        assert BottomInsetPolicy.effectivePaddingPx(126,126,8,3.0f,true)==126 && BottomInsetPolicy.reclaimedHeightPx(126,126,8,3.0f,true)==0;
        assert BottomInsetPolicy.effectivePaddingPx(120,0,0,3.0f,true)==0 && BottomInsetPolicy.reclaimedHeightPx(120,0,0,3.0f,true)==120;
        assert BottomInsetPolicy.effectivePaddingPx(120,0,99,3.0f,true)==72 && BottomInsetPolicy.reclaimedHeightPx(120,0,99,3.0f,true)==48;
        assert BottomInsetPolicy.effectivePaddingPx(120,0,8,3.0f,false)==120 && BottomInsetPolicy.reclaimedHeightPx(120,0,8,3.0f,false)==0;
        assert BottomInsetPolicy.effectivePaddingPx(12,0,8,3.0f,true)==12 && BottomInsetPolicy.reclaimedHeightPx(12,0,8,3.0f,true)==0;
        assert BottomInsetPolicy.effectivePaddingPx(0,0,8,3.0f,true)==0 && BottomInsetPolicy.reclaimedHeightPx(0,0,8,3.0f,true)==0;

        // RomajiShape: structural romaji vs non-romaji classification before dictionary lookup.
        for(String nonRomaji:new String[]{"ssd","gmail","outlook","netflix","streaming","cfexpress","github","script","check","phone","v0.14","F1.4","a@b","usb-c","my_var"}){
            assert RomajiShape.isNonRomaji(nonRomaji) : "Expected NON_ROMAJI: "+nonRomaji;
        }
        for(String validRomaji:new String[]{"emaunnto","manakana","kyouha","konnichiha","efuchi","kuwa","ai","kitte","massugu","su-pa-"}){
            assert RomajiShape.classify(validRomaji)==RomajiShape.Kind.ROMAJI : "Expected ROMAJI: "+validRomaji;
        }
        assert Words.literalCandidates("v0.14","v0.14",true).isEmpty();
        assert Words.literalCandidates("ｖ0.14","v0.14",true).contains("v0.14");
        assert Words.literalCandidates("ｆ1.4","F1.4",true).containsAll(java.util.List.of("F1.4","f1.4"));
        assert Words.literalCandidates("あ@b","a@b",true).contains("a@b");

        // Candidate assembly priority:
        // (1) NON_ROMAJI raw literals rank high even without dictionary hits.
        java.util.List<String> nonRomajiOut=RomajiShape.assemble("ｖ0.14","v0.14",java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of("v0.14"),java.util.List.of(),false,10);
        assert nonRomajiOut.equals(java.util.List.of("v0.14"));
        // (2) Valid romaji with mixed/weak hits: MixedWords outranks weak ReadingIndex (eマウント > amount), raw romaji (emaunnto) excluded.
        java.util.List<String> emauntoOut=RomajiShape.assemble("えまうんと","emaunnto",java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of("eマウント","Eマウント"),java.util.List.of("amount"),java.util.List.of("emaunnto"),java.util.List.of(),true,10);
        assert emauntoOut.equals(java.util.List.of("eマウント","Eマウント","amount")) : emauntoOut;
        assert !emauntoOut.contains("emaunnto");
        // (3) Valid romaji with NO structured hits (manakana): kept when toggle ON, omitted when toggle OFF.
        assert RomajiShape.assemble("まなかな","manakana",java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of("manakana"),java.util.List.of(),true,10).equals(java.util.List.of("manakana"));
        assert RomajiShape.assemble("まなかな","manakana",java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of(),java.util.List.of("manakana"),java.util.List.of(),false,10).isEmpty();

        // MixedWords: general Latin-prefix + Japanese/katakana AND short 1-2 char kanji/technical suffixes.
        java.util.Set<String> miniLoan = java.util.Set.of("まうんと","どらいぶ","しゃつ","すぽーつ","あめりか");
        assert MixedWords.suggest("えまうんと","emaunto",java.util.List.of("えまうんと"),miniLoan::contains).containsAll(java.util.List.of("eマウント","Eマウント"));
        assert MixedWords.suggest("いーまうんと","i-maunto",java.util.List.of("イーマウント"),miniLoan::contains).contains("eマウント");
        assert MixedWords.suggest("しーどらいぶ","si-doraibu",java.util.List.of("シードライブ"),miniLoan::contains).contains("Cドライブ");
        assert MixedWords.suggest("ｃどらいぶ","cdoraibu",java.util.List.of("ｃどらいぶ"),miniLoan::contains).contains("Cドライブ");
        assert MixedWords.suggest("てぃーしゃつ","thi-shatsu",java.util.List.of("ティーシャツ"),miniLoan::contains).contains("Tシャツ");
        assert MixedWords.suggest("ｔしゃつ","tshatsu",java.util.List.of("ｔしゃつ"),miniLoan::contains).contains("Tシャツ");
        assert MixedWords.suggest("いーすぽーつ","i-supo-tsu",java.util.List.of("イースポーツ"),miniLoan::contains).contains("eスポーツ");
        // Short kanji/technical suffixes (F値/f値, B型, X線, Y軸, P値/p値, direct ASCII fち, baseCandidates kanji extraction).
        assert MixedWords.suggest("えふち","efuchi",java.util.List.of("絵淵"),miniLoan::contains).containsAll(java.util.List.of("F値","f値"));
        assert MixedWords.suggest("ｆち","fchi",java.util.List.of("ｆち"),miniLoan::contains).containsAll(java.util.List.of("F値","f値"));
        assert MixedWords.suggest("びーがた","bi-gata",java.util.List.of("B型"),miniLoan::contains).contains("B型");
        assert MixedWords.suggest("えっくすせん","ekkususen",java.util.List.of("エックス線"),miniLoan::contains).contains("X線");
        assert MixedWords.suggest("わいじく","waijiku",java.util.List.of("Y軸"),miniLoan::contains).containsAll(java.util.List.of("Y軸","y軸"));
        assert MixedWords.suggest("ぴーち","pi-chi",java.util.List.of("ピーチ"),miniLoan::contains).containsAll(java.util.List.of("P値","p値"));
        assert MixedWords.suggest("えーかん","e-kan",java.util.List.of("エー館"),miniLoan::contains).contains("A館");
        // False-positive guards on ordinary Japanese words and particles.
        assert MixedWords.suggest("えいが","eiga",java.util.List.of("映画"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("えいがかん","eigakan",java.util.List.of("映画館"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("えきまえ","ekimae",java.util.List.of("駅前"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("えんぴつ","enpitsu",java.util.List.of("鉛筆"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("あめりか","amerika",java.util.List.of("アメリカ"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("あい","ai",java.util.List.of("愛"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("えふの","efuno",java.util.List.of("えふの"),miniLoan::contains).isEmpty();
        assert MixedWords.suggest("しーを","si-wo",java.util.List.of("しーを"),miniLoan::contains).isEmpty();

        // 0.17.0 / 0.18.0: NumberStrip defaults to OFF, BottomInsetPolicy protects 5-row height (34dp/row = 170dp),
        // and LabSettingsMigration writes real upstream QWERTY/Romaji keys + recovers stranded 0.17.0 keys.
        assert !NumberStrip.DEFAULT_ENABLED;
        assert BottomInsetPolicy.minKeyboardHeightPx(false, 2.625f) == Math.round(4 * 34 * 2.625f);
        assert BottomInsetPolicy.minKeyboardHeightPx(true, 2.625f) == Math.round(5 * 34 * 2.625f);
        assert BottomInsetPolicy.effectiveKeyboardHeightPx(300, 0, true, 2.625f) == BottomInsetPolicy.minKeyboardHeightPx(true, 2.625f);
        assert BottomInsetPolicy.effectiveKeyboardHeightPx(700, 42, true, 2.625f) == 742;
        java.util.Map<String, Object> labMap = new java.util.HashMap<>();
        java.util.Map<String, Object> upMap = new java.util.HashMap<>();
        labMap.put("size", true);
        labMap.put("height", 310);
        labMap.put("width", 92);
        labMap.put("codes", "めあ=me@example.com");
        assert LabSettingsMigration.migrate(LabSettingsMigration.mapStore(labMap), LabSettingsMigration.mapStore(upMap));
        assert Integer.valueOf(310).equals(upMap.get(LabSettingsMigration.KEY_QWERTY_HEIGHT));
        assert Integer.valueOf(310).equals(upMap.get(LabSettingsMigration.KEY_ROMAJI_PORTRAIT_HEIGHT));
        assert Integer.valueOf(92).equals(upMap.get(LabSettingsMigration.KEY_QWERTY_WIDTH));
        assert Integer.valueOf(92).equals(upMap.get(LabSettingsMigration.KEY_ROMAJI_PORTRAIT_WIDTH));
        assert Boolean.FALSE.equals(labMap.get("size"));
        assert Boolean.TRUE.equals(labMap.get(LabSettingsMigration.MIGRATED_KEY));
        assert Boolean.TRUE.equals(labMap.get(LabSettingsMigration.MIGRATED_V18_KEY));
        assert "めあ=me@example.com".equals(labMap.get("codes"));
        // Idempotent on second run.
        upMap.put(LabSettingsMigration.KEY_QWERTY_HEIGHT, 260);
        assert !LabSettingsMigration.migrate(LabSettingsMigration.mapStore(labMap), LabSettingsMigration.mapStore(upMap));
        assert Integer.valueOf(260).equals(upMap.get(LabSettingsMigration.KEY_QWERTY_HEIGHT));
        // 0.18.0 recovery from stranded 0.17.0 keys ("keyboard_height"/"keyboard_width").
        java.util.Map<String, Object> lab17 = new java.util.HashMap<>();
        java.util.Map<String, Object> up17 = new java.util.HashMap<>();
        lab17.put(LabSettingsMigration.MIGRATED_KEY, true);
        up17.put("keyboard_height", 295);
        up17.put("keyboard_width", 88);
        assert LabSettingsMigration.migrate(LabSettingsMigration.mapStore(lab17), LabSettingsMigration.mapStore(up17));
        assert Integer.valueOf(295).equals(up17.get(LabSettingsMigration.KEY_QWERTY_HEIGHT));
        assert Integer.valueOf(295).equals(up17.get(LabSettingsMigration.KEY_ROMAJI_PORTRAIT_HEIGHT));
        assert Integer.valueOf(88).equals(up17.get(LabSettingsMigration.KEY_QWERTY_WIDTH));
        assert Integer.valueOf(88).equals(up17.get(LabSettingsMigration.KEY_ROMAJI_PORTRAIT_WIDTH));

        // 0.20.0: Clipboard "すべて" (All) tab orders pinned newest-first then normal newest-first with no genre headers.
        java.util.List<ClipboardClassifier.AllTabItem> allOrdered = ClipboardClassifier.orderAllTab(java.util.List.of(
            new ClipboardClassifier.AllTabItem(1, false, 100L, ClipboardClassifier.SLOT_LINK_CONTACT),
            new ClipboardClassifier.AllTabItem(2, true,  200L, ClipboardClassifier.SLOT_TEXT_MEMO),
            new ClipboardClassifier.AllTabItem(3, false, 400L, ClipboardClassifier.SLOT_OTHER),
            new ClipboardClassifier.AllTabItem(4, true,  350L, ClipboardClassifier.SLOT_CODE_NUM),
            new ClipboardClassifier.AllTabItem(5, false, 300L, ClipboardClassifier.SLOT_CODE_NUM)
        ));
        assert allOrdered.size()==5;
        assert allOrdered.get(0).id==4 && allOrdered.get(1).id==2 : "Pinned items must be first in newest-first order";
        assert allOrdered.get(2).id==3 && allOrdered.get(3).id==5 && allOrdered.get(4).id==1 : "Normal items must follow in newest-first order regardless of slot";

        // 0.20.0: Japanese #1 protection against forced AI* split and weak ReadingIndex candidates.
        assert !CandidateGuard.isForcedAiSplit("AI", "あい");
        assert !CandidateGuard.isForcedAiSplit("AIが", "あいが");
        assert CandidateGuard.isForcedAiSplit("AI痕", "あいこん");
        assert CandidateGuard.isForcedAiSplit("AI根が", "あいこんが");
        assert CandidateGuard.isForcedAiSplit("AIコンが", "あいこんが");
        assert MixedWords.suggest("あいこん", "aikonn", java.util.List.of("アイコン"), s -> s.equals("いこん")).isEmpty() : "Must not emit Aイコン";

        // (a) あい -> AI remains in upper candidates right after Japanese #1.
        java.util.List<String> aiOrder = CandidateGuard.mergeOrder(
            "あい", "ai",
            java.util.List.of("愛", "相", "あい"),
            java.util.List.of("AI", "ai"),
            java.util.List.of()
        );
        assert aiOrder.get(0).equals("愛") && aiOrder.indexOf("AI") == 1 : aiOrder;

        // (b) あいこん -> アイコン is #1, strictly ahead of AI痕 / AI根 / ikon / eichen / eichorn / icahn / Aアイコン.
        java.util.List<String> aikonOrder = CandidateGuard.mergeOrder(
            "あいこん", "aikonn",
            java.util.List.of("AI根", "AI痕", "AIコン", "アイコン", "愛婚", "あいこん"),
            java.util.List.of("icon"),
            java.util.List.of("ikon", "eichen", "eichorn", "icahn")
        );
        assert aikonOrder.get(0).equals("アイコン") : aikonOrder;
        for (String lower : new String[]{"AI根", "AI痕", "AIコン", "ikon", "eichen", "eichorn", "icahn"}) {
            assert aikonOrder.indexOf("アイコン") < aikonOrder.indexOf(lower) : lower + " in " + aikonOrder;
        }
        // Colored Lab candidates in upper band are capped (weak matches pushed behind normal Japanese).
        assert aikonOrder.indexOf("愛婚") < aikonOrder.indexOf("ikon") : aikonOrder;
        assert aikonOrder.indexOf("あいこん") < aikonOrder.indexOf("eichen") : aikonOrder;

        // (c) あいこんが -> アイコンが is #1, strictly ahead of AI痕が / AI根が / AIコンが / AI婚が / AIコンガ / AI紺が.
        java.util.List<String> aikongaOrder = CandidateGuard.mergeOrder(
            "あいこんが", "aikonga",
            java.util.List.of("AI痕が", "AI根が", "AIコンが", "AI婚が", "AIコンガ", "AI紺が", "アイコンが", "あいこんが"),
            java.util.List.of(),
            java.util.List.of()
        );
        assert aikongaOrder.get(0).equals("アイコンが") : aikongaOrder;
        for (String lower : new String[]{"AI痕が", "AI根が", "AIコンが", "AI婚が", "AIコンガ", "AI紺が"}) {
            assert aikongaOrder.indexOf("アイコンが") < aikongaOrder.indexOf(lower) : lower + " in " + aikongaOrder;
        }

        // 0.21.0: natural kana, word-boundary learning, technical terms and prompt templates.
        for(String reading:java.util.List.of("などの","こうして","できる","とりあえず","あり")) {
            java.util.List<String> order=CandidateGuard.mergeOrder(reading,"",java.util.List.of("等の","カナ"),java.util.List.of("Ali"),java.util.List.of());
            assert order.get(0).equals(reading) : order;
        }
        java.util.List<String> rawProtected=CandidateGuard.mergeOrder("かんじ","kanji",java.util.List.of("漢字","感じ","幹事","監事","莞爾"),java.util.List.of(),java.util.List.of());
        assert rawProtected.indexOf("かんじ")==1 : rawProtected;
        assert Words.suggest("あんちぐらびてぃ","", "",true,false,false).contains("Antigravity");
        assert Words.suggest("あり","ari", "",true,false,false).contains("Ali");
        assert Words.suggest("あんちぐらびてぃー","", "",true,false,false).contains("Antigravity");
        StringBuilder many=new StringBuilder();
        for(int i=0;i<Words.MAX_SHORTCUTS;i++)many.append("shortcut").append(i).append("=value").append(i).append("\n");
        assert Words.suggest("shortcut9999","",""+many,false,false,false).contains("value9999");
        AdaptiveLexicon terms=new AdaptiveLexicon();
        terms.learn("かんじで","kanjide","漢字で","");
        assert terms.suggest("かん","kan","",false).contains("漢字");
        assert !terms.suggest("かん","kan","",false).contains("漢字で");
        assert java.util.Arrays.equals(AdaptiveLexicon.learningUnit("よんで","読んで"),new String[]{"よんで","読んで"});
        assert java.util.Arrays.equals(AdaptiveLexicon.learningUnit("れんずを","レンズを"),new String[]{"れんず","レンズ"});
        assert PromptTemplates.build(1,"修正","Android","既存設定維持").contains("テスト結果");
        assert PromptTemplates.build(0,"","", "").isEmpty();

        if(args.length>0){
            ReadingIndex indexFull;
            try(var stream=java.nio.file.Files.newInputStream(java.nio.file.Path.of(args[0]))){
                indexFull=new ReadingIndex(stream);
            }
            assert indexFull.size()>100000;
            String[] trials={
                "まいくろそふと Microsoft","こんぴゅーたー computer","ふぉとしょっぷ Photoshop",
                "あうとるっく Outlook","ねっとふりっくす Netflix","きーぼーど keyboard",
                "ぶらうざー browser","まいくろふぉん microphone","すとりーみんぐ streaming",
                "いんたーねっと internet","そふとうぇあ software","ばってりー battery",
                "あだぷたー adapter","げーみんぐ gaming","すぴーかー speaker","ぶるーとぅーす Bluetooth",
                "いんたーふぇーす interface","へっどふぉん headphone","あっぷる apple","くらうど cloud",
                "かめら camera","れんず lens","まいくろそふとの Microsoftの",
                "めっせーじ message","すとれーじ storage","もにたー monitor","らいせんす license",
                "かーそる cursor","めもりー memory","ぱっけーじ package","しすてむ system",
                "うぃじぇっと widget","かーねる kernel","そけっと socket","てんそる tensor",
                "すいっち switch","れぽーと report","れこーど record","らいせんすの licenseの"
            };
            long start=System.nanoTime();
            for(String trial:trials){
                String[] parts=trial.split(" ");
                assert indexFull.suggest(parts[0]).stream().anyMatch(w->w.equalsIgnoreCase(parts[1])) : trial+" "+indexFull.suggest(parts[0]);
            }
            // Verify cost-tiered ranking: えまうんと -> eマウント/Eマウント strictly before weak-vowel amount, emaunnto omitted.
            java.util.List<String> exactE=indexFull.suggestExact("えまうんと");
            java.util.List<String> weakE=indexFull.suggestWeak("えまうんと");
            java.util.List<String> mixedE=MixedWords.suggest("えまうんと","emaunnto",java.util.List.of("えまうんと"),indexFull::hasReading);
            java.util.List<String> rankedE=RomajiShape.assemble("えまうんと","emaunnto",java.util.List.of(),java.util.List.of(),exactE,mixedE,weakE,java.util.List.of("emaunnto"),java.util.List.of(),true,10);
            assert rankedE.indexOf("eマウント")>=0 && rankedE.indexOf("eマウント")<rankedE.indexOf("amount") : rankedE;
            assert !rankedE.contains("emaunnto") : rankedE;
            // Verify MixedWords against the real phonetic index.
            assert MixedWords.suggest("しーどらいぶ","si-doraibu",java.util.List.of("シードライブ"),indexFull::hasReading).contains("Cドライブ");
            assert MixedWords.suggest("てぃーしゃつ","thi-shatsu",java.util.List.of("ティーシャツ"),indexFull::hasReading).contains("Tシャツ");
            assert MixedWords.suggest("えふち","efuchi",java.util.List.of("絵淵"),indexFull::hasReading).containsAll(java.util.List.of("F値","f値"));
            assert MixedWords.suggest("えいが","eiga",java.util.List.of("映画"),indexFull::hasReading).isEmpty();
            assert MixedWords.suggest("えきまえ","ekimae",java.util.List.of("駅前"),indexFull::hasReading).isEmpty();
            System.out.println("PASS phonetic dictionary: "+trials.length+" examples, "+indexFull.size()+" rows, "+(System.nanoTime()-start)/1000000.0+" ms total");
        }
        System.out.println("Live, suggestion, romaji shape, number strip, mixed word, clipboard, and local prediction checks passed");
    }
}
