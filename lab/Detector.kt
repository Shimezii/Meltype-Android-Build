// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import java.util.concurrent.Executors

/** A read-only index, generated using upstream WordJudge. No native code in the IME. */
object Detector {
    private val worker=Executors.newSingleThreadExecutor()
    @Volatile private var status=0
    @Volatile private var english:Set<String> = emptySet()
    fun state()=status
    @Synchronized fun start(context: Context) {
        if(status!=0)return
        val app=context.applicationContext
        status=1
        worker.execute {
            val words=runCatching {
                app.assets.open("lab/english.txt").bufferedReader().useLines { it.toHashSet() }
            }.getOrNull()
            if(words.isNullOrEmpty())status=-1
            else { english=words; status=2 }
        }
    }
    fun contains(raw:String)=raw.lowercase() in english
}
