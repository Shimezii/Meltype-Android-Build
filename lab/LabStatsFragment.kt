// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.fragment.app.Fragment
import java.util.Locale

/**
 * In-app fragment inside MainActivity's NavController showing 52-key KeyUsage statistics and heatmap.
 */
class LabStatsFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val prefs = ctx.getSharedPreferences("lab01", Context.MODE_PRIVATE)
        val dark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val ink = if (dark) Color.rgb(231, 235, 241) else Color.rgb(28, 39, 52)
        val muted = if (dark) Color.rgb(173, 185, 201) else Color.rgb(85, 101, 118)
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(32))
        }
        column.addView(Switch(ctx).apply {
            text = "打鍵・候補選択とキー別の回数を記録"
            textSize = 16f
            minHeight = dp(50)
            setTextColor(ink)
            isChecked = prefs.getBoolean("stats", false)
            setOnCheckedChangeListener { _, v -> prefs.edit().putBoolean("stats", v).apply() }
        })
        column.addView(TextView(ctx).apply {
            text = "学習・統計は端末内だけで処理します。パスワード欄・学習禁止欄は除外します。"
            textSize = 13f
            setTextColor(muted)
            setPadding(0, dp(4), 0, dp(10))
        })

        val panel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        var showAll = false
        val showButton = Button(ctx).apply { isAllCaps = false; minHeight = dp(48) }
        column.addView(panel)

        fun refresh() {
            panel.removeAllViews()
            val layers = KeyUsage.LAYERS
            val keys = KeyUsage.KEYS
            val totals = keys.associateWith { key ->
                layers.sumOf { layer -> prefs.getLong(KeyUsage.preferenceKey(layer, "QWERTYKey$key"), 0L) }
            }
            val all = totals.values.sum()
            panel.addView(TextView(ctx).apply {
                text = "0.10からのQWERTY全キー接触回数：$all 回\n長押し・連打は接触ごとに1回。英字・数字・記号の物理キー位置を集計。"
                setTextColor(ink)
            })
            val ranked = keys.sortedByDescending { totals[it] ?: 0L }
            showButton.text = if (showAll) "上位10キーだけ表示" else "すべてのキーを表示（${keys.size}）"
            (showButton.parent as? ViewGroup)?.removeView(showButton)
            panel.addView(showButton)
            for (key in if (showAll) ranked else ranked.take(10)) {
                val count = totals[key] ?: 0L
                val details = layers.mapNotNull { layer ->
                    val v = prefs.getLong(KeyUsage.preferenceKey(layer, "QWERTYKey$key"), 0L)
                    if (v == 0L) null else KeyUsage.layerLabel(layer) + " " + v
                }.joinToString(" / ")
                val percent = if (all > 0) 100.0 * count / all else 0.0
                panel.addView(TextView(ctx).apply {
                    text = String.format(Locale.JAPAN, "%s：%d 回（%.1f%%）", KeyUsage.label(key), count, percent) +
                        if (details.isEmpty()) "" else "  [$details]"
                    textSize = 13f
                    setTextColor(ink)
                })
            }
            panel.addView(TextView(ctx).apply {
                text = "従来の打鍵・削除統計"
                textSize = 16f
                setTextColor(ink)
                setPadding(0, dp(10), 0, dp(4))
            })
            val n = prefs.getInt("strokes", 0)
            val d = prefs.getInt("deletes", 0)
            val ms = prefs.getLong("active", 0L)
            panel.addView(TextView(ctx).apply {
                text = "打鍵 $n   削除 $d   削除率 " + (100L * d / maxOf(1, n + d)) + "%\n連続入力中の概算 " +
                    (if (ms > 1000) (60000L * n / ms).toString() else "—") + " 打鍵/分"
                setTextColor(ink)
            })
            panel.addView(TextView(ctx).apply {
                text = "端末学習：" + LocalPrediction.status + "\n" + LabMetrics.summary()
                setTextColor(ink)
            })
            val choices=prefs.getLong("metric.choices",0L)
            val first=prefs.getLong("metric.first",0L)
            val corrected=prefs.getLong("metric.correction",0L)
            fun ratio(n:Long,d:Long)=if(d<=0L)"—" else String.format(Locale.JAPAN,"%.1f%%",100.0*n/d)
            panel.addView(TextView(ctx).apply {
                text = "候補選択の分析（明示選択・確定成功時）\n" +
                    "選択数：$choices　第1候補の選択：$first（"+ratio(first,choices)+"）\n"+
                    "校正候補を選んだ回数：$corrected（補正精度ではありません）"
                textSize=15f
                setTextColor(ink)
                setPadding(0,dp(14),0,dp(6))
            })
            panel.addView(TextView(ctx).apply {
                text="キー直後の削除割合（1.5秒以内の同一入力・10打鍵以上）\n打ち間違いの目安であり、実際の誤入力率ではありません。"
                textSize=13f
                setTextColor(muted)
            })
            for (row in listOf("qwertyuiop","asdfghjkl","zxcvbnm")) {
                val line=LinearLayout(ctx)
                for(c in row){
                    val total=prefs.getLong("metric.tap.$c",0L)
                    val back=prefs.getLong("metric.back.$c",0L)
                    val rate=if(total>=10) (100.0*back/total).coerceIn(0.0,100.0) else -1.0
                    line.addView(TextView(ctx).apply {
                        text="$c\n"+if(rate<0)"—" else String.format(Locale.JAPAN,"%.0f%%",rate)
                        gravity=17
                        textSize=11f
                        setTextColor(ink)
                        setBackgroundColor(if(rate<0) Color.TRANSPARENT else Color.argb(25+(rate*1.3).toInt(),220,80,65))
                        contentDescription="$c：$back / $total"
                    },LinearLayout.LayoutParams(0,dp(46),1f))
                }
                panel.addView(line)
            }
            panel.addView(TextView(ctx).apply {
                text="キー使用回数"
                setTextColor(ink)
                setPadding(0,dp(10),0,dp(4))
            })
            val peak = ('a'..'z').maxOf { prefs.getInt("heat$it", 0) }.coerceAtLeast(1)
            for (row in listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")) {
                val line = LinearLayout(ctx)
                for (c in row) {
                    val v = prefs.getInt("heat$c", 0)
                    line.addView(TextView(ctx).apply {
                        text = "$c\n$v"
                        gravity = 17
                        textSize = 12f
                        setBackgroundColor(Color.argb(20 + (150L * v / peak).toInt(), 50, 150, 210))
                        setTextColor(ink)
                    }, LinearLayout.LayoutParams(0, dp(46), 1f))
                }
                panel.addView(line)
            }
        }
        showButton.setOnClickListener { showAll = !showAll; refresh() }
        refresh()
        column.addView(Button(ctx).apply {
            text = "統計を更新"
            isAllCaps = false
            minHeight = dp(48)
            setOnClickListener { refresh() }
        })
        column.addView(Button(ctx).apply {
            text = "タップ学習と統計を消去"
            isAllCaps = false
            minHeight = dp(48)
            setOnClickListener {
                AlertDialog.Builder(ctx)
                    .setMessage("タップ位置の学習と打鍵統計を消去しますか？")
                    .setNegativeButton("キャンセル", null)
                    .setPositiveButton("消去") { _, _ ->
                        val edit = prefs.edit()
                        prefs.all.keys.filter {
                            it.startsWith("press.v1.") || it.startsWith("heat") || it.startsWith("metric.") ||
                                it.matches(Regex("k[0-9][a-z][xy]?")) || it in listOf("active", "strokes", "deletes")
                        }.forEach { edit.remove(it) }
                        edit.apply()
                        LabMetrics.clear()
                        refresh()
                    }
                    .show()
            }
        })
        return ScrollView(ctx).apply {
            isFillViewport = true
            addView(column)
        }
    }
}
