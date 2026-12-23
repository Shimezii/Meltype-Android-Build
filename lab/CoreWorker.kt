// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** One isolated child per IME. Only the most recent composition may publish. */
class CoreWorker(context: Context) {
    private val binary=File(context.applicationInfo.nativeLibraryDir,"liblabcore.so")
    private val serial=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    @Volatile private var generation=0L
    @Volatile private var failed=false
    private var process:Process?=null
    private var read:java.io.BufferedReader?=null
    private var write:java.io.BufferedWriter?=null

    fun shutdown(){
        stop()
        serial.shutdown()
    }
    fun invalidate(){ generation++ }
    fun stop(){
        invalidate()
        if(!serial.isShutdown)serial.execute { close() }
    }
    private fun close(){
        runCatching { process?.destroyForcibly() }
        process=null
        read=null
        write=null
    }
    fun request(raw:String, reply:(String)->Unit){
        invalidate()
        if(serial.isShutdown || failed || raw.length !in 3..48 || raw.any { it !in 'a'..'z' })return
        val id=generation
        serial.execute {
            if(failed || generation!=id)return@execute
            try {
                val cold=process==null
                val p=process ?: ProcessBuilder(binary.absolutePath)
                    .redirectError(ProcessBuilder.Redirect.to(File("/dev/null"))).start().also { process=it }
                val timeout=timer.schedule({ runCatching { p.destroyForcibly() }; Unit },
                    if(cold) 12000L else 2000L,TimeUnit.MILLISECONDS)
                try {
                    if(cold){
                        read=p.inputStream.bufferedReader(Charsets.UTF_8)
                        write=p.outputStream.bufferedWriter(Charsets.UTF_8)
                        check(read!!.readLine()=="ready")
                    }
                    if(generation!=id)return@execute
                    write!!.apply { write(raw); newLine(); flush() }
                    val answer=checkNotNull(read!!.readLine())
                    if(answer!="-" && answer.length in 1..72 && answer.none { it.isISOControl() }){
                        main.post { if(generation==id)runCatching { reply(answer) } }
                    }
                } finally { timeout.cancel(false) }
            } catch(_:Exception) {
                failed=true
                close()
            }
        }
    }
    private companion object {
        val timer=Executors.newSingleThreadScheduledExecutor()
    }
}
