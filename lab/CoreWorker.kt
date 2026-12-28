// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.RejectedExecutionException
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** One isolated child per IME. Only the most recent composition may publish. */
class CoreWorker(context: Context) {
    private val binary=File(context.applicationInfo.nativeLibraryDir,"liblabcore.so")
    private val serial=Executors.newSingleThreadExecutor()
    private val main=Handler(Looper.getMainLooper())
    private val generation=AtomicLong()
    // Accessed only on the serial worker. Failed native processes may recover on later input.
    private val backoff=RetryBackoff()
    private var process:Process?=null
    private var read:java.io.BufferedReader?=null
    private var write:java.io.BufferedWriter?=null

    fun shutdown(){
        stop()
        serial.shutdown()
    }
    fun invalidate(){ generation.incrementAndGet() }
    fun stop(){
        invalidate()
        enqueue { close() }
    }
    private fun close(){
        runCatching { process?.destroyForcibly() }
        runCatching { write?.close() }
        runCatching { read?.close() }
        process=null
        read=null
        write=null
    }
    private fun enqueue(task:()->Unit) {
        if(!serial.isShutdown) try { serial.execute { task() } } catch(_:RejectedExecutionException) { }
    }
    fun request(raw:String, reply:(String)->Unit){
        invalidate()
        if(serial.isShutdown || raw.length !in 3..48 || raw.any { it !in 'a'..'z' })return
        val id=generation.get()
        enqueue {
            if(generation.get()!=id || !backoff.ready(SystemClock.elapsedRealtime()))return@enqueue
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
                    if(generation.get()!=id)return@enqueue
                    write!!.apply { write(raw); newLine(); flush() }
                    val answer=checkNotNull(read!!.readLine())
                    check(answer.length in 1..72 && answer.none { it.isISOControl() })
                    backoff.success()
                    main.post { if(generation.get()==id)runCatching { reply(answer) } }
                } finally { timeout.cancel(false) }
            } catch(_:Exception) {
                backoff.failure(SystemClock.elapsedRealtime())
                close()
            }
        }
    }
    private companion object {
        val timer=Executors.newSingleThreadScheduledExecutor()
    }
}
