// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import java.util.concurrent.Executors

/** A read-only index, generated using upstream WordJudge. No native code in the IME. */
object Detector {
    private val worker=Executors.newSingleThreadExecutor()
    @Volatile private var status=0
    @Volatile private var english=EnglishIndex(emptyList())
    fun state()=status
    @Synchronized fun start(context: Context) {
        if(status!=0)return
        val app=context.applicationContext
        status=1
        worker.execute {
            val words=runCatching {
                app.assets.open("lab/english.txt").bufferedReader().useLines { it.toList() }
            }.getOrNull()
            if(words.isNullOrEmpty())status=-1
            else { english=EnglishIndex(words); status=2 }
        }
    }
    fun contains(raw:String)=english.contains(raw.lowercase())
    fun predict(raw:String,prefix:Boolean,typo:Boolean)=english.predict(raw,prefix,typo)
}
