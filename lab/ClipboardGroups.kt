// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context

/** Group labels, manual/auto flags and item IDs only; clipboard contents stay in Sumire's existing history. */
class ClipboardGroups(private val context:Context){
    private val prefs=context.getSharedPreferences("lab_clip_groups",Context.MODE_PRIVATE)
    private val labPrefs=context.getSharedPreferences("lab01",Context.MODE_PRIVATE)
    private val legacyDefaults=listOf("よく使う","連絡先","定型文","その他")
    private val autoDefaults=listOf("リンク・連絡先","コード・数字・型番","文章・メモ","その他")
    private fun fallbackName(slot:Int):String=if(isAutoOrganizeEnabled()) autoDefaults[slot] else legacyDefaults[slot]
    fun name(slot:Int):String=prefs.getString("name.$slot",null)?.takeIf{it.isNotBlank()}?:fallbackName(slot)
    fun rename(slot:Int,value:String){if(slot in 0 until COUNT)prefs.edit().putString("name.$slot",value.trim().take(24)).apply()}
    fun group(id:Long):Int=prefs.getInt("group.$id",-1).takeIf{it in 0 until COUNT}?:-1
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
        if(slot in 0 until COUNT){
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
        if(id<=0 || isSensitive || isPinned || slot !in 0 until COUNT)return
        if(!isAutoOrganizeEnabled() || isManual(id))return
        prefs.edit().putInt("group.$id",slot).putBoolean("manual.$id",false).commit()
    }
    fun remove(id:Long){
        if(id<=0)return
        prefs.edit().remove("group.$id").remove("manual.$id").apply()
    }
    companion object{const val COUNT=4}
}
