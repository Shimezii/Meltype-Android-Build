// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputFilter
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.kazumaproject.core.data.clipboard.ClipboardItem
import com.kazumaproject.markdownhelperkeyboard.clipboard_history.database.ItemType
import com.kazumaproject.markdownhelperkeyboard.repository.ClipboardHistoryRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ClipboardSearchEntryPoint {
    fun clipboardHistoryRepository(): ClipboardHistoryRepository
}

/** Search an existing history only on request. No clipboard monitoring, additional storage or editor insertion. */
class ClipboardSearchDialog : DialogFragment() {
    private var search:Job?=null
    private var copying:Job?=null
    override fun onCreateDialog(savedInstanceState:Bundle?):Dialog {
        val ctx=requireContext()
        val pad=(16*resources.displayMetrics.density).toInt()
        val root=LinearLayout(ctx).apply { orientation=LinearLayout.VERTICAL;setPadding(pad,pad,pad,pad);isSaveEnabled=false }
        val query=EditText(ctx).apply {
            hint="検索語（複数語は空白区切り）";setSingleLine()
            filters=arrayOf(InputFilter.LengthFilter(128))
            imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            isSaveEnabled=false
        }
        root.addView(query)
        val status=TextView(ctx).apply { text="履歴の本文を端末内で検索します。画像は対象外です。" }
        root.addView(status)
        val results=LinearLayout(ctx).apply { orientation=LinearLayout.VERTICAL;isSaveEnabled=false }
        root.addView(ScrollView(ctx).apply { addView(results);isSaveEnabled=false })
        val dialog=AlertDialog.Builder(ctx).setTitle("クリップボード全文検索").setView(root)
            .setNegativeButton("閉じる",null).setPositiveButton("検索",null).create()
        dialog.setOnShowListener {
            dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            val run=dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            run.setOnClickListener {
                val needle=query.text.toString()
                if(needle.isBlank()){query.error="検索語を入力してください";return@setOnClickListener}
                search?.cancel();copying?.cancel();results.removeAllViews()
                status.text="検索中…"
                search=lifecycleScope.launch {
                    try {
                        val repo=EntryPointAccessors.fromApplication(ctx.applicationContext,ClipboardSearchEntryPoint::class.java).clipboardHistoryRepository()
                        var count=0
                        for(item in repo.getHistorySnapshot()){
                            coroutineContext.ensureActive()
                            if(item.itemType!=ItemType.TEXT)continue
                            val body=repo.getFullText(item)
                            if(!withContext(Dispatchers.Default){ClipboardSearch.matches(needle,body)})continue
                            count++
                            if(count>50)continue
                            results.addView(Button(ctx).apply {
                                text=body.take(180)+(if(body.length>180)"…" else "")
                                isAllCaps=false
                                setOnClickListener {
                                    copying?.cancel()
                                    copying=lifecycleScope.launch {
                                        try {
                                            val fresh=repo.getFullContentById(item.id)
                                            coroutineContext.ensureActive()
                                            if(fresh is ClipboardItem.Text){
                                                checkNotNull(ctx.getSystemService(ClipboardManager::class.java))
                                                    .setPrimaryClip(ClipData.newPlainText("履歴",fresh.text))
                                                status.text="コピーしました。"
                                            }else status.text="履歴が削除されています。"
                                        }catch(c:CancellationException){throw c}
                                         catch(_:Exception){status.text="コピーできませんでした。"}
                                    }
                                }
                            })
                        }
                        status.text="一致：$count 件"+(if(count>50)"（先頭50件を表示）" else "")+"。選ぶとコピーします。"
                    }catch(c:CancellationException){throw c}
                     catch(_:Exception){status.text="検索できませんでした。"}
                }
            }
        }
        return dialog
    }
    override fun onDismiss(dialog:DialogInterface){search?.cancel();copying?.cancel();super.onDismiss(dialog)}
    override fun onDestroyView(){search?.cancel();copying?.cancel();super.onDestroyView()}
}
