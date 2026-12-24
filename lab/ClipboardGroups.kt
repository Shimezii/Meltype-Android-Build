// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context

/** Group labels, manual/auto flags and item IDs only; clipboard contents stay in Sumire's existing history. */
class ClipboardGroups(private val context:Context){
    private val prefs=context.getSharedPreferences("lab_clip_groups",Context.MODE_PRIVATE)
    private val labPrefs=context.getSharedPreferences("lab01",Context.MODE_PRIVATE)
    private val defaults=listOf("よく使う","連絡先","定型文","その他")
    fun name(slot:Int):String=prefs.getString("name.$slot",defaults[slot])?.takeIf{it.isNotBlank()}?:defaults[slot]
    fun rename(slot:Int,value:String){if(slot in defaults.indices)prefs.edit().putString("name.$slot",value.trim().take(24)).apply()}
    fun group(id:Long):Int=prefs.getInt("group.$id",-1).takeIf{it in defaults.indices}?:-1
    /** Backward compatible: pre-existing group.<id> entries without manual.<id> count as manual. */
    fun isManual(id:Long):Boolean{
        if(id<=0)return false
        val key="group.$id"
        if(!prefs.contains(key))return false
        return prefs.getBoolean("manual.$id",true)
    }
    fun isProtected(id:Long,isPinned:Boolean):Boolean=isPinned || isManual(id)
    fun isAutoOrganizeEnabled():Boolean=labPrefs.getBoolean("enabled",true) && labPrefs.getBoolean("clipAutoOrganize",true)
    fun assign(id:Long,slot:Int){
        if(id<=0)return
        val editor=prefs.edit()
        if(slot in defaults.indices){
            editor.putInt("group.$id",slot)
            editor.putBoolean("manual.$id",true)
        }else{
            editor.remove("group.$id")
            editor.remove("manual.$id")
        }
        editor.apply()
    }
    /** Never overwrites manual classification, pinned items, or sensitive items. */
    fun autoAssign(id:Long,slot:Int,isPinned:Boolean,isSensitive:Boolean){
        if(id<=0 || isSensitive || isPinned || slot !in defaults.indices)return
        if(!isAutoOrganizeEnabled() || isManual(id))return
        prefs.edit().putInt("group.$id",slot).putBoolean("manual.$id",false).apply()
    }
    fun remove(id:Long){
        if(id<=0)return
        prefs.edit().remove("group.$id").remove("manual.$id").apply()
    }
    companion object{const val COUNT=4}
}
