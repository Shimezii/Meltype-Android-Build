// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import android.content.SharedPreferences
import android.view.inputmethod.EditorInfo
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.Candidate

/** One instance per IME. Raw letters are transient and scoped to one composition. */
class Lab(private val context: Context, private val rewrite:(String,String)->Boolean, private val refresh:(String)->Unit) {
    private val prefs by lazy { context.getSharedPreferences("lab01", Context.MODE_PRIVATE) }
    @Volatile private var allowed = false
    @Volatile private var statelessAllowed = false
    @Volatile private var trace = Pair("", "")
    private val memory=PreferenceMemory(context)
    private val readOnlyKeys=RawKeys()
    private var previousWord=""
    private var selection:Pair<String,String>?=null
    private var selectionContext=""
    private var selectionRaw=""
    private fun adaptiveOn()=learningOn() && prefs.getBoolean("adaptive",true)
    private var canLearn=false
    private fun learningOn()=allowed && prefs.getBoolean("enabled",true) && prefs.getBoolean("personalRank",true)
    fun setLearningAllowed(value:Boolean){
        canLearn=value
        if(!value){ previousWord=""; selection=null; selectionContext=""; selectionRaw="" }
    }
    private fun safeWord(word:String)=word.length in 1..48 && word.all { it.isLetter() || it==' ' || it=='ー' }
    private fun learnable(input:String,c:Candidate)=c.sourceId==null && c.presentation==null &&
        c.type.toInt() in 1..9 && (c.effectiveLength==input.length || c.type.toInt()==9) && c.commitText==c.string &&
        safeWord(c.string)
    fun prepareSelection(input:String,c:Candidate){
        selection=null
        selectionContext=""
        selectionRaw=""
        if(!learningOn() || !canLearn || !learnable(input,c) || !safeWord(input))return
        selection=Words.normalize(input) to c.string
        selectionContext=previousWord
        selectionRaw=trace.takeIf { it.first==input }?.second.orEmpty()
    }
    fun endSelection(){selection=null;selectionContext="";selectionRaw=""}
    fun committed(text:String?,success:Boolean){
        val pending=selection
        val preceding=selectionContext
        val raw=selectionRaw
        endSelection()
        readOnlyKeys.clear()
        if(!success || text==null){previousWord="";return}
        if(learningOn() && canLearn && pending!=null && text==pending.second){
            val unit=AdaptiveLexicon.learningUnit(pending.first,pending.second)
            memory.learn(unit[0],unit[1],preceding)
            if(adaptiveOn())LocalPrediction.learn(context,pending.first,raw,pending.second,preceding)
            previousWord=pending.second
        }else previousWord=""
    }
    private fun reorder(input:String,items:List<Candidate>):List<Candidate>{
        if(!learningOn() || !canLearn || !safeWord(input) || items.size<2 || !learnable(input,items[0]))return items
        val reading=Words.normalize(input)
        // Never let old whole-phrase learning displace natural kana or the literal reading.
        if(CandidateGuard.preferKana(input) && items[0].string==input)return items
        val indices=items.indices.take(24).filter {
            items[it].string!=input && learnable(input,items[it])
        }
        if(indices.size<2)return items
        val strength=indices.map { memory.score(reading,items[it].string,previousWord) }.toIntArray()
        val promote=indices.drop(1).any { memory.repeated(reading,items[it].string) }
        val order=Ranker.order(strength,promote)
        val out=items.toMutableList()
        indices.forEachIndexed { i,slot -> out[slot]=items[indices[order[i]]] }
        return out
    }
    private val worker=CoreWorker(context)
    private val live=Live()
    private var pendingKana:String?=null
    private fun liveOn()=coreOn() && prefs.getBoolean("realtime",true)
    private var result:String?=null
    private fun literalOn()=prefs.getBoolean("mel",true) || prefs.getBoolean("core",false)
    private fun coreOn()=allowed && prefs.getBoolean("enabled",true) && prefs.getBoolean("core",false)
    fun shutdown()=worker.shutdown()
    private var seconds = 0L
    private var last = 0L

    fun finish() {
        worker.stop()
        previousWord=""
        canLearn=false
        endSelection()
        live.clear()
        pendingKana=null
        result=null
        allowed = false
        statelessAllowed = false
        trace = "" to ""
        readOnlyKeys.clear()
        last = 0
    }

    fun begin(editor: EditorInfo?) {
        finish()
        if (editor == null || !prefs.getBoolean("enabled", true)) return
        val mode=EditorPolicy.classify(editor.inputType,editor.imeOptions)
        statelessAllowed=mode!=EditorPolicy.Mode.OFF
        if(!statelessAllowed)return
        if (prefs.getBoolean("mel",true) || prefs.getBoolean("englishPredict",true) || prefs.getBoolean("englishTypos",true) || prefs.getBoolean("dict",true)) Detector.start(context)
        allowed=mode==EditorPolicy.Mode.FULL
        if(adaptiveOn())LocalPrediction.start(context)
    }

    fun fullAccess()=allowed && prefs.getBoolean("enabled",true)

    /** Preserve the original reading until a complete term matches. Never commit. */
    fun preview(text:String, converted:String, convert:(String)->String):String {
        pendingKana=null
        val prior=trace
        val continued=allowed && text.isNotEmpty() && text.dropLast(1)==prior.first && prior.first.isNotEmpty()
        val kana=if(continued) Live.resumeN(prior.second,text.last(),converted) else converted
        if(liveOn() && text.isNotEmpty() && text.length<=48){
            val saved=if(continued)live.reading(prior.second) else null
            pendingKana=if(saved!=null && saved!=prior.first)
                Live.resumeN(prior.second,text.last(),convert(saved+text.last())) else kana
        }
        if(!allowed || !prefs.getBoolean("autoLatin",true) || text.isEmpty() || text.length>48)return kana
        val previous=trace
        val prefix=text.dropLast(1)
        val typed=when {
            prefix==previous.first -> previous.second+text.last()
            else -> text
        }
        return Words.display(kana,typed)
    }

    fun recordKeyPress(layer:String, key:String) {
        if (!allowed || !prefs.getBoolean("enabled",true) || !prefs.getBoolean("stats",false)) return
        val field=KeyUsage.preferenceKey(layer,key) ?: return
        val n=prefs.getLong(field,0L)
        if(n<Long.MAX_VALUE) prefs.edit().putLong(field,n+1).apply()
    }

    fun recordReadOnly(before:String,after:String,tap:Char?,delete:Boolean){
        if(!statelessAllowed || !prefs.getBoolean("enabled",true)){readOnlyKeys.clear();return}
        readOnlyKeys.record(before,after,tap,delete)
        if(after.isNotEmpty() && readOnlyKeys.forInput(after).isNotEmpty())refresh(after)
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
        if(before.isEmpty())live.clear()
        val original=pendingKana
        pendingKana=null
        trace=when {
            after.isEmpty() || after.length>48 -> "" to ""
            delete && liveOn() && previous.first==before && before.startsWith(after) ->
                after to live.deleted(previous.second,after)
            tap!=null && RawKeys.isTraceChar(tap) && before!=after &&
                (before.isEmpty() || (previous.first==before && previous.second.length<48)) ->
                after to ((if(before.isEmpty()) "" else previous.second)+tap)
            else -> "" to ""
        }
        val snapshot=trace
        if(snapshot.second.isEmpty())live.clear()
        if(liveOn() && original!=null && !delete)live.save(snapshot.second,original,after)
        if(coreOn() && snapshot.second.length>=3) {
            worker.request(snapshot.second.lowercase()) { answer ->
                if(coreOn() && trace===snapshot){
                    val raw=snapshot.second
                    val reading=live.reading(raw)
                    val shown=if(answer=="-") null else Regex("[a-z]+").replace(answer) { Words.canonical(it.value) }
                    result=shown
                    var replaced=false
                    if(liveOn() && reading!=null && raw.all { it in 'a'..'z' }) {
                        val next=when {
                            shown!=null && Live.allow(raw,reading,shown) -> shown
                            answer=="-" && reading.all { it in 'ぁ'..'ゖ' || it=='ー' } -> reading
                            else -> null
                        }
                        if(next!=null && next!=snapshot.first && rewrite(snapshot.first,next)){
                            trace=next to raw
                            live.save(raw,reading,next)
                            replaced=true
                        }
                    }
                    if(!replaced)refresh(snapshot.first)
                }
            }
        }
    }
    private fun increment(edit:SharedPreferences.Editor,key:String){
        edit.putInt(key,prefs.getInt(key,0)+1)
    }
    fun moneyContextNeeded(input:String)=allowed && prefs.getBoolean("dict",true) &&
        prefs.getBoolean("typo",true) && Units.ambiguousMoney(input)

    fun enrich(input:String, base:List<Candidate>, beforeCursor:String=""):List<Candidate> {
        if (!allowed) return enrichStateless(input,base)
        if (input.isBlank() || input.length>48) return base
        if (!prefs.getBoolean("stats",false)) return enrichInternal(input,base,beforeCursor)
        val begin=android.os.SystemClock.elapsedRealtimeNanos()
        return try { enrichInternal(input,base,beforeCursor) }
        finally { LabMetrics.record(android.os.SystemClock.elapsedRealtimeNanos()-begin) }
    }
    fun showNumberStrip(input:String)=statelessAllowed && prefs.getBoolean("enabled",true) &&
        prefs.getBoolean("numStrip",NumberStrip.DEFAULT_ENABLED) && NumberStrip.shouldShow(input)
    fun numberStripCandidates(input:String, base:List<Candidate>):List<Candidate>{
        val strip=NumberStrip.ITEMS.map { digit ->
            Candidate(string=digit,type=9,length=input.length.toUByte(),score=4000,yomi=input,sourceId=NumberStrip.SOURCE_ID)
        }
        return strip+base.take(3)
    }
    private fun enrichInternal(input:String, base:List<Candidate>, beforeCursor:String):List<Candidate> {
        val traced=trace.takeIf { it.first==input }?.second.orEmpty()
        val raw=traced.ifEmpty { Words.dictionaryRaw(input) }
        val english=prefs.getBoolean("mel",true) && Detector.contains(raw)
        val core=result?.takeIf { coreOn() && traced.isNotEmpty() && it!=input }
        val alternate=if(liveOn() && traced.isNotEmpty())live.reading(traced)?.takeIf { it!=input && input==result } else null
        val englishMore=if((prefs.getBoolean("englishPredict",true)||prefs.getBoolean("englishTypos",true)) && raw.length>=4 && (Words.normalize(input).any { it in 'a'..'z' } || english || core!=null)){
            Detector.predict(raw.lowercase(),prefs.getBoolean("englishPredict",true),prefs.getBoolean("englishTypos",true))
        }else emptyList()
        val literal=if(literalOn())Words.literalCandidates(input,raw,traced.isNotEmpty()) else emptyList()
        val dictOn=prefs.getBoolean("dict",true)
        val soundExact=if(dictOn)Detector.readingsExact(input) else emptyList()
        val soundWeak=if(dictOn)Detector.readingsWeak(input) else emptyList()
        val mixed=if(dictOn)MixedWords.suggest(input,raw,base.take(8).map { it.string }) { Detector.hasReading(it) } else emptyList()
        val personal=if(adaptiveOn() && canLearn) LocalPrediction.suggest(input,raw,previousWord,prefs.getBoolean("typo",true)) else emptyList()
        val dictWords=if(base.isEmpty())emptyList() else Words.suggest(input,raw,prefs.getString("codes","").orEmpty(),
            dictOn,prefs.getBoolean("typo",true),english)
        val nonRomaji=RomajiShape.isNonRomaji(raw)
        val strongLab=if(base.isEmpty()) emptyList() else (
            personal.take(3) +
            RomajiShape.assemble(
                input,raw,listOfNotNull(core,alternate),dictWords,soundExact,mixed,emptyList(),
                if(nonRomaji) literal else emptyList(),emptyList(),false,12)
        ).filter { it!=input }.distinct()
        val weakLab=if(base.isEmpty()) emptyList() else RomajiShape.assemble(
            input,raw,emptyList(),emptyList(),emptyList(),emptyList(),soundWeak,
            if(nonRomaji) emptyList() else literal,englishMore.take(3),
            prefs.getBoolean("rawRomajiLiteral",true) && strongLab.isEmpty(),8
        ).filter { it!=input && it !in strongLab }.distinct()
        return reorder(input,mergeCandidates(input,raw,base,strongLab,weakLab,beforeCursor))
    }

    /** Current composition only: no surrounding context, shortcuts, learning, metrics or worker requests. */
    fun enrichStateless(input:String,base:List<Candidate>):List<Candidate>{
        if(!statelessAllowed || !prefs.getBoolean("enabled",true) || input.isBlank() || input.length>48 || base.isEmpty())return base
        val traced=readOnlyKeys.forInput(input)
        val raw=traced.ifEmpty { Words.dictionaryRaw(input) }
        val literal=if(literalOn())Words.literalCandidates(input,raw,traced.isNotEmpty()) else emptyList()
        val dictOn=prefs.getBoolean("dict",true)
        val soundExact=if(dictOn)Detector.readingsExact(input) else emptyList()
        val soundWeak=if(dictOn)Detector.readingsWeak(input) else emptyList()
        val mixed=if(dictOn)MixedWords.suggest(input,raw,base.take(8).map { it.string }) { Detector.hasReading(it) } else emptyList()
        val known=prefs.getBoolean("mel",true) && Detector.contains(raw)
        val predicted=if(raw.length>=4) Detector.predict(raw,
            prefs.getBoolean("englishPredict",true),prefs.getBoolean("englishTypos",true)) else emptyList()
        val dictWords=Words.suggest(input,raw,"",dictOn,raw.isNotEmpty() && prefs.getBoolean("typo",true),known)
        val nonRomaji=RomajiShape.isNonRomaji(raw)
        val strongLab=RomajiShape.assemble(
            input,raw,emptyList(),dictWords,soundExact,mixed,emptyList(),
            if(nonRomaji) literal else emptyList(),emptyList(),false,10)
        val weakLab=RomajiShape.assemble(
            input,raw,emptyList(),emptyList(),emptyList(),emptyList(),soundWeak,
            if(nonRomaji) emptyList() else literal,predicted.take(3),
            prefs.getBoolean("rawRomajiLiteral",true) && strongLab.isEmpty(),8
        ).filter { it !in strongLab }
        return mergeCandidates(input,raw,base,strongLab,weakLab)
    }

    private fun mergeCandidates(
        input:String,
        raw:String,
        base:List<Candidate>,
        strongLab:List<String>,
        weakLab:List<String>,
        beforeCursor:String=""
    ):List<Candidate>{
        if(base.isEmpty())return base
        // Older upstream learning may contain a particle-bearing phrase. Keep it
        // available on exact reading, but place it after normal prefix suggestions.
        val (legacy, normal) = base.partition { c ->
            val yomi = c.yomi.orEmpty()
            val learned = com.kazumaproject.markdownhelperkeyboard.converter.candidate.CandidateDictionaryOrigin.LEARNED_DICTIONARY in c.dictionaryOrigins
            val prefix = Words.normalize(input)
            learned && yomi.isNotEmpty() && Words.normalize(yomi).startsWith(prefix) &&
                Words.normalize(yomi) != prefix &&
                AdaptiveLexicon.learningUnit(yomi,c.string)[1] != c.string
        }
        val merged=CandidateGuard.mergeOrder(input,raw,normal.map { it.string },strongLab,weakLab)
            .plus(legacy.map { it.string }).distinct()
        val money=if(prefs.getBoolean("dict",true)) Units.moneyCandidate(input,prefs.getBoolean("typo",true)) else null
        val ordered=if(money!=null) Units.rankMoney(input,beforeCursor,prefs.getBoolean("typo",true),merged) else merged
        val byExact=LinkedHashMap<String,Candidate>(base.size)
        for(c in base){
            val prev=byExact[c.string]
            if(prev==null || (prev.effectiveLength!=input.length && c.effectiveLength==input.length)){
                byExact[c.string]=c
            }
        }
        return ordered.map { word ->
            byExact[word]?.takeUnless { word==money && (it.effectiveLength!=input.length || it.commitText!=word) }
                ?: Candidate(string=word,type=9,length=input.length.toUByte(),score=4000,yomi=input)
        }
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

