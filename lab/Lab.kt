// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import android.content.SharedPreferences
import android.text.InputType
import android.view.inputmethod.EditorInfo
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.Candidate

/** One instance per IME. Raw letters are transient and scoped to one composition. */
class Lab(private val context: Context, private val refresh:(String)->Unit) {
    private val prefs by lazy { context.getSharedPreferences("lab01", Context.MODE_PRIVATE) }
    @Volatile private var allowed = false
    @Volatile private var trace = Pair("", "")
    private val worker=CoreWorker(context)
    private var result:String?=null
    private fun coreOn()=allowed && prefs.getBoolean("enabled",true) && prefs.getBoolean("core",false)
    fun shutdown()=worker.shutdown()
    private var seconds = 0L
    private var last = 0L

    fun finish() {
        worker.stop()
        result=null
        allowed = false
        trace = "" to ""
        last = 0
    }

    fun begin(editor: EditorInfo?) {
        finish()
        if (editor == null || !prefs.getBoolean("enabled", true)) return
        val type = editor.inputType
        if ((type and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT ||
            (editor.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0 ||
            (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) return
        if ((type and InputType.TYPE_MASK_VARIATION) !in listOf(0, InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE,
                InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE, InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT,
                InputType.TYPE_TEXT_VARIATION_EMAIL_SUBJECT)) return
        allowed = true
        if (prefs.getBoolean("mel",true)) Detector.start(context)
    }

    /** Preserve the original reading until a complete term matches. Never commit. */
    fun preview(text:String, kana:String):String {
        if(!allowed || !prefs.getBoolean("autoLatin",true) || text.isEmpty() || text.length>48)return kana
        val previous=trace
        val prefix=text.dropLast(1)
        val typed=when {
            prefix==previous.first -> previous.second+text.last()
            else -> text
        }
        return Words.display(kana,typed)
    }

    fun record(before:String, after:String, tap:Char?, delete:Boolean) {
        if (!allowed) return
        if (prefs.getBoolean("stats",false) && (tap!=null || delete)) {
            val now=android.os.SystemClock.elapsedRealtime()
            if(last!=0L) seconds+=(now-last).coerceIn(0L,3000L)
            last=now
            val edit=prefs.edit()
            increment(edit,if(delete)"deletes" else "strokes")
            val letter=tap?.lowercaseChar()
            if(!delete && letter!=null && letter in 'a'..'z')increment(edit,"heat$letter")
            edit.putLong("active",prefs.getLong("active",0L)+seconds).apply()
            seconds=0L
        }
        worker.invalidate()
        result=null
        val previous=trace
        trace=when {
            after.isEmpty() || after.length>48 -> "" to ""
            tap!=null && tap.lowercaseChar() in 'a'..'z' && before!=after &&
                (before.isEmpty() || (previous.first==before && previous.second.length<48)) ->
                after to ((if(before.isEmpty()) "" else previous.second)+tap)
            else -> "" to ""
        }
        val snapshot=trace
        if(coreOn() && snapshot.second.length>=3) {
            worker.request(snapshot.second.lowercase()) { answer ->
                if(coreOn() && trace===snapshot && answer!=snapshot.first){
                    result=Regex("[a-z]+").replace(answer) { Words.canonical(it.value) }
                    refresh(snapshot.first)
                }
            }
        }
    }
    private fun increment(edit:SharedPreferences.Editor,key:String){
        edit.putInt(key,prefs.getInt(key,0)+1)
    }
    fun enrich(input:String, base:List<Candidate>):List<Candidate> {
        if (!allowed || input.isBlank() || input.length>48 || base.isEmpty()) return base
        val raw=trace.takeIf { it.first==input }?.second.orEmpty()
        val english=prefs.getBoolean("mel",true) && Detector.contains(raw)
        val core=result?.takeIf { coreOn() && raw.isNotEmpty() && it!=input }
        val add=(listOfNotNull(core)+Words.suggest(input,raw,prefs.getString("codes","").orEmpty(),
            prefs.getBoolean("dict",true),prefs.getBoolean("typo",true),english)).distinct().take(4)
        if(add.isEmpty())return base
        val extra=add.map { word ->
            base.firstOrNull { it.string==word && it.type.toInt()==9 && it.length.toInt()==input.length }
                ?: Candidate(string=word,type=9,length=input.length.toUByte(),score=4000,yomi=input)
        }.filter { it.string!=base.first().string }
        if(extra.isEmpty())return base
        return base.take(1)+extra+base.drop(1).filterNot { it.type.toInt()==9 && it in extra }
    }

    /** Per-key, orientation-specific running mean. No event history or timestamps saved. */
    private fun prefix(c:Char)="k"+context.resources.configuration.orientation+c
    fun sample(c:Char, x:Float, y:Float) {
        if(!allowed || c !in 'a'..'z' || !x.isFinite() || !y.isFinite())return
        val learn=prefs.getBoolean("learn",false)
        if(!learn)return
        val k=prefix(c)
        val edit=prefs.edit()
        if(learn && kotlin.math.abs(x)<0.49f && kotlin.math.abs(y)<0.49f){
            val n=(prefs.getInt(k,0)+1).coerceIn(1,64)
            edit.putInt(k,n)
            for((axis,v) in listOf("x" to x,"y" to y)){
                val old=prefs.getFloat(k+axis,0f)
                edit.putFloat(k+axis,old+(v-old)/n)
            }
        }
        edit.apply()
    }
    fun offset(c:Char):Pair<Float,Float>? {
        if(!allowed || !prefs.getBoolean("learn",false))return null
        val k=prefix(c)
        if(prefs.getInt(k,0)<12)return null
        fun value(axis:String)=(prefs.getFloat(k+axis,0f)*0.55f).coerceIn(-0.10f,0.10f)
        return value("x") to value("y")
    }
}
