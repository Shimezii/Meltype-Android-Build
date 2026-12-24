// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Build
import android.text.InputFilter
import android.view.View
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.view.inputmethod.InputMethodManager
import android.widget.*
import com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity

/** Settings pages share the original preference keys; navigation never resets user data. */
class LabActivity: Activity() {
    private val prefs by lazy { getSharedPreferences("lab01",MODE_PRIVATE) }
    private val upstream by lazy { androidx.preference.PreferenceManager.getDefaultSharedPreferences(this) }
    private lateinit var column:LinearLayout
    private var screen="home"
    private var pageBack:OnBackInvokedCallback?=null
    private var pendingCodes:EditText?=null
    private val dark get()=(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES
    private val ink get()=if(dark)Color.rgb(231,235,241) else Color.rgb(28,39,52)
    private val muted get()=if(dark)Color.rgb(173,185,201) else Color.rgb(85,101,118)
    private val surface get()=if(dark)Color.rgb(39,47,59) else Color.WHITE
    private val background get()=if(dark)Color.rgb(23,29,38) else Color.rgb(241,244,249)
    private val accent get()=if(dark)Color.rgb(150,194,255) else Color.rgb(36,88,150)
    private fun dp(i:Int)=(resources.displayMetrics.density*i).toInt()
    private fun rounded(color:Int,radius:Int=14)=GradientDrawable().apply{
        setColor(color);cornerRadius=dp(radius).toFloat()
    }
    private fun label(s:String,size:Float=15f)=TextView(this).also {
        it.text=s; it.textSize=size; it.setTextColor(ink)
        it.setPadding(0,dp(10),0,dp(6)); column.addView(it)
    }
    private fun hint(s:String)=label(s,13f).apply{setTextColor(muted)}
    private fun section(s:String)=label(s,18f).apply{setTypeface(null,Typeface.BOLD)}
    private fun toggle(id:String,title:String,default:Boolean) {
        column.addView(Switch(this).apply {
            text=title; textSize=16f; minHeight=dp(50)
            setTextColor(ink)
            isChecked=prefs.getBoolean(id,default)
            setOnCheckedChangeListener { _,v -> prefs.edit().putBoolean(id,v).apply() }
        })
    }
    private fun button(title:String, action:()->Unit){
        column.addView(Button(this).apply { text=title; isAllCaps=false; minHeight=dp(48); setOnClickListener { action() } })
    }
    private fun confirm(message:String,action:()->Unit){
        AlertDialog.Builder(this).setMessage(message).setNegativeButton("キャンセル",null)
            .setPositiveButton("消去"){_,_->action()}.show()
    }
    private fun slider(key:String,title:String,lo:Int,hi:Int,initial:Int,store:SharedPreferences=prefs) {
        val caption=label(title)
        val bar=SeekBar(this)
        bar.max=hi-lo
        bar.progress=store.getInt(key,initial).coerceIn(lo,hi)-lo
        caption.text=title+"  "+(bar.progress+lo)
        bar.contentDescription=title
        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b:SeekBar,v:Int,user:Boolean){
                caption.text=title+"  "+(v+lo)
                if(user)store.edit().putInt(key,v+lo).apply()
            }
            override fun onStartTrackingTouch(b:SeekBar){}
            override fun onStopTrackingTouch(b:SeekBar){}
        })
        column.addView(bar)
    }
    private fun testField(){
        column.addView(EditText(this).apply {
            hint="ここで入力を試す"
            isSaveEnabled=false
            contentDescription="Lab input"
        })
    }
    private val titles=linkedMapOf("home" to "設定","ai" to "AI・日英判定","conversion" to "変換・入力補助",
        "learning" to "個人学習","dictionary" to "短縮入力","clipboard" to "クリップボード","layout" to "キー配列・外観","statistics" to "入力統計")
    private fun openUpstream(){startActivity(Intent(this,MainActivity::class.java))}
    private fun card(title:String,description:String,action:()->Unit){
        val row=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL; gravity=android.view.Gravity.CENTER_VERTICAL
            background=rounded(surface);isClickable=true;isFocusable=true
            setPadding(dp(16),dp(13),dp(16),dp(13))
            setOnClickListener{action()}
        }
        val words=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        words.addView(TextView(this).apply{text=title;textSize=17f;setTextColor(ink);setTypeface(null,Typeface.BOLD)})
        words.addView(TextView(this).apply{text=description;textSize=13f;setTextColor(muted);setPadding(0,dp(4),0,0)})
        row.addView(words,LinearLayout.LayoutParams(0,-2,1f))
        row.addView(TextView(this).apply{text="›";textSize=26f;setTextColor(accent);setPadding(dp(12),0,0,0)})
        column.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(8)})
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        setTheme(if(dark)android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE)
        window.statusBarColor=background
        window.navigationBarColor=background
        if(Build.VERSION.SDK_INT>=30){
            window.setDecorFitsSystemWindows(false)
        }else if(Build.VERSION.SDK_INT>=26)window.decorView.systemUiVisibility=if(dark)0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        render(savedInstanceState?.getString("screen")?.takeIf { titles.containsKey(it) } ?: "home")
    }
    // PhoneWindow may still have a null DecorView during onCreate.
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        if(Build.VERSION.SDK_INT>=30){
            val mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.decorView.windowInsetsController?.setSystemBarsAppearance(if(dark)0 else mask,mask)
        }
    }
    override fun onSaveInstanceState(outState:Bundle){
        outState.putString("screen",screen)
        super.onSaveInstanceState(outState)
    }
    @Deprecated("Back navigation")
    override fun onBackPressed(){
        if(screen=="home")super.onBackPressed() else go("home")
    }
    // Android 13+ delivers predictive/system back through this callback, not onBackPressed.
    // On the home page the system handles Back normally (including returning to the previous app).
    private fun updatePageBack(){
        if(Build.VERSION.SDK_INT>=33){
            pageBack?.let{onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)}
            pageBack=null
            if(screen!="home"){
                val callback=OnBackInvokedCallback{go("home")}
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT,callback)
                pageBack=callback
            }
        }
    }
    override fun onDestroy(){
        if(Build.VERSION.SDK_INT>=33)pageBack?.let{onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)}
        pageBack=null
        super.onDestroy()
    }
    private fun go(next:String){
        val unsaved=pendingCodes?.text?.toString()?.let { it!=prefs.getString("codes","") } ?: false
        if(unsaved)AlertDialog.Builder(this).setMessage("保存していない短縮入力があります。破棄しますか？")
            .setNegativeButton("編集を続ける",null).setPositiveButton("破棄"){_,_->render(next)}.show()
        else render(next)
    }
    private fun render(next:String){
        currentFocus?.let { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0) }
        pendingCodes=null
        screen=next
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(this@LabActivity.background);isFocusableInTouchMode=true}
        val header=LinearLayout(this).apply{
            orientation=LinearLayout.HORIZONTAL;gravity=android.view.Gravity.CENTER_VERTICAL
            setPadding(dp(16),dp(8),dp(16),dp(8))
        }
        if(next!="home")header.addView(Button(this).apply{text="‹";contentDescription="設定へ戻る";isAllCaps=false
            setOnClickListener{go("home")}},LinearLayout.LayoutParams(dp(48),dp(48)))
        header.addView(TextView(this).apply{
            text=titles[next];textSize=24f;setTextColor(ink);setTypeface(null,Typeface.BOLD);setPadding(dp(8),0,0,0)
        },LinearLayout.LayoutParams(0,dp(52),1f).apply{gravity=android.view.Gravity.CENTER_VERTICAL})
        root.addView(header)
        column=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(40))}
        root.addView(ScrollView(this).apply{isFillViewport=true;addView(column)},LinearLayout.LayoutParams(-1,0,1f))
        // Apply insets once to the outer container; keep the header and scroll body inside safe bounds.
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener { view,insets ->
                val safe=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                val ime=insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(safe.left,safe.top,safe.right,maxOf(safe.bottom,ime.bottom))
                insets
            }
        }
        setContentView(root)
        if(Build.VERSION.SDK_INT>=30)root.requestApplyInsets()
        updatePageBack()
        root.requestFocus()
        when(next){
            "ai"->aiPage()
            "conversion"->conversionPage()
            "learning"->learningPage()
            "dictionary"->dictionaryPage()
            "clipboard"->clipboardPage()
            "layout"->layoutPage()
            "statistics"->statisticsPage()
            else->homePage()
        }
    }
    private fun homePage(){
        label("Sumire Lab 0.16.0",16f).apply{setTextColor(accent)}
        card("AI・日英判定","Meltype Core、Nazuna / Zenz、推論速度"){go("ai")}
        card("変換・入力補助","英語候補、誤入力補正、数字長押し・候補色分け"){go("conversion")}
        card("個人学習","予測の学習、タップ位置の補正、学習データ"){go("learning")}
        card("短縮入力","メールアドレス、定型文、読みの登録"){go("dictionary")}
        card("クリップボード","自動整理・ピン留め・グループ名"){go("clipboard")}
        card("キー配列・外観","サイズ、スミレ本体の配列・テーマ"){go("layout")}
        card("入力統計","打鍵数、全キーの使用頻度、処理速度"){go("statistics")}
        section("その他")
        card("詳細設定","スミレ本体のすべての設定・クリップボード",::openUpstream)
        button("入力方法を切り替える"){
            getSystemService(InputMethodManager::class.java).showInputMethodPicker()
        }
        testField()
        hint("設定反映にはキーボードの切り替えが必要な場合があります。")
    }
    private fun aiPage(){
        toggle("enabled","Lab 拡張を使う",true)
        toggle("core","Meltype Core（日英自動判定）",false)
        toggle("realtime","日英の判定を入力欄に反映",true)
        hint("Coreがオンの場合、未確定の日本語と英語を判定。反映をオフにすると候補のみになります。")
        section("ローカルAI")
        val nazuna="enable_joint_ime_reranker_preference"
        val zenz="enable_ai_conversion_zenz_preference"
        val rerank="enable_zenz_rerank_preference"
        val aiGroup=RadioGroup(this)
        val modes=listOf("Nazuna（標準のAI順位補正）","Zenz（AI変換候補を追加）","Zenz（AI候補順位補正）","AI補助を使わない")
        for(name in modes)aiGroup.addView(RadioButton(this).apply { id=View.generateViewId();text=name })
        val activeMode=when{
            upstream.getBoolean(nazuna,true)->0
            upstream.getBoolean(zenz,false)&&upstream.getBoolean(rerank,false)->2
            upstream.getBoolean(zenz,false)->1
            else->3
        }
        aiGroup.check(aiGroup.getChildAt(activeMode).id)
        aiGroup.setOnCheckedChangeListener { _,id ->
            val index=(0 until aiGroup.childCount).firstOrNull{aiGroup.getChildAt(it).id==id} ?: 3
            upstream.edit().putBoolean(nazuna,index==0).putBoolean(zenz,index in 1..2)
                .putBoolean(rerank,index==2).apply()
        }
        column.addView(aiGroup)
        hint("AI方式は排他的です。設定は選択したときだけ変更します。")
        section("文脈")
        slider("zenzLeftContext","Zenzの直前文脈（文字）",8,64,32)
        hint("入力中の読みを除く直前の文脈を端末内で参照します。長くすると推論が重くなる場合があります。Nazunaは従来から最大64文字を参照します。")
        section("推論速度")
        slider("zenz_debounce_time_preference","Zenzの待ち時間（ms）",0,1024,300,upstream)
        hint("0msは待機なし。推論自体の処理時間は残ります。反映には入力方法の切り替えが必要です。")
        button("AI・モデルの詳細設定",::openUpstream)
        testField()
    }
    private fun conversionPage(){
        toggle("candidateInk","候補を文字種別に色分け",true)
        hint("青：英字　紫：日英混在　オレンジ：読み訂正。日本語と選択中の候補は従来色。")
        hint("先頭は通常スミレの候補です。学習した候補は、選択回数に応じて上位になります。")
        toggle("autoLatin","SSD などを入力中に英字で表示",true)
        hint("登録済みの用語は自動で英字に戻します。確定前に削除できます。")
        toggle("mel","Meltype の判定辞書から英字を提案",true)
        toggle("dict","英語読み・単位・短縮候補",true)
        toggle("typo","登録語のタイプミス補正",true)
        toggle("englishPredict","英単語の入力途中から補完",true)
        toggle("englishTypos","英単語辞書で打ち間違い候補を出す",true)
        toggle("rawRomajiLiteral","生打鍵のローマ字候補を表示",true)
        hint("辞書や混在語に一致しない場合のみ末尾に表示します。ローマ字として不成立な英字・記号列は常時表示します。")
        section("数字・記号入力")
        slider("longPressMs","QWERTY長押し時間（ms）",120,400,200)
        toggle("numStrip","数字入力後に1タップ数字列を表示",true)
        hint("Q〜P長押しで1〜0、。長押しで.、、長押しで,を入力します。半角数字の直後だけ候補バーに1〜0・.・,を一時表示します。")
        val status=label("Meltype の状態を確認中")
        if(prefs.getBoolean("enabled",true)&&(prefs.getBoolean("mel",true)||prefs.getBoolean("dict",true))) Detector.start(this)
        fun updateStatus(attempt:Int) {
            status.text="Meltype 辞書  "+when(Detector.state()){
                2 -> "準備完了"
                1 -> "読み込み中"
                -1 -> "読み込み失敗。スミレのみで動作"
                else -> "未起動"
            }
            status.text=status.text.toString()+"\n英語発音辞書  "+when(Detector.readingState()){
                2 -> "準備完了"
                1 -> "読み込み中"
                -1 -> "読み込み失敗（通常入力は継続）"
                else -> "未起動"
            }
            if(attempt<20 && (Detector.state()==1 || Detector.readingState()==1) && status.isAttachedToWindow)status.postDelayed({updateStatus(attempt+1)},500)
        }
        updateStatus(0)
    }
    private fun learningPage(){
        toggle("personalRank","選んだ候補を学習して順位を改善",true)
        hint("スミレの学習設定に連動します。端末内に候補の照合用ハッシュと回数を保存します。パスワード欄・学習無効時は使いません。")
        toggle("adaptive","端末内の学習から候補を生成",true)
        hint("明示的に選んだ候補と読みを最大256組、端末内に暗号化保存。短い読み・誤打・直前の候補から提案します。順位学習とスミレの学習設定に連動します。")
        button("候補の順位・予測学習を消去"){ confirm("候補の順位・予測学習を消去しますか？"){
            LocalPrediction.clear(this)
            getSharedPreferences("lab_rank",MODE_PRIVATE).edit().clear().apply()
            Toast.makeText(this,"順位・予測学習を消去しました",Toast.LENGTH_SHORT).show()
        } }
        toggle("learn","タップ位置を学習して境界を補正",false)
        hint("同じキーを12回以上タップすると補正を開始します。移動量はキー幅・高さの10%までです。")
    }
    private fun clipboardPage(){
        val groups=ClipboardGroups(this)
        toggle("clipAutoOrganize","クリップボードを自動整理",true)
        hint("新規コピーを端末内で4グループ（リンク・連絡先／コード・数字・型番／文章・メモ／その他）へ自動分類し、重複コピーは先頭へ移動します。手動分類・ピン留め・機密項目は保護されます。")
        hint("フローティングクリップボードの項目を長押しし、グループへ分類します。分類した項目はピン留めされます。")
        hint("クリップボードの履歴・画像・貼り付けはスミレ本体の機能をそのまま使います。")
        section("グループ名")
        val editors=(0 until ClipboardGroups.COUNT).map{slot->
            label("グループ "+(slot+1))
            EditText(this).apply{
                setText(groups.name(slot));setSingleLine(true)
                filters=arrayOf(InputFilter.LengthFilter(24))
                imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                column.addView(this)
            }
        }
        button("グループ名を保存"){
            editors.forEachIndexed{slot,edit->groups.rename(slot,edit.text.toString());edit.setText(groups.name(slot))}
            Toast.makeText(this,"保存しました",Toast.LENGTH_SHORT).show()
        }
        button("クリップボード・ショートカットの詳細設定",::openUpstream)
    }
    private fun dictionaryPage(){
        hint("1行に「よみ=候補」を1組、最大100組。メールも登録できます。端末内に平文で保存されます。パスワードは登録しないでください。")
        val codes=EditText(this).apply {
            minLines=3
            hint="めあ=me@example.com\nよろ=よろしくお願いします"
            setText(prefs.getString("codes",""))
            filters=arrayOf(InputFilter.LengthFilter(6000))
            isSaveEnabled=false
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions=android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        column.addView(codes)
        pendingCodes=codes
        button("短縮入力を保存"){
            val rows=codes.text.lines().filter { it.isNotBlank() }
            if(rows.size>100 || rows.any{!it.contains('=')||it.substringBefore('=').trim().length !in 1..48 || it.substringAfter('=').trim().length !in 1..240}){
                codes.error="1行ずつ よみ=候補 の形式で入力してください"
            }else{
                prefs.edit().putString("codes",rows.joinToString("\n")).apply()
                codes.setText(prefs.getString("codes",""))
                Toast.makeText(this,"保存しました",Toast.LENGTH_SHORT).show()
            }
        }
    }
    private fun layoutPage(){
        toggle("compactBottom","下部余白を詰めてキーを拡大",true)
        slider("bottomGapDp","下部余白（dp）",0,24,8)
        hint("システムジェスチャーと干渉しない範囲で下端余白を削減し、その分をキー行の高さに配分します。暴発する場合は数値を上げてください。")
        toggle("size","サイズを上書き",false)
        slider("height","高さ（dp）",200,380,280)
        slider("width","横幅（%）",75,100,100)
        button("スミレ本体の配列・外観設定",::openUpstream)
    }
    private fun statisticsPage(){
        toggle("stats","打鍵数とキー別の回数を記録",false)
        hint("学習・統計は端末内だけで処理します。キーごとの頻度や平均位置から入力傾向が分かる場合があります。")
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        var showAll=false
        val showButton=Button(this)
        column.addView(panel)
        fun refresh(){
            panel.removeAllViews()
            val layers=KeyUsage.LAYERS
            val keys=KeyUsage.KEYS
            val totals=keys.associateWith { key -> layers.sumOf { layer ->
                prefs.getLong(KeyUsage.preferenceKey(layer,"QWERTYKey"+key),0L)
            } }
            val all=totals.values.sum()
            panel.addView(TextView(this).apply {
                text="0.10からのQWERTY全キー接触回数：$all 回\n長押し・連打は接触ごとに1回。英字・数字・記号の物理キー位置を集計。学習禁止欄は除外。以前の打鍵統計は下に残ります。"
            })
            val ranked=keys.sortedByDescending { totals[it] ?: 0L }
            showButton.text=if(showAll)"上位10キーだけ表示" else "すべてのキーを表示（${keys.size}）"
            (showButton.parent as? android.view.ViewGroup)?.removeView(showButton)
            panel.addView(showButton)
            for(key in if(showAll)ranked else ranked.take(10)){
                val count=totals[key] ?: 0L
                val details=layers.mapNotNull { layer ->
                    val v=prefs.getLong(KeyUsage.preferenceKey(layer,"QWERTYKey"+key),0L)
                    if(v==0L)null else KeyUsage.layerLabel(layer)+" "+v
                }.joinToString(" / ")
                val percent=if(all>0)100.0*count/all else 0.0
                panel.addView(TextView(this).apply {
                    text=String.format(java.util.Locale.JAPAN,"%s：%d 回（%.1f%%）",KeyUsage.label(key),count,percent)+
                        if(details.isEmpty())"" else "  [$details]"
                    textSize=13f
                })
            }
            panel.addView(TextView(this).apply {text="従来の打鍵・削除統計";textSize=16f})
            val n=prefs.getInt("strokes",0)
            val d=prefs.getInt("deletes",0)
            val ms=prefs.getLong("active",0L)
            panel.addView(TextView(this).apply{
                text="打鍵 $n   削除 $d   削除率 "+(100L*d/maxOf(1,n+d))+"%\n連続入力中の概算 "+(if(ms>1000) (60000L*n/ms).toString() else "—")+" 打鍵/分"
            })
            panel.addView(TextView(this).apply { text="端末学習："+LocalPrediction.status+"\n"+LabMetrics.summary() })
            val peak=('a'..'z').maxOf{prefs.getInt("heat$it",0)}.coerceAtLeast(1)
            for(row in listOf("qwertyuiop","asdfghjkl","zxcvbnm")){
                val line=LinearLayout(this)
                for(c in row){
                    val v=prefs.getInt("heat$c",0)
                    line.addView(TextView(this).apply{
                        text="$c\n$v"; gravity=17; textSize=12f
                        setBackgroundColor(Color.argb(20+(150L*v/peak).toInt(),50,150,210))
                        setTextColor(ink)
                    },LinearLayout.LayoutParams(0,dp(46),1f))
                }
                panel.addView(line)
            }
        }
        showButton.setOnClickListener { showAll=!showAll; refresh() }
        refresh()
        button("統計を更新"){refresh()}
        button("タップ学習と統計を消去"){ confirm("タップ位置の学習と打鍵統計を消去しますか？"){
            val edit=prefs.edit()
            prefs.all.keys.filter{it.startsWith("press.v1.")||it.startsWith("heat")||it.matches(Regex("k[0-9][a-z][xy]?"))||it in listOf("active","strokes","deletes")}.forEach{edit.remove(it)}
            edit.apply(); LabMetrics.clear(); refresh()
        } }
    }
}
