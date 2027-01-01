// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire
import android.content.Context
import java.security.MessageDigest
import java.util.UUID

/** Separately bounded global and app-scoped salted counters. No package name or text on disk. */
class PreferenceMemory(context:Context) {
    private val prefs=context.getSharedPreferences("lab_rank",Context.MODE_PRIVATE)
    private val digest=object:ThreadLocal<MessageDigest>(){
        override fun initialValue()=MessageDigest.getInstance("SHA-256")
    }
    private fun key(salt:String,prefix:String,vararg parts:String):String {
        val d=requireNotNull(digest.get())
        d.reset()
        d.update(salt.toByteArray(Charsets.UTF_8))
        for(p in parts){
            d.update(0.toByte())
            d.update(p.toByteArray(Charsets.UTF_8))
        }
        val hex="0123456789abcdef"
        val out=StringBuilder(prefix)
        for(b in d.digest()){ val v=b.toInt() and 255; out.append(hex[v ushr 4]).append(hex[v and 15]) }
        return out.toString()
    }
    fun learn(reading:String,word:String,previous:String,scope:String=""){
        val salt=prefs.getString("salt",null) ?: UUID.randomUUID().toString()
        val global=mutableListOf(key(salt,"h","r",reading,word),key(salt,"h","w",word))
        if(previous.isNotEmpty())global.add(key(salt,"h","c",previous,reading,word))
        val local=if(scope.isEmpty()) emptyList() else listOf(key(salt,"a","r",scope,reading,word))
        val snapshot=prefs.all
        val edit=prefs.edit().putString("salt",salt)
        fun update(prefix:String,keys:List<String>,limit:Int){
            if(keys.isEmpty())return
            val values=snapshot.filterKeys { it.startsWith(prefix) }.mapValues{(_,v)->(v as? Int ?: 0).coerceIn(0,30)}.toMutableMap()
            for(k in keys)values[k]=((values[k]?:0)+1).coerceAtMost(30)
            val overflow=(values.size-limit).coerceAtLeast(0)
            if(overflow>0) for(k in values.keys.sortedWith(compareBy<String>{values[it]?:0}.thenBy{it}).take(overflow)){
                values.remove(k);edit.remove(k)
            }
            for(k in keys)values[k]?.let { edit.putInt(k,it) }
        }
        update("h",global,512)
        update("a",local,512)
        edit.apply()
    }
    /** Only confirmed, dictionary-verified QWERTY corrections are recorded as salted counts. */
    fun learnCorrection(raw:String,reading:String){
        val salt=prefs.getString("salt",null) ?: UUID.randomUUID().toString()
        val hash=key(salt,"t","correction",raw,reading)
        val values=prefs.all.filterKeys{it.startsWith("t")}.mapValues{(_,v)->(v as? Int ?: 0).coerceIn(0,30)}.toMutableMap()
        values[hash]=((values[hash]?:0)+1).coerceAtMost(30)
        val edit=prefs.edit().putString("salt",salt)
        if(values.size>256)for(k in values.keys.sortedWith(compareBy<String>{values[it]?:0}.thenBy{it}).take(values.size-256)){
            values.remove(k);edit.remove(k)
        }
        values[hash]?.let{edit.putInt(hash,it)}
        edit.apply()
    }
    fun correctionCount(raw:String,reading:String):Int {
        val salt=prefs.getString("salt",null) ?: return 0
        return prefs.getInt(key(salt,"t","correction",raw,reading),0).coerceIn(0,30)
    }
    fun score(reading:String,word:String,previous:String,scope:String=""):Int{
        val salt=prefs.getString("salt",null) ?: return 0
        fun count(vararg parts:String)=prefs.getInt(key(salt,"h",*parts),0).coerceIn(0,30)
        val local=if(scope.isEmpty())0 else prefs.getInt(key(salt,"a","r",scope,reading,word),0)
        return Ranker.evidence(count("r",reading,word),if(previous.isEmpty())0 else count("c",previous,reading,word),count("w",word))+
            Ranker.appEvidence(local)
    }
    fun repeated(reading:String,word:String,scope:String=""):Boolean {
        val salt=prefs.getString("salt",null) ?: return false
        return prefs.getInt(key(salt,"h","r",reading,word),0)>=2 ||
            (scope.isNotEmpty() && prefs.getInt(key(salt,"a","r",scope,reading,word),0)>=2)
    }
}
