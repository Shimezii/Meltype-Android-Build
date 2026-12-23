// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputFilter
import android.view.View
import android.view.WindowManager
import android.widget.*
import com.kazumaproject.markdownhelperkeyboard.setting_activity.MainActivity

class LabActivity: Activity() {
    private val prefs by lazy { getSharedPreferences("lab01",MODE_PRIVATE) }
    private lateinit var column:LinearLayout
    private fun dp(i:Int)=(resources.displayMetrics.density*i).toInt()
    private fun label(s:String,size:Float=15f)=TextView(this).also {
        it.text=s; it.textSize=size; it.setTextColor(Color.rgb(31,45,69))
        it.setPadding(0,dp(10),0,dp(6)); column.addView(it)
    }
    private fun toggle(id:String,title:String,default:Boolean) {
        column.addView(android.widget.Switch(this).apply {
            text=title; textSize=16f; minHeight=dp(50)
            isChecked=prefs.getBoolean(id,default)
            setOnCheckedChangeListener { _,v -> prefs.edit().putBoolean(id,v).apply() }
        })
    }
    private fun button(title:String, action:()->Unit){
        column.addView(Button(this).apply { text=title; setOnClickListener { action() } })
    }
    private fun slider(key:String,title:String,lo:Int,hi:Int,initial:Int) {
        val caption=label(title)
        val bar=SeekBar(this)
        bar.max=hi-lo
        bar.progress=prefs.getInt(key,initial).coerceIn(lo,hi)-lo
        caption.text=title+"  "+(bar.progress+lo)
        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b:SeekBar,v:Int,user:Boolean){
                caption.text=title+"  "+(v+lo)
                if(user)prefs.edit().putInt(key,v+lo).apply()
            }
            override fun onStartTrackingTouch(b:SeekBar){}
            override fun onStopTrackingTouch(b:SeekBar){}
        })
        column.addView(bar)
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE)
        column=LinearLayout(this).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(38),dp(18),dp(48))
            isFocusableInTouchMode=true
        }
        setContentView(ScrollView(this).apply{
            setBackgroundColor(Color.rgb(244,247,252))
            addView(column)
        })
        label("Sumire Lab  0.10",26f)
        label("設定変更後はキーボードを閉じて開き直してください。")
        button("スミレの設定・配列・クリップボード") {
            startActivity(Intent(this,MainActivity::class.java))
        }
        button("入力方法を切り替える"){
            getSystemService(android.view.inputmethod.InputMethodManager::class.java).showInputMethodPicker()
        }
        column.addView(EditText(this).apply {
            hint="ここで入力を試す"
            isSaveEnabled=false
            contentDescription="Lab input"
        })
        toggle("enabled","Lab 拡張を使う",true)
        toggle("core","Meltype Core（日英自動判定）",false)
        toggle("realtime","日英の判定を入力欄に反映",true)
        label("Core がオンのとき、日本語QWERTYの未確定文字を自動で切り替えます。入力欄への反映をオフにすると候補のみになります。")
        label("ローカルAI：Zenz",21f)
        val upstream=androidx.preference.PreferenceManager.getDefaultSharedPreferences(this)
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
        label("NazunaとZenzは本体仕様上、同時に自動変換できません。選択時だけ本体の設定を変更します。モデルの読み込み元・スレッド数などはスミレ本体設定で調整できます。")
        label("変換候補",21f)
        toggle("candidateInk","候補を文字種別に色分け",true)
        label("青：英字　紫：日英混在　オレンジ：読み訂正。日本語と選択中の候補は従来色。")
        label("先頭は通常スミレの候補です。学習した候補は、選択回数に応じて上位になります。")
        toggle("autoLatin","SSD などを入力中に英字で表示",true)
        label("登録済みの用語は自動で英字に戻します。確定前に削除できます。")
        toggle("mel","Meltype の判定辞書から英字を提案",true)
        toggle("dict","英語読み・単位・短縮候補",true)
        toggle("typo","登録語のタイプミス補正",true)
        toggle("englishPredict","英単語の入力途中から補完",true)
        toggle("englishTypos","英単語辞書で打ち間違い候補を出す",true)
        toggle("personalRank","選んだ候補を学習して順位を改善",true)
        label("スミレの学習設定に連動します。端末内に候補の照合用ハッシュと回数を保存します。パスワード欄・学習無効時は使いません。")
        toggle("adaptive","端末内の学習から候補を生成",true)
        label("明示的に選んだ候補と読みを最大256組、端末内に暗号化保存。短い読み・誤打・直前の候補から提案します。順位学習とスミレの学習設定に連動します。")
        button("候補の順位・予測学習を消去"){
            LocalPrediction.clear(this)
            getSharedPreferences("lab_rank",MODE_PRIVATE).edit().clear().apply()
            Toast.makeText(this,"順位・予測学習を消去しました",Toast.LENGTH_SHORT).show()
        }
        val status=label("Meltype の状態を確認中")
        if(prefs.getBoolean("enabled",true)&&prefs.getBoolean("mel",true)) Detector.start(this)
        fun updateStatus(attempt:Int) {
            status.text="Meltype 辞書  "+when(Detector.state()){
                2 -> "準備完了"
                1 -> "読み込み中"
                -1 -> "読み込み失敗。スミレのみで動作"
                else -> "未起動"
            }
            if(attempt<10 && Detector.state()==1)status.postDelayed({updateStatus(attempt+1)},500)
        }
        updateStatus(0)
        label("短縮入力",21f)
        label("1行に「よみ=候補」を1組、最大100組。メールも登録できます。端末内に平文で保存されます。パスワードは登録しないでください。")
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
        button("短縮入力を保存"){
            val rows=codes.text.lines().filter { it.isNotBlank() }
            if(rows.size>100 || rows.any{!it.contains('=')||it.substringBefore('=').trim().length !in 1..48 || it.substringAfter('=').trim().length !in 1..240}){
                codes.error="1行ずつ よみ=候補 の形式で入力してください"
            }else{
                prefs.edit().putString("codes",rows.joinToString("\n")).apply()
                Toast.makeText(this,"保存しました",Toast.LENGTH_SHORT).show()
            }
        }
        label("縦画面のローマ字配列",21f)
        toggle("size","サイズを上書き",false)
        slider("height","高さ（dp）",200,380,280)
        slider("width","横幅（%）",75,100,100)
        toggle("learn","タップ位置を学習して境界を補正",false)
        label("同じキーを12回以上タップすると補正を開始します。移動量はキー幅・高さの10%までです。")
        label("入力の統計",21f)
        toggle("stats","打鍵数とキー別の回数を記録",false)
        label("学習・統計は端末内だけで処理します。キーごとの頻度や平均位置から入力傾向が分かる場合があります。")
        val panel=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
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
            for(key in keys.sortedByDescending { totals[it] ?: 0L }){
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
                    },LinearLayout.LayoutParams(0,dp(46),1f))
                }
                panel.addView(line)
            }
        }
        refresh()
        button("統計を更新"){refresh()}
        button("タップ学習と統計を消去"){
            val edit=prefs.edit()
            prefs.all.keys.filter{it.startsWith("press.v1.")||it.startsWith("heat")||it.matches(Regex("k[0-9][a-z][xy]?"))||it in listOf("active","strokes","deletes")}.forEach{edit.remove(it)}
            edit.apply(); LabMetrics.clear(); refresh()
        }
    }
}
