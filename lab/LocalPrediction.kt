// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** One process-wide model. Disk and Keystore operations never run on the input thread. */
object LocalPrediction {
    private const val alias="sumire_lab_prediction_v1"
    private val io=Executors.newSingleThreadExecutor()
    @Volatile private var model=AdaptiveLexicon()
    @Volatile private var started=false
    @Volatile private var generation=0
    // Guarded by this; queued writes coalesce already queued learning updates.
    private var saveQueued=false
    // No personal text is exposed in status or production logs.
    @Volatile var status="未起動"
        private set
    private fun file(context:Context)=AtomicFile(File(context.noBackupFilesDir,"lab_prediction.v1"))
    private fun key(create:Boolean):SecretKey {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias,null) as? SecretKey)?.let { return it }
        check(create)
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply{
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    @Synchronized fun start(context:Context){
        if(started)return
        started=true
        status="読み込み中"
        val app=context.applicationContext
        val token=generation
        io.execute {
            val loaded=runCatching {
                val bytes=file(app).readFully()
                require(bytes.size in 29..262200)
                val cipher=Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE,key(false),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
                AdaptiveLexicon.decode(cipher.doFinal(bytes,12,bytes.size-12))
            }
            synchronized(this){
                if(token==generation){
                    loaded.getOrNull()?.let{model=it}
                    status=if(loaded.isSuccess)"復元済み" else if(!file(app).baseFile.exists())"学習データなし" else "復元失敗"
                }
            }
        }
    }
    fun suggest(reading:String,raw:String,previous:String,typo:Boolean)=
        model.suggest(reading,raw,previous,typo)
    fun next(previous:String)=model.next(previous)
    @Synchronized fun learn(context:Context,reading:String,raw:String,word:String,previous:String){
        start(context)
        val app=context.applicationContext
        val token=generation
        io.execute {
            synchronized(this){
                if(token!=generation)return@execute
                model.learn(reading,raw,word,previous)
                if(!saveQueued){
                    saveQueued=true
                    // FIFO: previously queued learns run before this snapshot is saved.
                    io.execute { save(app,token) }
                }
            }
        }
    }
    private fun save(app:Context,token:Int){
        val snapshot=synchronized(this){
            if(token!=generation)return
            saveQueued=false
            model
        }
        runCatching {
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE,key(true))
            require(cipher.iv.size==12)
            val encrypted=cipher.iv+cipher.doFinal(snapshot.encode())
            val dest=file(app)
            val stream=dest.startWrite()
            try{stream.write(encrypted);dest.finishWrite(stream)}
            catch(e:Exception){dest.failWrite(stream);throw e}
        }.onSuccess { if(token==generation)status="保存済み" }
         .onFailure { if(token==generation)status="保存失敗" }
    }
    @Synchronized fun clear(context:Context){
        generation++
        saveQueued=false
        model=AdaptiveLexicon()
        status="消去済み"
        started=true
        val app=context.applicationContext
        io.execute {
            runCatching { file(app).delete() }
            runCatching { KeyStore.getInstance("AndroidKeyStore").apply{load(null)}.deleteEntry(alias) }
        }
    }
}
