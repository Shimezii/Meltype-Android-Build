// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context

/** Group labels and item IDs only; clipboard contents stay in Sumire's existing history. */
class ClipboardGroups(context:Context){
    private val prefs=context.getSharedPreferences("lab_clip_groups",Context.MODE_PRIVATE)
    private val defaults=listOf("よく使う","連絡先","定型文","その他")
    fun name(slot:Int):String=prefs.getString("name.$slot",defaults[slot])?.takeIf{it.isNotBlank()}?:defaults[slot]
    fun rename(slot:Int,value:String){if(slot in defaults.indices)prefs.edit().putString("name.$slot",value.trim().take(24)).apply()}
    fun group(id:Long):Int=prefs.getInt("group.$id",-1).takeIf{it in defaults.indices}?:-1
    fun assign(id:Long,slot:Int){
        if(id<=0)return
        val editor=prefs.edit()
        if(slot in defaults.indices)editor.putInt("group.$id",slot) else editor.remove("group.$id")
        editor.apply()
    }
    companion object{const val COUNT=4}
}
