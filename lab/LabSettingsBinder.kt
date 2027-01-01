// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import android.app.AlertDialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import androidx.preference.PreferenceScreen
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat

/**
 * Integrates all Lab settings directly into upstream Sumire's single settings screen (MainActivity),
 * keeping all Lab keys in "lab01" SharedPreferences without duplicating upstream controls.
 */
object LabSettingsBinder {
    private const val MARKER_KEY = "lab_integrated_marker_v17"

    fun ensureMigrated(context: Context) {
        val app = context.applicationContext
        val lab = app.getSharedPreferences("lab01", Context.MODE_PRIVATE)
        val upstream = PreferenceManager.getDefaultSharedPreferences(app)
        LabSettingsMigration.migrate(prefStore(lab), prefStore(upstream))
    }

    private fun prefStore(sp: SharedPreferences): LabSettingsMigration.Store =
        object : LabSettingsMigration.Store {
            override fun contains(key: String): Boolean = sp.contains(key)
            override fun getBoolean(key: String, def: Boolean): Boolean = sp.getBoolean(key, def)
            override fun getInt(key: String, def: Int): Int = sp.getInt(key, def)
            override fun putBoolean(key: String, value: Boolean) {
                sp.edit().putBoolean(key, value).apply()
            }
            override fun putInt(key: String, value: Int) {
                sp.edit().putInt(key, value).apply()
            }
        }

    fun attachHomeQuickTools(context: Context, container: LinearLayout) {
        if (container.findViewWithTag<android.view.View>("lab_home_quick_tools") != null) return
        ensureMigrated(context)
        val density = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        fun attrColor(attr: Int, fallback: Int): Int {
            val tv = TypedValue()
            return if (context.theme.resolveAttribute(attr, tv, true)) {
                if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
            } else fallback
        }

        val box = LinearLayout(context).apply {
            tag = "lab_home_quick_tools"
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        box.addView(TextView(context).apply {
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                .getOrNull()?.removeSuffix("-lab")
            text = if (version.isNullOrBlank()) "Sumire Lab" else "Sumire Lab $version"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(attrColor(androidx.appcompat.R.attr.colorPrimary, 0xFF245896.toInt()))
            setPadding(0, 0, 0, dp(8))
        })
        box.addView(Button(context).apply {
            text = "入力方法を切り替える"
            isAllCaps = false
            minHeight = dp(48)
            setOnClickListener {
                context.getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        box.addView(EditText(context).apply {
            hint = "ここで入力を試す"
            isSaveEnabled = false
            contentDescription = "Lab input"
            minHeight = dp(48)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
        })
        container.addView(box)
    }

    private fun hideNonQwertyPreferences(fragmentName: String, screen: PreferenceScreen) {
        val keysToHide = when (fragmentName) {
            "InputFlickPreferenceFragment" -> listOf(
                "flick_sensitivity_preference",
                "flick_input_only_preference",
                "flick_threshold_shape_preference",
                "setting_route_sumire_preferences",
                "setting_route_custom_keyboard_preferences",
            )
            "AdvancedPreferenceFragment" -> listOf(
                "setting_route_kana_preferences",
                "setting_route_sumire_preferences",
                "setting_route_custom_keyboard_preferences",
            )
            else -> emptyList()
        }
        for (k in keysToHide) {
            screen.findPreference<Preference>(k)?.isVisible = false
        }
        if (keysToHide.isNotEmpty()) {
            for (i in 0 until screen.preferenceCount) {
                val pref = screen.getPreference(i)
                if (pref is PreferenceCategory) {
                    var anyVisible = false
                    for (j in 0 until pref.preferenceCount) {
                        if (pref.getPreference(j).isVisible) {
                            anyVisible = true
                            break
                        }
                    }
                    if (!anyVisible) pref.isVisible = false
                }
            }
        }
    }

    fun attach(fragment: PreferenceFragmentCompat, screen: PreferenceScreen?) {
        val ctx = fragment.context ?: return
        val prefScreen = screen ?: return
        val name = fragment::class.java.simpleName
        hideNonQwertyPreferences(name, prefScreen)
        if (prefScreen.findPreference<Preference>(MARKER_KEY) != null) return
        if (fragment.arguments?.getBoolean("legacy_search_result_mode",false) == true) return
        ensureMigrated(ctx)
        val prefs = ctx.getSharedPreferences("lab01", Context.MODE_PRIVATE)
        when (name) {
            "AiConversionPreferenceFragment" -> bindAi(fragment, ctx, prefScreen, prefs)
            "CandidateConversionPreferenceFragment" -> bindConversionAndLearning(ctx, prefScreen, prefs)
            "DictionaryPreferenceFragment" -> bindDictionary(ctx, prefScreen, prefs)
            "ClipboardShortcutPreferenceFragment" -> bindClipboard(fragment, ctx, prefScreen, prefs)
            "KeyboardDisplayPreferenceFragment" -> bindLayout(ctx, prefScreen, prefs)
        }
        // Search/deep-link destinations must remain visible. Only collapse static controls on
        // normal visits, after the upstream fragment has configured its own visibility.
        if (fragment.arguments?.isEmpty != false) simplifyUpstream(ctx, name, prefScreen)

    }

    private data class FoldState(var open:Boolean, var condition:Boolean)
    private val foldStates = java.util.Collections.synchronizedMap(java.util.WeakHashMap<Preference,FoldState>())

    // Upstream can change conditional visibility after binding (e.g. Nazuna on resume).
    // Keep that condition independent from the user's temporary expanded/collapsed view.
    fun setConditionVisibility(pref: Preference, visible: Boolean) {
        val state = foldStates[pref]
        if (state == null) pref.isVisible = visible
        else {
            state.condition = visible
            pref.isVisible = state.open && visible
        }
    }

    /** Collapsing only changes visibility, never stored values or underlying click handlers. */
    private fun foldRows(ctx: Context, cat: PreferenceCategory, key: String, title: String, rows: List<Preference>) {
        if (rows.isEmpty() || cat.findPreference<Preference>(key) != null) return
        val active = rows.filter { it.isVisible }
        if (active.isEmpty()) return
        var expanded = false
        // Put the toggle immediately after all primary items, with its children after it.
        val primary = categoryRows(cat).filter { it !in active }
        val lastOrder = primary.map { it.order }.filter { it < Int.MAX_VALUE - 1024 }.maxOrNull() ?: 0
        val foldOrder = lastOrder + 1
        active.forEachIndexed { index, pref -> pref.order = foldOrder + index + 1 }
        cat.addPreference(Preference(ctx).apply {
            this.key = key
            this.title = title
            order = foldOrder
            isPersistent = false
            isIconSpaceReserved = false
            summary = "${active.size} 項目を表示"
            setOnPreferenceClickListener {
                expanded = !expanded
                active.forEach { pref ->
                    val state = foldStates[pref] ?: return@forEach
                    state.open = expanded
                    pref.isVisible = expanded && state.condition
                }
                summary = if (expanded) "閉じる" else "${active.size} 項目を表示"
                true
            }
        })
        active.forEach { pref ->
            foldStates[pref] = FoldState(open=false, condition=pref.isVisible)
            pref.isVisible = false
        }
    }

    private fun categoryRows(cat: PreferenceCategory): List<Preference> =
        (0 until cat.preferenceCount).map { cat.getPreference(it) }

    private fun simplifyUpstream(ctx: Context, name: String, screen: PreferenceScreen) {
        val keys = when(name) {
            "CandidateConversionPreferenceFragment" -> setOf(
                "setting_route_optimization", "setting_route_conversion_engine",
                "setting_route_canonical_settings_engine_candidates",
                "setting_route_canonical_settings_engine_live",
                "setting_route_canonical_settings_engine_prediction",
                "setting_route_canonical_settings_engine_search",
                "setting_route_canonical_settings_theme_text")
            "KeyboardDisplayPreferenceFragment" -> setOf(
                "setting_route_canonical_settings_common_candidates",
                "setting_route_canonical_settings_common_editing",
                "setting_route_canonical_settings_common_selection",
                "setting_route_canonical_settings_common_size",
                "setting_route_canonical_settings_theme_background",
                "setting_route_canonical_settings_theme_corners",
                "setting_route_canonical_settings_theme_effects",
                "setting_route_canonical_settings_theme_text")
            "NazunaPreferenceFragment" -> setOf("joint_ime_reranker_threads_preference",
                "joint_ime_reranker_max_candidates_preference")
            "ZenzPreferenceFragment" -> setOf("enable_zenz_right_context_preference",
                "zenz_debounce_time_preference", "zenz_maximum_letter_count_preference",
                "zenz_maximum_context_count_preference", "zenz_maximum_thread_count_preference")
            else -> emptySet()
        }
        if (keys.isEmpty()) return
        for (i in 0 until screen.preferenceCount) {
            val cat = screen.getPreference(i) as? PreferenceCategory ?: continue
            if (cat.key == MARKER_KEY) continue
            val rows = categoryRows(cat).filter { it.key in keys }
            if (rows.size >= 2) foldRows(ctx, cat, "lab_ui_upstream_details_$i", "詳細設定", rows)
        }
    }

    private fun addGroupProfile(ctx: Context, cat: PreferenceCategory, prefs: SharedPreferences,
                                key: String, title: String, keys: List<String>, description: String) {
        val labels = arrayOf("オフ", "標準", "個別設定")
        fun state() = SettingsGroup.state(keys) { prefs.getBoolean(it,true) }
        fun currentSummary() = labels[state()] + "・" + description + if (state() == SettingsGroup.CUSTOM) "（詳細設定で調整）" else ""
        cat.addPreference(Preference(ctx).apply {
            this.key = key
            this.title = title
            isPersistent = false
            isIconSpaceReserved = false
            summary = currentSummary()
            order = if (key == "lab_ui_english_group") -20 else -19
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx).setTitle(title)
                    .setSingleChoiceItems(labels.copyOfRange(0,2), state().takeIf { it != SettingsGroup.CUSTOM } ?: -1) { dialog, choice ->
                        val changes = SettingsGroup.updates(keys, choice)
                        val editor = prefs.edit()
                        changes.forEach { (k,v) -> editor.putBoolean(k,v) }
                        editor.apply()
                        changes.forEach { (k,v) -> cat.findPreference<SwitchPreferenceCompat>("lab_ui_$k")?.isChecked = v }
                        summary = currentSummary()
                        dialog.dismiss()
                    }
                    .setNegativeButton("キャンセル", null)
                    .show()
                true
            }
        })
        // Update the derived state even if individual switches are used.
        keys.forEach { k ->
            cat.findPreference<SwitchPreferenceCompat>("lab_ui_$k")?.let { sw ->
                sw.setOnPreferenceChangeListener { _, value ->
                    prefs.edit().putBoolean(k,value as Boolean).apply()
                    cat.findPreference<Preference>(key)?.summary = currentSummary()
                    true
                }
            }
        }
    }

    private fun addCategory(ctx: Context, screen: PreferenceScreen, title: String, order: Int, markFirst: Boolean): PreferenceCategory {
        val cat = PreferenceCategory(ctx).apply {
            if (markFirst) key = MARKER_KEY
            this.title = title
            this.order = order
            isIconSpaceReserved = false
        }
        screen.addPreference(cat)
        return cat
    }

    private fun addSwitch(
        ctx: Context,
        cat: PreferenceCategory,
        prefs: SharedPreferences,
        key: String,
        title: String,
        default: Boolean,
        summary: String? = null,
    ) {
        val sw = SwitchPreferenceCompat(ctx).apply {
            this.key = "lab_ui_$key"
            this.title = title
            if (summary != null) this.summary = summary
            isPersistent = false
            isIconSpaceReserved = false
            isChecked = prefs.getBoolean(key, default)
            setOnPreferenceChangeListener { _, v ->
                prefs.edit().putBoolean(key, v as Boolean).apply()
                true
            }
        }
        cat.addPreference(sw)
    }

    private fun addSlider(
        ctx: Context,
        cat: PreferenceCategory,
        prefs: SharedPreferences,
        key: String,
        title: String,
        min: Int,
        max: Int,
        default: Int,
        summary: String? = null,
    ) {
        val sb = SeekBarPreference(ctx).apply {
            this.key = "lab_ui_$key"
            this.title = title
            if (summary != null) this.summary = summary
            isPersistent = false
            isIconSpaceReserved = false
            this.min = min
            this.max = max
            showSeekBarValue = true
            value = prefs.getInt(key, default).coerceIn(min, max)
            setOnPreferenceChangeListener { _, v ->
                val n = (v as Int).coerceIn(min, max)
                prefs.edit().putInt(key, n).apply()
                true
            }
        }
        cat.addPreference(sb)
    }

    private fun bindAi(fragment: PreferenceFragmentCompat, ctx: Context, screen: PreferenceScreen, prefs: SharedPreferences) {
        val cat = addCategory(ctx, screen, "文章ツール・日英判定", -10, true)
        addSwitch(ctx, cat, prefs, "selectedTextTools", "選択した文章の文字数・校正", true,
            "入力欄で文章を選択すると文字数の確認ができます。校正して置換は汎用AIが利用可能な場合のみ表示します。")
        val modes = arrayOf("オフ", "候補表示のみ", "入力欄にも反映")
        fun coreMode() = SettingsGroup.coreMode(prefs.getBoolean("core",false),prefs.getBoolean("realtime",true))
        cat.addPreference(Preference(ctx).apply {
            key = "lab_ui_core_mode"
            title = "日英自動判定（Meltype）"
            summary = modes[coreMode()]
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx).setTitle(title)
                    .setSingleChoiceItems(modes,coreMode()) { dialog, choice ->
                        val editor = prefs.edit()
                        SettingsGroup.coreUpdates(choice).forEach { (k,v) -> editor.putBoolean(k,v) }
                        editor.apply()
                        summary = modes[coreMode()]
                        dialog.dismiss()
                    }
                    .setNegativeButton("キャンセル",null).show()
                true
            }
        })
        cat.addPreference(Preference(ctx).apply {
            key = "lab_ui_nazuna_guide"
            title = "Nazuna 大型モデルの使い方"
            summary = "Small Q8（85 MiB）などを外部GGUFとして使用できます"
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx)
                    .setTitle("Nazuna 外部モデル")
                    .setMessage("推奨: nazuna-small-q8_0.gguf（85 MiB）。取得後、Nazuna → モデルの読み込み元 → 外部モデルを選択。遅い場合は内蔵XSmallに戻せます。通常入力用と汎用AI用のモデルは互換ではありません。")
                    .setNegativeButton("閉じる", null)
                    .setPositiveButton("配布ページ") { _, _ ->
                        runCatching {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://huggingface.co/KazumaNaka/nazuna/tree/main/gguf")))
                        }.onFailure { Toast.makeText(ctx, "ブラウザを開けませんでした", Toast.LENGTH_SHORT).show() }
                    }.show()
                true
            }
        })
        cat.addPreference(Preference(ctx).apply {
            key = "lab_ui_prompt_builder"
            title = "プロンプト作成"
            summary = "依頼・条件・確認事項を整理してコピー（オフライン）"
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                showPromptBuilder(ctx)
                true
            }
        })
        cat.addPreference(Preference(ctx).apply {
            key = "lab_ui_local_text_actions"
            title = "文章ツール（文字数・AI校正）"
            summary = "文字数はモデル不要。AI校正・文体変換・英訳など11種は汎用AIを使用"
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                val manager = fragment.parentFragmentManager
                if (!manager.isStateSaved && manager.findFragmentByTag(LocalTextDialog.TAG)==null) {
                    LocalTextDialog().showNow(manager, LocalTextDialog.TAG)
                }
                true
            }
        })
        addSwitch(ctx, cat, prefs, "enabled", "Lab 拡張を使う", true)
        addSlider(
            ctx, cat, prefs, "zenzLeftContext", "Zenzの直前文脈（文字）", 8, 64, 32,
            "入力中の読みを除く直前文脈を端末内で参照します。"
        )
        val details = setOf("lab_ui_enabled","lab_ui_nazuna_guide","lab_ui_zenzLeftContext")
        foldRows(ctx,cat,"lab_ui_ai_details","AIの詳細設定",categoryRows(cat).filter { it.key in details })
    }

    private fun showPromptBuilder(ctx: Context) {
        val modes = arrayOf("質問・調査", "開発・修正", "比較・判断", "文章の改善")
        AlertDialog.Builder(ctx).setTitle("用途を選択").setItems(modes) { _, mode ->
            val pad = (18 * ctx.resources.displayMetrics.density).toInt()
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad / 2, pad, 0)
            }
            fun field(label: String): EditText = EditText(ctx).apply {
                hint = label
                minLines = 2
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                isSaveEnabled = false
                filters = arrayOf(InputFilter.LengthFilter(4000))
                box.addView(this)
            }
            val task = field("依頼・聞きたいこと")
            val context = field("背景・現在の状況（任意）")
            val constraints = field("条件・希望（任意）")
            AlertDialog.Builder(ctx).setTitle(modes[mode])
                .setView(ScrollView(ctx).apply { addView(box) })
                .setNegativeButton("キャンセル", null)
                .setPositiveButton("コピー") { _, _ ->
                    val prompt = PromptTemplates.build(mode, task.text.toString(), context.text.toString(), constraints.text.toString())
                    if (prompt.isBlank()) {
                        Toast.makeText(ctx, "依頼を入力してください", Toast.LENGTH_SHORT).show()
                    } else {
                        ctx.getSystemService(android.content.ClipboardManager::class.java)?.setPrimaryClip(
                            android.content.ClipData.newPlainText("Prompt", prompt))
                        Toast.makeText(ctx, "プロンプトをコピーしました", Toast.LENGTH_SHORT).show()
                    }
                }.show()
        }.setNegativeButton("キャンセル", null).show()
    }

    private fun bindConversionAndLearning(ctx: Context, screen: PreferenceScreen, prefs: SharedPreferences) {
        val conv = addCategory(ctx, screen, "変換・入力補助", -10, true)
        addSwitch(
            ctx, conv, prefs, "candidateInk", "候補を文字種別に色分け", true,
            "青：英字　紫：日英混在　オレンジ：読み訂正。"
        )
        addSwitch(ctx, conv, prefs, "autoLatin", "SSD などを入力中に英字で表示", true)
        addSwitch(ctx, conv, prefs, "mel", "Meltype の判定辞書から英字を提案", true)
        addSwitch(ctx, conv, prefs, "dict", "英語読み・単位・短縮候補", true)
        addSwitch(ctx, conv, prefs, "exactTechnical", "登録済み固有名詞を上位に表示", true,
            "読みが完全一致する英字の固有名詞を上位に確保。Macなど曖昧な語は近くのOS名を参考にし、自動確定はしません。")
        addSwitch(ctx, conv, prefs, "typo", "登録語のタイプミス補正", true)
        addSwitch(ctx, conv, prefs, "qwertyContextCorrection", "QWERTYの文脈誤入力補正（Nazuna）", true,
            "Nazuna・タイプミス補正が有効で直前文脈を利用できる場合のみ、1キーの打ち間違い候補を辞書とAIで評価します。")
        addSwitch(ctx, conv, prefs, "qwertyContextOptIn", "候補非推奨の通常入力欄でも左文脈を参照", false,
            "一部のチャット入力欄向け。端末内推論だけに直前文を利用し、学習は行いません。プライベート・学習禁止・パスワード・URL・メール欄は対象外。")

        addSwitch(ctx, conv, prefs, "englishPredict", "英単語の入力途中から補完", true)
        addSwitch(ctx, conv, prefs, "englishTypos", "英単語辞書で打ち間違い候補を出す", true)
        addSwitch(
            ctx, conv, prefs, "rawRomajiLiteral", "生打鍵のローマ字候補を表示", true,
            "辞書や混在語に一致しない場合のみ末尾に表示します。"
        )
        addSlider(ctx, conv, prefs, "longPressMs", "QWERTY長押し時間（ms）", 120, 400, 200)
        addSwitch(
            ctx, conv, prefs, "qpLongPressDigits", "Q〜P長押しで数字を入力", true,
            "数字キーを常時表示している場合はオフにできます。。長押し(.)、、長押し(,)は維持されます。"
        )
        addSwitch(
            ctx, conv, prefs, "numStrip", "数字入力後に1タップ数字列を表示", NumberStrip.DEFAULT_ENABLED,
            "半角数字の直後だけ候補バーに1〜0・.・,を一時表示します（既定オフ）。"
        )
        if (prefs.getBoolean("enabled", true) && (prefs.getBoolean("mel", true) || prefs.getBoolean("dict", true))) {
            Detector.start(ctx)
        }
        val statusPref = Preference(ctx).apply {
            key = "lab_ui_detector_status"
            title = "Lab 辞書ステータス"
            isPersistent = false
            isIconSpaceReserved = false
            isSelectable = false
            summary = "Meltype: " + stateLabel(Detector.state()) + " / 英語発音辞書: " + stateLabel(Detector.readingState())
        }
        conv.addPreference(statusPref)

        val upstream=PreferenceManager.getDefaultSharedPreferences(ctx)
        if(screen.findPreference<Preference>("zero_query_suggestion_preference")==null)
            addSwitch(ctx, conv, upstream, "zero_query_suggestion_preference", "確定後に次の入力候補を表示", false)
        if(screen.findPreference<Preference>("reconversion_preference")==null)
            addSwitch(ctx, conv, upstream, "reconversion_preference", "確定済み文字の再変換", false)
        if(screen.findPreference<Preference>("undo_enable_preference")==null)
            addSwitch(ctx, conv, upstream, "undo_enable_preference", "入力操作の取り消し", true)
        val detailedKeys = setOf("candidateInk","autoLatin","mel","dict","exactTechnical","typo",
            "qwertyContextCorrection","englishPredict","englishTypos","rawRomajiLiteral","longPressMs",
            "qpLongPressDigits","numStrip","detector_status").map { "lab_ui_$it" }.toSet()
        val detailRows = categoryRows(conv).filter { it.key in detailedKeys }
        addGroupProfile(ctx,conv,prefs,"lab_ui_english_group","英語・固有名詞の変換",SettingsGroup.ENGLISH,"辞書・英単語補完")
        addGroupProfile(ctx,conv,prefs,"lab_ui_correction_group","誤入力補正",SettingsGroup.CORRECTION,"タイプミス・文脈補正")
        foldRows(ctx,conv,"lab_ui_conversion_details","変換・キー操作の詳細設定",detailRows)
        val learn = addCategory(ctx, screen, "個人学習", -9, false)
        addSwitch(
            ctx, learn, prefs, "personalRank", "選んだ候補を学習して順位を改善", true,
            "端末内にハッシュと選択回数を保存。パスワード欄・学習無効時は除外します。"
        )
        addSwitch(ctx, learn, prefs, "appRank", "アプリ別に変換候補の順位を学習", true,
            "通常入力欄で同じ候補を繰り返し選んだ場合だけ補正します。アプリ名・文章は保存せず、端末内のハッシュ回数を使います。")
        addSwitch(
            ctx, learn, prefs, "adaptive", "端末内の学習から候補を生成", true,
            "明示的に選んだ読みと候補を最大256組、端末内に暗号化保存します。単純な助詞付きの語は語幹を学習します。"
        )
        addSwitch(ctx, learn, prefs, "personalCorrection", "繰り返し選んだQWERTY校正候補を学習", true,
            "2回目以降の確定成功で、その読みの誤入力コストを少し下げます。辞書候補とNazunaによる評価は維持します。")
        addSwitch(ctx, learn, prefs, "learnedNextWord", "よく続けて入力する単語を予測", true,
            "上流の確定後予測が有効な場合に、2回以上学習した組み合わせを最大3件提示します。")
        addSwitch(
            ctx, learn, prefs, "learn", "タップ位置を学習して境界を補正", false,
            "同じキーを12回以上タップすると補正を開始します。"
        )
        learn.addPreference(Preference(ctx).apply {
            key = "lab_ui_clear_learning"
            title = "候補の順位・予測学習を消去"
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener {
                AlertDialog.Builder(ctx)
                    .setMessage("候補の順位・予測学習を消去しますか？")
                    .setNegativeButton("キャンセル", null)
                    .setPositiveButton("消去") { _, _ ->
                        LocalPrediction.clear(ctx)
                        ctx.getSharedPreferences("lab_rank", Context.MODE_PRIVATE).edit().clear().apply()
                        Toast.makeText(ctx, "順位・予測学習を消去しました", Toast.LENGTH_SHORT).show()
                    }
                    .show()
                true
            }
        })
        foldRows(ctx,learn,"lab_ui_learning_details","学習の詳細・リセット",
            categoryRows(learn).filter { it.key != "lab_ui_personalRank" })
    }

    private fun bindDictionary(ctx: Context, screen: PreferenceScreen, prefs: SharedPreferences) {
        val cat = addCategory(ctx, screen, "Lab 短縮入力", -10, true)
        fun countSummary(): String {
            val n = (prefs.getString("codes", "") ?: "").lines().count { it.isNotBlank() }
            return "メールアドレス・定型文を「よみ=候補」で登録（現在 ${n} 件 / 最大${Words.MAX_SHORTCUTS}件）"
        }
        val item = Preference(ctx).apply {
            key = "lab_ui_codes"
            title = "短縮入力を編集"
            summary = countSummary()
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener { pref ->
                val edit = EditText(ctx).apply {
                    minLines = 4
                    hint = "めあ=me@example.com\nよろ=よろしくお願いします"
                    setText(prefs.getString("codes", ""))
                    filters = arrayOf(InputFilter.LengthFilter(Words.MAX_SHORTCUT_CHARS))
                    isSaveEnabled = false
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                }
                val pad = (18 * ctx.resources.displayMetrics.density).toInt()
                val holder = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(pad, pad / 2, pad, 0)
                    addView(TextView(ctx).apply {
                        text = "1行に「よみ=候補」を1組、最大${Words.MAX_SHORTCUTS}組。{{date}}・{{time}}・{{datetime}} は候補表示時の日付・時刻に展開します。パスワードは登録しないでください。設定バックアップにはこの内容も含まれます。"
                        textSize = 13f
                    })
                    addView(edit)
                }
                AlertDialog.Builder(ctx)
                    .setTitle("短縮入力")
                    .setView(ScrollView(ctx).apply { addView(holder) })
                    .setNegativeButton("キャンセル", null)
                    .setPositiveButton("短縮入力を保存") { _, _ ->
                        val rows = edit.text.lines().filter { it.isNotBlank() }
                        if (rows.size > Words.MAX_SHORTCUTS || rows.any { !it.contains('=') || it.substringBefore('=').trim().length !in 1..48 || it.substringAfter('=').trim().length !in 1..240 }) {
                            Toast.makeText(ctx, "1行ずつ よみ=候補 の形式で入力してください", Toast.LENGTH_SHORT).show()
                        } else {
                            prefs.edit().putString("codes", rows.joinToString("\n")).apply()
                            pref.summary = countSummary()
                            Toast.makeText(ctx, "保存しました", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .show()
                true
            }
        }
        cat.addPreference(item)
    }

    private fun bindClipboard(fragment: PreferenceFragmentCompat, ctx: Context, screen: PreferenceScreen, prefs: SharedPreferences) {
        val cat = addCategory(ctx, screen, "Lab クリップボード整理", -10, true)
        val upstream = PreferenceManager.getDefaultSharedPreferences(ctx)
        if (screen.findPreference<Preference>("clipboard_history_preference") == null) addSwitch(
            ctx, cat, upstream, "clipboard_history_preference", "クリップボード履歴を有効にする", false,
            "クリップボード画面上部のトグル行を廃止したため、履歴のON/OFFはここから切り替えます。"
        )
        addSwitch(
            ctx, cat, prefs, "clipAutoOrganize", "クリップボードを自動整理", true,
            "新規コピーを端末内で4グループへ自動分類し、重複コピーは先頭へ移動します。"
        )
        cat.addPreference(Preference(ctx).apply {
            key="lab_ui_clip_search"
            title="クリップボード全文検索"
            summary="保存済みのテキストの本文を検索し、選択してコピー"
            isPersistent=false
            isIconSpaceReserved=false
            setOnPreferenceClickListener {
                val manager=fragment.parentFragmentManager
                if(!manager.isStateSaved && manager.findFragmentByTag("lab_clip_search")==null)
                    ClipboardSearchDialog().show(manager,"lab_clip_search")
                true
            }
        })
        val groups = ClipboardGroups(ctx)
        fun namesSummary(): String = (0 until ClipboardGroups.COUNT).joinToString(" / ") { groups.name(it) }
        cat.addPreference(Preference(ctx).apply {
            key = "lab_ui_clip_groups"
            title = "グループ名を編集"
            summary = namesSummary()
            isPersistent = false
            isIconSpaceReserved = false
            setOnPreferenceClickListener { pref ->
                val pad = (18 * ctx.resources.displayMetrics.density).toInt()
                val holder = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(pad, pad / 2, pad, 0)
                }
                val editors = (0 until ClipboardGroups.COUNT).map { slot ->
                    holder.addView(TextView(ctx).apply { text = "グループ ${slot + 1}"; textSize = 13f })
                    EditText(ctx).apply {
                        setText(groups.name(slot))
                        setSingleLine(true)
                        filters = arrayOf(InputFilter.LengthFilter(24))
                        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                        holder.addView(this)
                    }
                }
                AlertDialog.Builder(ctx)
                    .setTitle("グループ名")
                    .setView(ScrollView(ctx).apply { addView(holder) })
                    .setNegativeButton("キャンセル", null)
                    .setPositiveButton("グループ名を保存") { _, _ ->
                        editors.forEachIndexed { slot, edit -> groups.rename(slot, edit.text.toString()) }
                        pref.summary = namesSummary()
                        Toast.makeText(ctx, "保存しました", Toast.LENGTH_SHORT).show()
                    }
                    .show()
                true
            }
        })
    }

    private fun bindLayout(ctx: Context, screen: PreferenceScreen, prefs: SharedPreferences) {
        val cat = addCategory(ctx, screen, "Lab キー表示・下部余白", -10, true)
        addSwitch(
            ctx, cat, prefs, "compactBottom", "下部余白を詰めてキーを拡大", true,
            "システムジェスチャーと干渉しない範囲で下端余白をキー行へ配分します。"
        )
        addSlider(
            ctx, cat, prefs, "bottomGapDp", "下部余白（dp）",
            BottomInsetPolicy.MIN_GAP_DP, BottomInsetPolicy.MAX_GAP_DP, BottomInsetPolicy.DEFAULT_GAP_DP,
            "暴発する場合は数値を上げてください（0〜24dp）。"
        )
    }

    private fun stateLabel(state: Int): String = when (state) {
        2 -> "準備完了"
        1 -> "読み込み中"
        -1 -> "読み込み失敗"
        else -> "未起動"
    }
}
