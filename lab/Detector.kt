// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.util.concurrent.Executors

/** Only :judge loads the native runtime. Neither its startup nor a call blocks the IME. */
class JudgeProvider: ContentProvider() {
    override fun onCreate()=true
    @Synchronized override fun call(method:String,arg:String?,extras:Bundle?):Bundle {
        require(method=="word" && arg!=null && arg.length in 3..24 && arg.all { it in 'a'..'z' })
        return Bundle().apply { putInt("vote", Mel.classify(arg)) }
    }
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,
        selectionArgs:Array<out String>?,sortOrder:String?):Cursor?=null
    override fun getType(uri:Uri):String?=null
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
    override fun insert(uri:Uri,values:ContentValues?):Uri?=null
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
}

object Detector {
    private val worker=Executors.newSingleThreadExecutor()
    @Volatile private var status=0
    fun state()=status
    @Synchronized fun start(context:Context) {
        if(status!=0)return
        status=1
        request(context.applicationContext,"google") {}
    }
    fun request(context:Context,word:String,reply:(Boolean)->Unit) {
        if(status<0 || word.length !in 3..24 || word.any { it !in 'a'..'z' })return
        worker.execute {
            if(status<0)return@execute
            val vote=runCatching {
                val uri=Uri.parse("content://"+context.packageName+".judge")
                context.contentResolver.call(uri,"word",word,null)?.getInt("vote",-1) ?: -1
            }.getOrDefault(-1)
            status=if(vote<0) -1 else 2
            if(vote>=0)reply(vote==1)
        }
    }
}
