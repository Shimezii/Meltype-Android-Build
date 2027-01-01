// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.DialogInterface
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.Editable
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.kazumaproject.markdownhelperkeyboard.gemma.GemmaTranslationManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface LocalTextEntryPoint {
    fun gemmaTranslationManager(): GemmaTranslationManager
}

/** Explicit, on-device text operations; no automatic reading of editor or clipboard. */
class LocalTextDialog : DialogFragment() {
    private var generation: Job? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val ctx = requireContext()
        val pad = (16 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            isSaveEnabled = false
        }
        fun add(view: android.view.View) = box.addView(view, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        add(TextView(ctx).apply {
            text = "文字数はモデル不要で即時計測します。AI操作は設定で有効化した汎用モデルを使用します（端末内処理）。"
        })
        val mode = Spinner(ctx).apply {
            contentDescription = "文章操作の種類"
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_item,
                (0 until TextActions.size()).map { TextActions.title(it) }).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
        }
        add(mode)
        val source = EditText(ctx).apply {
            hint = "処理する文章（最大4,000文字）"
            minLines = 3
            maxLines = 8
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            filters = arrayOf(InputFilter.LengthFilter(TextActions.MAX_INPUT))
            isSaveEnabled = false
        }
        add(source)
        val sourceCount = TextView(ctx).apply { text = TextMeasure.summary("") }
        add(sourceCount)
        source.addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {
                sourceCount.text=TextMeasure.summary(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s:Editable?) {}
        })
        val status = TextView(ctx).apply { text = "実行するまで文章はAIに渡されません。" }
        add(status)
        val result = TextView(ctx).apply {
            setTextIsSelectable(true)
            isSaveEnabled = false
            minLines = 2
        }
        add(result)
        val resultCount = TextView(ctx).apply { text = TextMeasure.summary("") }
        add(resultCount)
        val copy = Button(ctx).apply {
            text = "結果をコピー"
            isEnabled = false
            setOnClickListener {
                if (result.text.isNotBlank()) {
                    val copied = runCatching {
                        checkNotNull(ctx.getSystemService(ClipboardManager::class.java))
                            .setPrimaryClip(ClipData.newPlainText("AI文章操作", result.text))
                    }.isSuccess
                    status.text = if (copied) "コピーしました" else "コピーできませんでした"
                }
            }
        }
        add(copy)
        val scroll = ScrollView(ctx).apply { addView(box); isSaveEnabled = false }
        val dialog = AlertDialog.Builder(ctx)
            .setTitle("文章ツール")
            .setView(scroll)
            .setNegativeButton("閉じる", null)
            .setPositiveButton("実行", null)
            .create()
        dialog.setOnShowListener {
            val run = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            run.setOnClickListener {
                if (generation?.isActive == true) return@setOnClickListener
                val input = source.text.toString()
                if (input.isBlank()) {
                    source.error = "文章を入力してください"
                    return@setOnClickListener
                }
                val index = mode.selectedItemPosition.coerceIn(0, TextActions.size()-1)
                result.text = ""
                resultCount.text = TextMeasure.summary("")
                copy.isEnabled = false
                mode.isEnabled = false
                source.isEnabled = false
                run.isEnabled = false
                status.text = "端末内AIで処理中…（閉じると中断）"
                generation = lifecycleScope.launch {
                    try {
                        val manager = EntryPointAccessors.fromApplication(ctx.applicationContext, LocalTextEntryPoint::class.java)
                            .gemmaTranslationManager()
                        val output = manager.runCustomPrompt(input, TextActions.title(index), TextActions.instruction(index))
                        coroutineContext.ensureActive()
                        val reviewed = output.trim()
                        if(index==1 && !TextMeasure.safeProofread(input,reviewed)){
                            result.text=reviewed
                            resultCount.text=TextMeasure.summary(reviewed)
                            copy.isEnabled=false
                            status.text="数値・URLの変更または空の結果を検出しました。原文と照合してください。"
                            return@launch
                        }
                        result.text = reviewed
                        resultCount.text=TextMeasure.summary(reviewed)
                        copy.isEnabled = result.text.isNotBlank()
                        status.text = if (copy.isEnabled) "結果を確認してコピーしてください。" else "AIから結果が返りませんでした。"
                    } catch (_: TimeoutCancellationException) {
                        status.text = "処理がタイムアウトしました。モデルや文章の長さを確認してください。"
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        status.text = "処理できませんでした。汎用AIモデルの有効化・対応形式・空きメモリを確認してください。"
                    } finally {
                        if (dialog.isShowing) {
                            source.isEnabled = true
                            mode.isEnabled = true
                            run.isEnabled = true
                        }
                    }
                }
            }
        }
        return dialog
    }

    override fun onDismiss(dialog: DialogInterface) {
        generation?.cancel()
        super.onDismiss(dialog)
    }

    override fun onDestroyView() {
        generation?.cancel()
        super.onDestroyView()
    }

    companion object { const val TAG = "lab_local_text_dialog" }
}
