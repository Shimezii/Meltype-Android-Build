// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire
import android.content.Context
import java.security.MessageDigest
import java.util.UUID

/** Bounded counters. No plaintext reading, candidates, or previous phrase on disk. */
class PreferenceMemory(context:Context) {
    private val prefs=context.getSharedPreferences("lab_rank",Context.MODE_PRIVATE)
    private val digest=object:ThreadLocal<MessageDigest>(){
        override fun initialValue()=MessageDigest.getInstance("SHA-256")
    }
    private fun key(salt:String,vararg parts:String):String {
        val d=requireNotNull(digest.get())
        d.reset()
        d.update(salt.toByteArray(Charsets.UTF_8))
        for(p in parts){
            d.update(0.toByte())
            d.update(p.toByteArray(Charsets.UTF_8))
        }
        val hex="0123456789abcdef"
        val out=StringBuilder("h")
        for(b in d.digest()){ val v=b.toInt() and 255; out.append(hex[v ushr 4]).append(hex[v and 15]) }
        return out.toString()
    }
    fun learn(reading:String,word:String,previous:String){
        val salt=prefs.getString("salt",null) ?: UUID.randomUUID().toString()
        val values=prefs.all.filterKeys { it.startsWith("h") }.mapValues{(_,v)->(v as? Int ?: 0).coerceIn(0,30)}.toMutableMap()
        val keys=mutableListOf(key(salt,"r",reading,word),key(salt,"w",word))
        if(previous.isNotEmpty())keys.add(key(salt,"c",previous,reading,word))
        for(k in keys)values[k]=((values[k]?:0)+1).coerceAtMost(30)
        val edit=prefs.edit().putString("salt",salt)
        val overflow=(values.size-512).coerceAtLeast(0)
        for(k in if(overflow==0) emptyList() else values.keys.sortedWith(compareBy<String> { values[it]?:0 }.thenBy{it}).take(overflow)) {
            values.remove(k);edit.remove(k)
        }
        for(k in keys)values[k]?.let { edit.putInt(k,it) }
        edit.apply()
    }
    fun score(reading:String,word:String,previous:String):Int{
        val salt=prefs.getString("salt",null) ?: return 0
        fun count(vararg parts:String)=prefs.getInt(key(salt,*parts),0).coerceIn(0,30)
        return Ranker.evidence(count("r",reading,word),if(previous.isEmpty())0 else count("c",previous,reading,word),count("w",word))
    }
    fun repeated(reading:String,word:String):Boolean {
        val salt=prefs.getString("salt",null) ?: return false
        return prefs.getInt(key(salt,"r",reading,word),0)>=2
    }
}
