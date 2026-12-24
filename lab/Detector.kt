// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import java.util.concurrent.Executors

/** A read-only index, generated using upstream WordJudge. No native code in the IME. */
object Detector {
    private val worker=Executors.newSingleThreadExecutor()
    @Volatile private var status=0
    @Volatile private var english=EnglishIndex(emptyList())
    @Volatile private var readingIndex=ReadingIndex(emptyList())
    @Volatile private var readingStatus=0
    fun state()=status
    fun readingState()=readingStatus
    fun readings(input:String)=readingIndex.suggest(input)
    fun readingsExact(input:String)=readingIndex.suggestExact(input)
    fun readingsWeak(input:String)=readingIndex.suggestWeak(input)
    fun hasReading(input:String)=readingIndex.suggest(input).isNotEmpty()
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
            readingStatus=1
            val loaded=runCatching {
                app.assets.open("lab/english-readings.tsv").bufferedReader().useLines { ReadingIndex(it.toList()) }
            }.getOrNull()
            if(loaded==null || loaded.size()==0)readingStatus=-1
            else { readingIndex=loaded; readingStatus=2 }
        }
    }
    fun contains(raw:String)=english.contains(raw.lowercase())
    fun predict(raw:String,prefix:Boolean,typo:Boolean)=english.predict(raw,prefix,typo)
}

