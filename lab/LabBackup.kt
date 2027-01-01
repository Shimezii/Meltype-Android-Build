// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import com.kazumaproject.markdownhelperkeyboard.setting_activity.backup.PrefEntry

/** Extension of upstream's explicit settings backup. No learned words, counters, clipboard or model files. */
object LabBackup {
    private val flags=setOf("enabled","core","realtime","candidateInk","autoLatin","mel","dict","typo",
        "qwertyContextCorrection","qwertyContextOptIn","exactTechnical","selectedTextTools","englishPredict","englishTypos","rawRomajiLiteral",
        "qpLongPressDigits","numStrip","personalRank","appRank","personalCorrection","adaptive","learnedNextWord","learn","stats",
        "clipAutoOrganize","size")
    private val ranges=mapOf("longPressMs" to 120..400,"zenzLeftContext" to 8..64,
        "height" to 200..380,"width" to 75..100)
    fun export(context:Context):List<PrefEntry> {
        val prefs=context.getSharedPreferences("lab01",Context.MODE_PRIVATE)
        return prefs.all.mapNotNull { (key,value) ->
            when {
                key in flags && value is Boolean -> PrefEntry(key,"boolean",value)
                key in ranges && value is Int && value in ranges.getValue(key) -> PrefEntry(key,"int",value)
                key=="codes" && value is String && validCodes(value) -> PrefEntry(key,"string",value)
                else -> null
            }
        }
    }
    private fun validCodes(value:String):Boolean {
        if(value.length>Words.MAX_SHORTCUT_CHARS)return false
        val rows=value.lineSequence().filter{it.isNotBlank()}.take(Words.MAX_SHORTCUTS+1).toList()
        return rows.size<=Words.MAX_SHORTCUTS && rows.all{
            it.contains('=') && it.substringBefore('=').trim().length in 1..48 &&
                it.substringAfter('=').trim().length in 1..240
        }
    }
    /** Validate before applying any restored Lab settings. Unknown fields are ignored. */
    fun validate(entries:List<PrefEntry>):Map<String,Any> {
        require(entries.size<=256)
        val updates=linkedMapOf<String,Any>()
        for(entry in entries){
            val key=entry.key
            val value=entry.value
            val next:Any=when {
                key in flags -> {require(entry.type=="boolean" && value is Boolean);value}
                key in ranges -> {
                    require(entry.type=="int" && value is Number)
                    val n=value.toInt()
                    require(value.toDouble()==n.toDouble() && n in ranges.getValue(key));n
                }
                key=="codes" -> {require(entry.type=="string" && value is String && validCodes(value));value}
                else -> continue
            }
            require(key !in updates)
            updates[key]=next
        }
        return updates
    }
    fun restore(context:Context,updates:Map<String,Any>){
        val editor=context.getSharedPreferences("lab01",Context.MODE_PRIVATE).edit()
        for((key,value) in updates)when(value){
            is Boolean -> editor.putBoolean(key,value)
            is Int -> editor.putInt(key,value)
            is String -> editor.putString(key,value)
        }
        editor.apply()
    }
}
