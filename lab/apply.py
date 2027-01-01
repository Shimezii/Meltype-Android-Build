"""Apply the integration to the exact upstream revision. Fail on drift."""
from pathlib import Path
from shutil import copy
import sys
from clipboard_patch import apply as patch_clipboard, apply_builtin as patch_builtin_clipboard
from clipboard_ime_patch import apply as patch_ime_clipboard
from patch_utils import replace, after
from compact_packaging import apply as patch_compact_packaging
from qwerty_only_patch import apply as patch_qwerty_only
from text_actions_patch import apply as patch_text_actions
from context_correction_patch import apply as patch_context_correction
from selected_text_tools_patch import apply as patch_selected_text_tools

src = Path(__file__).resolve().parent
root = Path(sys.argv[1])
abi = sys.argv[2]
app = root / 'app'
main = app / 'src/main'
package = main / 'java/com/kazumaproject/markdownhelperkeyboard'
q = root / 'qwerty_keyboard/src/main/java/com/kazumaproject/qwerty_keyboard/ui/QWERTYKeyboardView.kt'
ime = package / 'ime_service/IMEService.kt'
grad = app / 'build.gradle'
manifest = main / 'AndroidManifest.xml'
assert abi in ('arm64-v8a','x86_64')
patch_compact_packaging(grad)
patch_text_actions(package)
patch_context_correction(package)
patch_selected_text_tools(package)
context_test_dir = app / 'src/test/java/com/kazumaproject/markdownhelperkeyboard/joint_ime'
context_test_dir.mkdir(parents=True,exist_ok=True)
copy(src/'ContextCorrectionIntegrationTest.kt',context_test_dir)


core_target = root/'core/src/main/java/lab/sumire'
core_target.mkdir(parents=True,exist_ok=True)
for name in ['ClipboardClassifier.java','ClipboardGroups.kt','ClipboardOrganizer.kt']:
    copy(src/name,core_target)

target = main/'java/lab/sumire'
target.mkdir(parents=True,exist_ok=True)
for name in ['Words.java','TechnicalVocabulary.java','RetryBackoff.java','LatestWorkQueue.java','QwertyEdits.java','TextActions.java','TextMeasure.java','LocalTextDialog.kt','ClipboardSearch.java','ClipboardSearchDialog.kt','LabBackup.kt','ReadingIndex.java','RawKeys.java','EditorPolicy.java','EnglishIndex.java','Ranker.java','AdaptiveLexicon.java','CandidateInk.java','CandidateGuard.java','PromptTemplates.java','KeyUsage.java','NumberStrip.java','MixedWords.java','RomajiShape.java','BottomInsetPolicy.java','LabSettingsMigration.java','SettingsGroup.java','LabSettingsBinder.kt','LabStatsFragment.kt','LabMetrics.kt','LocalPrediction.kt','PreferenceMemory.kt','Units.java','Live.java','CoreWorker.kt','Lab.kt','Detector.kt','LabActivity.kt']:
    copy(src/name,target)
adapter=package/'ime_service/adapters/SuggestionAdapter.kt'
keyinfo=root/'core/src/main/java/com/kazumaproject/core/domain/qwerty/QWERTYKeyInfo.kt'
patch_clipboard(package/'ime_service/floating_clipboard/FloatingClipboardView.kt')
patch_builtin_clipboard(root)
replace(grad,'applicationId "com.kazumaproject.markdownhelperkeyboard"',
        'applicationId "com.kazumaproject.markdownhelperkeyboard.shimezii.lab"')
replace(grad,"include 'arm64-v8a', 'x86_64'",f"include '{abi}'")
replace(grad,'versionCode 990','versionCode = 1000 + (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInteger() * 3')
replace(grad,'versionName "1.7.199"','versionName "0.26.0-lab"')
manifest.write_text(manifest.read_text().replace('@string/app_name','Sumire Lab 0.26.0').replace('@string/title_activity_main','Sumire Lab 0.26.0'))
# Keep LabActivity as a thin compatibility redirect while MainActivity is the single launcher & IME settings Activity.
replace(manifest,'<activity-alias','''<activity android:name="lab.sumire.LabActivity"
            android:exported="true"
            android:theme="@android:style/Theme.Material.Light.NoActionBar" />
        <activity-alias''')
replace(main/'res/xml/method.xml','@string/app_name','@string/lab_name')
(main/'res/values/lab.xml').write_text('<resources><string name="lab_name">Sumire Lab 0.26.0</string></resources>')

# Extend the explicit upstream JSON settings backup without changing its version or old import semantics.
pref_backup=package/'setting_activity/backup/PrefBackup.kt'
after(pref_backup,'    val shortcutIds: List<String>? = null,','    val labEntries: List<PrefEntry>? = null,')
app_pref=package/'setting_activity/AppPreference.kt'
replace(app_pref,'                shortcutIds = shortcutIds\n','                shortcutIds = shortcutIds,\n                labEntries = if (::appContext.isInitialized) lab.sumire.LabBackup.export(appContext) else null\n')
replace(app_pref,'        preferences.edit { editor ->\n            if (replaceAll) editor.clear()','''
        val labUpdates = backup.labEntries?.let { lab.sumire.LabBackup.validate(it) }
        preferences.edit { editor ->
            if (replaceAll) editor.clear()''')
replace(app_pref,'        return backup.shortcutIds','''        if (labUpdates != null && ::appContext.isInitialized)
            lab.sumire.LabBackup.restore(appContext,labUpdates)
        return backup.shortcutIds''')

# Unified single settings screen (MainActivity): migration on start, home quick tools, Lab preferences in categories, 入力統計 destination, and no "詳細設定" button on home.
main_act = package/'setting_activity/MainActivity.kt'
setting_home = package/'setting_activity/ui/setting/SettingHomeFragment.kt'
async_pref = package/'setting_activity/ui/setting/AsyncPreferenceFragment.kt'
# Folded UI rows must remain folded when upstream updates conditional visibility.
fold_category = package/'setting_activity/ui/setting/CollapsiblePreferenceCategory.kt'
replace(fold_category, '    set(value) { isVisible = value }',
        '    set(value) { lab.sumire.LabSettingsBinder.setConditionVisibility(this, value) }')

setting_dest = package/'setting_activity/ui/setting/SettingDestination.kt'
nav_xml = main/'res/navigation/mobile_navigation.xml'
ja_rel_strings = main/'res/values-ja/release_notes_strings.xml'

after(main_act, 'super.onCreate(savedInstanceState)', '        lab.sumire.LabSettingsBinder.ensureMigrated(applicationContext)')
after(setting_home, '        renderGboardCategoryRows()', '        lab.sumire.LabSettingsBinder.attachHomeQuickTools(requireContext(), binding.settingHomeContent)')
# Compact home: retain every route, move less-used destinations behind an expandable row.
replace(setting_home, """        SettingDestinations.homeCategories(requireContext()).forEach { destination ->
            list.addView(createGboardCategoryRow(destination))
        }""", """        val routes = SettingDestinations.homeCategories(requireContext())
        val secondaryKeys = setOf("setting_route_voice_input", "settings_home_external",
            "setting_route_advanced", "setting_route_app_info")
        routes.filterNot { it.key in secondaryKeys }.forEach { destination ->
            val label = when (destination.key) {
                "settings_home_input_flick" -> "入力・キー操作"
                "setting_route_keyboard_display" -> "見た目・サイズ"
                "setting_route_candidate_conversion" -> "変換・予測・学習"
                "setting_route_ai_conversion" -> "AI・文章ツール"
                "setting_route_dictionary" -> "辞書・短縮入力"
                else -> destination.title
            }
            list.addView(createGboardCategoryRow(destination.copy(title = label)))
        }
        val secondary = routes.filter { it.key in secondaryKeys }
        if (secondary.isNotEmpty()) {
            val details = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
                secondary.forEach { addView(createGboardCategoryRow(it)) }
            }
            val toggle = TextView(requireContext()).apply {
                text = "その他の設定"
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(56)
                setPadding(dp(20), dp(12), dp(20), dp(12))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                setTextColor(resolveColor(MaterialR.attr.colorOnSurface))
                isClickable = true
                isFocusable = true
                val value = TypedValue()
                if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true))
                    setBackgroundResource(value.resourceId)
                setOnClickListener {
                    details.isVisible = !details.isVisible
                    text = if (details.isVisible) "その他の設定を閉じる" else "その他の設定"
                }
            }
            list.addView(toggle)
            list.addView(details)
        }""")

after(setting_home, '        binding.settingHomeKeyboardList.setOnClickListener { navigateSafely(R.id.keyboardSelectionFragment) }',
      '        binding.settingHomeKeyboardList.visibility = View.GONE')
after(async_pref, 'onPreferencesReady(savedInstanceState, rootKey)', '            lab.sumire.LabSettingsBinder.attach(this, preferenceScreen)')
after(async_pref, 'onPreferencesReady(null, rootKey)', '                lab.sumire.LabSettingsBinder.attach(this@AsyncPreferenceFragment, preferenceScreen)')
replace(nav_xml, '</navigation>', '''    <fragment
        android:id="@+id/labStatsFragment"
        android:name="lab.sumire.LabStatsFragment"
        android:label="入力統計" />
</navigation>''')
replace(setting_dest, '''            add(
                route(
                    key = "setting_route_advanced",''', '''            add(
                destination(
                    key = "setting_route_lab_statistics",
                    title = "入力統計",
                    summary = "打鍵数、全キーの使用頻度、処理速度",
                    category = SettingCategory.APP_INFO,
                    keywords = listOf("statistics", "keyusage", "統計", "打鍵"),
                    destinationId = R.id.labStatsFragment,
                    iconRes = CoreR.drawable.keyboard_24px,
                )
            )
            add(
                route(
                    key = "setting_route_advanced",''')
# 0.19.0 QWERTY-only mode: exclude TenKey/Flick keyboard picker from home categories (no physical deletion).
replace(setting_dest, '''        return buildList {
            add(
                route(
                    key = "settings_home_keyboard_list",''', '''        return buildList {
            if (false) add(
                route(
                    key = "settings_home_keyboard_list",''')
replace(ja_rel_strings, '<string name="settings_gboard_cat_advanced">詳細設定</string>',
        '<string name="settings_gboard_cat_advanced">高度な設定</string>')

# 0.19.0 QWERTY-only mode: lock IME keyboardOrder to ROMAJI (JP/EN QWERTY) and default fallback to ROMAJI for all builds (no pref deletion).
replace(ime, 'keyboardOrder = preferences.keyboardOrder', 'keyboardOrder = listOf(KeyboardType.ROMAJI)')
replace(ime,
        '        return keyboardOrder.firstOrNull { it != KeyboardType.VOICE && it != KeyboardType.SPLIT }\n            ?: KeyboardType.TENKEY',
        '        return keyboardOrder.firstOrNull { it != KeyboardType.VOICE && it != KeyboardType.SPLIT }\n            ?: KeyboardType.ROMAJI')

# 0.19.0 QWERTY-only mode: open portrait & landscape size editors directly on QWERTY and hide TenKey tab button.
for size_frag in [
    package/'setting_activity/ui/keyboard_size_setting/KeyboardSizeSettingFragment.kt',
    package/'setting_activity/ui/keyboard_size_landscape_setting/KeyboardSizeLandscapeFragment.kt',
]:
    replace(size_frag,
            '        updateTooltipUI(binding.keyboardViewPager.currentItem)',
            '        binding.keyboardViewPager.setCurrentItem(KeyboardViewPagerAdapter.QWERTY_PAGE_POSITION, false)\n        binding.tenkeyTooltipButton.visibility = View.GONE\n        updateTooltipUI(binding.keyboardViewPager.currentItem)')
    replace(size_frag,
            '        binding.tenkeyTooltipButton.visibility = visibility',
            '        binding.tenkeyTooltipButton.visibility = View.GONE')

patch_qwerty_only(main)

# Japanese QWERTY long-press: half-width 1..0 on Q..P, '.' on '。', ',' on '、' without duplicates.
for obj, hw, fw in [
    ('KeyQJP','1','１'),('KeyWJP','2','２'),('KeyEJP','3','３'),('KeyRJP','4','４'),('KeyTJP','5','５'),
    ('KeyYJP','6','６'),('KeyUJP','7','７'),('KeyIJP','8','８'),('KeyOJP','9','９'),('KeyPJP','0','０'),
]:
    replace(keyinfo,
        f"    object {obj} : QWERTYVariation() {{\n"
        f"        override val tap: Char get() = '{obj[3].lower()}'\n"
        f"        override val capChar: Char get() = '{obj[3]}'\n"
        f"        override val variations: List<Char> get() = listOf('{fw}')\n"
        f"        override val capVariations: List<Char> get() = listOf('{fw}')\n"
        f"    }}",
        f"    object {obj} : QWERTYVariation() {{\n"
        f"        override val tap: Char get() = '{obj[3].lower()}'\n"
        f"        override val capChar: Char get() = '{obj[3]}'\n"
        f"        override val variations: List<Char> get() = listOf('{hw}', '{fw}')\n"
        f"        override val capVariations: List<Char> get() = listOf('{hw}', '{fw}')\n"
        f"    }}")
replace(keyinfo,
    "    object KeyDotJP : QWERTYVariation() {\n"
    "        override val tap: Char get() = '。'\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char>\n"
    "            get() = listOf(\n"
    "                '。',",
    "    object KeyDotJP : QWERTYVariation() {\n"
    "        override val tap: Char get() = '。'\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char>\n"
    "            get() = listOf(\n"
    "                '.',\n"
    "                '。',")
replace(keyinfo,
    "    object KeyCommaJP : QWERTYVariation() {\n"
    "        override val tap: Char get() = '、'\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char> get() = listOf('、', '©', '®', '™', '¶', '§', '∆')",
    "    object KeyCommaJP : QWERTYVariation() {\n"
    "        override val tap: Char get() = '、'\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char> get() = listOf(',', '、', '©', '®', '™', '¶', '§', '∆')")
replace(keyinfo,
    "    object KeyComma : QWERTYVariation() {\n"
    "        override val tap: Char get() = ','\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char> get() = listOf('、', '©', '®', '™', '¶', '§', '∆')",
    "    object KeyComma : QWERTYVariation() {\n"
    "        override val tap: Char get() = ','\n"
    "        override val capChar: Char? get() = null\n"
    "        override val variations: List<Char> get() = listOf(',', '、', '©', '®', '™', '¶', '§', '∆')")

# Remove globe key (key_switch_default) and redistribute its 0.5 weight across touten/space/kuten/return.
# Keep あa key (switch_romaji_english) and KeyUsage 52-key compatibility untouched.
for layout_rel in [
    'qwerty_keyboard/src/main/res/layout/qwerty_layout.xml',
    'qwerty_keyboard/src/main/res/layout-land/qwerty_layout.xml',
]:
    lf = root / layout_rel
    replace(lf,
        '''        android:id="@+id/key_switch_default"
        android:layout_width="0dp"
        android:layout_height="0dp"''',
        '''        android:id="@+id/key_switch_default"
        android:layout_width="0dp"
        android:layout_height="0dp"
        android:visibility="gone"''')
    replace(lf,
        '''        app:layout_constraintEnd_toStartOf="@+id/key_space"
        app:layout_constraintHorizontal_weight="0.5"
        app:layout_constraintStart_toEndOf="@id/key_switch_default"''',
        '''        app:layout_constraintEnd_toStartOf="@+id/key_space"
        app:layout_constraintHorizontal_weight="0.6"
        app:layout_constraintStart_toEndOf="@id/key_switch_default"''')
    replace(lf,
        '''        app:layout_constraintEnd_toStartOf="@+id/key_kuten"
        app:layout_constraintHorizontal_weight="1"
        app:layout_constraintStart_toEndOf="@id/key_touten"''',
        '''        app:layout_constraintEnd_toStartOf="@+id/key_kuten"
        app:layout_constraintHorizontal_weight="1.2"
        app:layout_constraintStart_toEndOf="@id/key_touten"''')
    replace(lf,
        '''        app:layout_constraintEnd_toStartOf="@+id/cursor_left"
        app:layout_constraintHorizontal_weight="0.5"
        app:layout_constraintStart_toEndOf="@id/key_space"''',
        '''        app:layout_constraintEnd_toStartOf="@+id/cursor_left"
        app:layout_constraintHorizontal_weight="0.6"
        app:layout_constraintStart_toEndOf="@id/key_space"''')
    replace(lf,
        '''        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintHorizontal_weight="1"
        app:layout_constraintStart_toEndOf="@id/cursor_right"''',
        '''        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintHorizontal_weight="1.1"
        app:layout_constraintStart_toEndOf="@id/cursor_right"''')
replace(q, '        binding.keySwitchDefault.isVisible = showSwitchKey',
        '        binding.keySwitchDefault.isVisible = false')

# Reclaim excess navigation-bar bottom padding into key-row height without increasing total IME height.
# Respect tappableElement().bottom so 3-button navigation bars never overlap the bottom key row.
after(ime, '    private var systemBottomInset = 0', '''    private var labTappableBottomInset = 0
    private fun labEffectiveBottomPadding(): Int {
        val p = getSharedPreferences("lab01", 0)
        return lab.sumire.BottomInsetPolicy.effectivePaddingPx(
            systemBottomInset, labTappableBottomInset,
            p.getInt("bottomGapDp", lab.sumire.BottomInsetPolicy.DEFAULT_GAP_DP),
            resources.displayMetrics.density, p.getBoolean("enabled", true) && p.getBoolean("compactBottom", true)
        )
    }
    private fun labReclaimedBottomPx(): Int {
        val p = getSharedPreferences("lab01", 0)
        return lab.sumire.BottomInsetPolicy.reclaimedHeightPx(
            systemBottomInset, labTappableBottomInset,
            p.getInt("bottomGapDp", lab.sumire.BottomInsetPolicy.DEFAULT_GAP_DP),
            resources.displayMetrics.density, p.getBoolean("enabled", true) && p.getBoolean("compactBottom", true)
        )
    }''')
# Sync legacy QWERTY size edits (from KeyboardSizeSettingFragment / KeyboardSizeLandscapeFragment)
# into the independent ROMAJI size keys read by IMEService.getKeyboardSizePreferences().
replace(ime,'''            if (key == null || KeyboardSurfaceSizePreferences.isLegacySizeKey(key)) {
                runOnMainThread {
                    mainHandler.removeCallbacks(refreshLegacySizePreference)
                    mainHandler.post(refreshLegacySizePreference)
                }
            }''','''            if (key == null || KeyboardSurfaceSizePreferences.isLegacySizeKey(key)) {
                if (key != null && key.startsWith("qwerty_keyboard_")) {
                    val isLand = key.contains("_landscape_")
                    val slot = if (isLand) "landscape" else "portrait"
                    val mapped = when {
                        key.startsWith("qwerty_keyboard_height_") -> "height"
                        key.startsWith("qwerty_keyboard_width_") -> "width"
                        key.startsWith("qwerty_keyboard_vertical_margin_bottom_") -> "bottom"
                        key.startsWith("qwerty_keyboard_margin_start_dp_") -> "start"
                        key.startsWith("qwerty_keyboard_margin_end_dp_") -> "end"
                        key.startsWith("qwerty_keyboard_position_") -> "position_end"
                        else -> null
                    }
                    if (mapped != null) {
                        val destKey = "${IndependentKeyboardSizePreferences.KEY_PREFIX}romaji_${slot}_$mapped"
                        if (mapped == "position_end") {
                            preferences.edit().putBoolean(destKey, preferences.getBoolean(key, true)).apply()
                        } else {
                            val fallback = if (mapped == "height") 220 else if (mapped == "width") 100 else 0
                            preferences.edit().putInt(destKey, preferences.getInt(key, fallback)).apply()
                        }
                    }
                }
                runOnMainThread {
                    mainHandler.removeCallbacks(refreshLegacySizePreference)
                    mainHandler.post(refreshLegacySizePreference)
                }
            }''')
replace(ime,
    '''                        val updated = systemBottomInset != normalizedBottomInset
                        systemBottomInset = normalizedBottomInset''',
    '''                        val tappableBottom = if (supportsNavbarExtension) {
                            windowInsets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom
                        } else 0
                        val updated = systemBottomInset != normalizedBottomInset || labTappableBottomInset != tappableBottom
                        systemBottomInset = normalizedBottomInset
                        labTappableBottomInset = tappableBottom''')
replace(ime,
    '''        val heightPx = geometryHeight(activeGeometryView, geometry, baseHeightPx, candidateAreaHeight + dockedCandidateChromeHeight)
        val baseKeyboardHeight = heightPx + candidateAreaHeight
        val contentKeyboardHeight = if (floatingCandidateSurfaceActive) {
            heightPx
        } else {
            baseKeyboardHeight + dockedCandidateChromeHeight
        }
        // Keep the candidate/body budget independent from the navigation-bar safe area.
        // The visible input view includes the safe area, while its bottom padding keeps content
        // above it. This prevents the inset from shrinking the configured candidate view.
        val inputViewHeight = contentKeyboardHeight + systemBottomInset''',
    '''        val reclaimedBottom = if (!isFloating && !isSymbol) labReclaimedBottomPx() else 0
        val effectiveBottomInset = if (!isFloating && !isSymbol) labEffectiveBottomPadding() else systemBottomInset
        val adjustedBaseHeight = if (!isFloating && !isSymbol) {
            val numberRowOn = qwertyShowNumberButtonsPreference == true
            lab.sumire.BottomInsetPolicy.effectiveKeyboardHeightPx(baseHeightPx, reclaimedBottom, numberRowOn, resources.displayMetrics.density)
        } else baseHeightPx
        val heightPx = geometryHeight(activeGeometryView, geometry, adjustedBaseHeight, candidateAreaHeight + dockedCandidateChromeHeight)
        val baseKeyboardHeight = heightPx + candidateAreaHeight
        val contentKeyboardHeight = if (floatingCandidateSurfaceActive) {
            heightPx
        } else {
            baseKeyboardHeight + dockedCandidateChromeHeight
        }
        val inputViewHeight = contentKeyboardHeight + effectiveBottomInset''')
replace(ime, '                    bottomInsetPx = systemBottomInset,',
        '                    bottomInsetPx = effectiveBottomInset,')
replace(ime,
    '''            mainView.root.paddingBottom != systemBottomInset
        ) {
            mainView.root.setPadding(0, 0, 0, systemBottomInset)''',
    '''            mainView.root.paddingBottom != labEffectiveBottomPadding()
        ) {
            mainView.root.setPadding(0, 0, 0, labEffectiveBottomPadding())''')
replace(ime, '        mainView.root.setPadding(0, 0, 0, systemBottomInset)',
        '        mainView.root.setPadding(0, 0, 0, labEffectiveBottomPadding())')

# Password fields (docked & floating): always commit half-width ASCII directly (no romaji/zenkaku, no Lab candidates/learning).
pw_old = '''            in passwordTypes -> {
                if (showCandidateInPasswordPreference == true) {
                    sendKeyChar(charToSend)
                } else {
                    setCurrentInputCharacterContinuous(
                        charToSend, insertString, sb
                    )
                }
            }'''
pw_new = '''            in passwordTypes -> {
                val safeChar = if (charToSend in '\\uFF01'..'\\uFF5E') (charToSend.code - 0xFEE0).toChar() else charToSend
                if (showCandidateInPasswordPreference == true) {
                    if (safeChar in ' '..'~') {
                        if (currentInputConnection?.commitText(safeChar.toString(), 1) != true) sendKeyChar(safeChar)
                    } else sendKeyChar(safeChar)
                } else {
                    setCurrentInputCharacterContinuous(
                        safeChar, insertString, sb
                    )
                }
            }'''
_ime_txt = ime.read_text()
if _ime_txt.count(pw_old) != 2:
    raise RuntimeError(f"{ime}: expected 2 passwordTypes blocks, found {_ime_txt.count(pw_old)}")
ime.write_text(_ime_txt.replace(pw_old, pw_new))

# Faster, Lab-configurable QWERTY long-press timeout (default 200ms vs upstream 300ms) + optional Q..P digit long-press toggle.
replace(q,'            delay(longPressTimeout)','''            val labPrefs = context.getSharedPreferences("lab01", 0)
            val effectiveLongPress = if (labPrefs.getBoolean("enabled", true)) {
                labPrefs.getInt("longPressMs", 200).coerceIn(120, 400).toLong()
            } else longPressTimeout
            delay(effectiveLongPress)''')
replace(q,'''                val info = getVariationInfo(qwertyKey)
                val hasVariations = info != null && !info.variations.isNullOrEmpty()
                val isSpecialLongPressKey = qwertyKey in longPressEnabledKeys
                if (hasVariations) {
                    if (independentMultiTouchForCurrentGesture && variationPopup?.isShowing == true) return@launch
                    clearPendingQwertyGlideCandidateForLongPress(pointerId)
                    qwertyKeyListener?.onLongPressQWERTYKey(qwertyKey)
                    if (independentMultiTouchForCurrentGesture && pointerButtonMap[pointerId] !== view) return@launch
                    info?.variations?.let { showVariationPopup(view, it) }''','''                val info = getVariationInfo(qwertyKey)
                val isTopAlphaRow = qwertyKey in setOf(
                    QWERTYKey.QWERTYKeyQ, QWERTYKey.QWERTYKeyW, QWERTYKey.QWERTYKeyE, QWERTYKey.QWERTYKeyR, QWERTYKey.QWERTYKeyT,
                    QWERTYKey.QWERTYKeyY, QWERTYKey.QWERTYKeyU, QWERTYKey.QWERTYKeyI, QWERTYKey.QWERTYKeyO, QWERTYKey.QWERTYKeyP
                )
                val suppressQpDigits = isTopAlphaRow && labPrefs.getBoolean("enabled", true) && !labPrefs.getBoolean("qpLongPressDigits", true)
                val filteredVariations = info?.variations?.let { list ->
                    if (suppressQpDigits) list.filterNot { it in '0'..'9' || it in '\\uFF10'..'\\uFF19' } else list
                }
                val hasVariations = !filteredVariations.isNullOrEmpty()
                val isSpecialLongPressKey = qwertyKey in longPressEnabledKeys
                if (hasVariations) {
                    if (independentMultiTouchForCurrentGesture && variationPopup?.isShowing == true) return@launch
                    clearPendingQwertyGlideCandidateForLongPress(pointerId)
                    qwertyKeyListener?.onLongPressQWERTYKey(qwertyKey)
                    if (independentMultiTouchForCurrentGesture && pointerButtonMap[pointerId] !== view) return@launch
                    filteredVariations?.let { showVariationPopup(view, it) }''')

# Keep half-width ASCII 0-9, '.', ',' when selected from QWERTY long-press variations in Japanese mode;
# in password fields always route directly to handleTap with half-width ASCII.
replace(ime,'''                            if (currentInputModeForSession == InputMode.ModeJapanese) {
                                if (inputForAppend.isNotEmpty()) {''','''                            if (currentInputType.isPassword() && tap != null) {
                                val safeTap = if (tap in '\\uFF01'..'\\uFF5E') (tap.code - 0xFEE0).toChar() else tap
                                handleTap(safeTap, "", sb, mainView)
                            } else if (currentInputModeForSession == InputMode.ModeJapanese) {
                                if (variations == null && tap != null && lab.sumire.NumberStrip.isNumericVariationChar(tap) &&
                                    getSharedPreferences("lab01", 0).getBoolean("enabled", true)) {
                                    romajiConverter?.let { converter ->
                                        val nextRaw = inputForAppend + tap
                                        _inputString.update { convertScreenQwerty(converter, nextRaw) }
                                    }
                                } else if (inputForAppend.isNotEmpty()) {''')

# Handle 1-tap number strip clicks by appending without replacing existing digits.
replace(ime,'''        if (candidate.isZenzLiveLoadingSlot(insertString)) {
            Timber.d("Zenz live loading slot click ignored: input=%s", insertString)
            return
        }''','''        if (candidate.isZenzLiveLoadingSlot(insertString)) {
            Timber.d("Zenz live loading slot click ignored: input=%s", insertString)
            return
        }
        if (candidate.sourceId == lab.sumire.NumberStrip.SOURCE_ID) {
            val ch = candidate.commitText
            if (ch.length == 1 && lab.sumire.NumberStrip.isNumericVariationChar(ch[0])) {
                if (insertString.isNotEmpty()) _inputString.update { it + ch }
                else currentInputConnection?.commitText(ch, 1)
                return
            }
        }''')

patch_ime_clipboard(ime)

# Zenz already supports context: widen the upstream eight-character lookback
# only in normal non-private editors. Remove raw editor text from debug logging.
replace(ime,'''    ): ZenzContext {
        return try {''','''    ): ZenzContext {
        if (!withContext(Dispatchers.Main.immediate) { labSafe() }) return ZenzContext("", "")
        val labContextLimit=getSharedPreferences("lab01",0).getInt("zenzLeftContext",32).coerceIn(8,64)
        return try {''')
replace(ime,'''                    leftContext = leftContext,
                    rawRightContext = rawRightContext,''','''                    leftContext = leftContext.takeLast(labContextLimit).dropWhile { Character.isLowSurrogate(it) },
                    rawRightContext = rawRightContext,''')
replace(ime,'''        val lengthToGetTextBeforeCursor = (8 + inputLength).coerceAtMost(64)''','''        val contextLength=getSharedPreferences("lab01",0).getInt("zenzLeftContext",32).coerceIn(8,64)
        val lengthToGetTextBeforeCursor = (contextLength + inputLength.coerceIn(0,512)).coerceAtMost(576)''')
replace(ime,'''        Timber.d("getLeftContext: inputLength [$inputLength] text: [$text]")''','')
replace(ime,'''        Timber.d("getRightContext: inputLength [$inputLength] text: [$text]")''','')
# Preserve the length of the composing suffix while including preceding lines.
replace(ime, "        text.substringAfterLast('\\n')", "        text.replace('\\n',' ').replace('\\r',' ')")

# Keep the upstream key listener, range handling and InputConnection writes.
after(ime,'private var romajiConverter: RomajiKanaConverter? = null','''
    private val labSession: lab.sumire.Lab by lazy { lab.sumire.Lab(this, ::labRewrite) { input ->
        if (!currentInputType.isPassword() && !suppressSuggestions && dictionaryInputConnection==null && inputString.value==input && currentCandidateStripInput==input &&
            !isHenkan.get() && stringInTail.get().isEmpty() && !isBunsetsuCursorMoveSessionActive()) {
            val updated=labCandidates(input,currentCandidateStripCandidates)
            val updatedFull=labCandidates(input,currentCandidateStripFullCandidates)
            if (updated!=currentCandidateStripCandidates || updatedFull!=currentCandidateStripFullCandidates) {
                currentCandidateStripFullCandidates=updatedFull
                currentCandidateStripCandidates=updated
                refreshCandidateStripContent()
            }
        }
    } }
    // Update only an active, unchanged, end-of-line Japanese composition.
    private fun labRewrite(expected:String,next:String):Boolean {
        if (!labSafe() || !isDefaultRomajiHenkanMap || isHenkan.get() ||
            currentInputModeForSession!=InputMode.ModeJapanese ||
            (qwertyMode.value!=TenKeyQWERTYMode.TenKeyQWERTYRomaji && qwertyMode.value!=TenKeyQWERTYMode.TenKeyQWERTY) ||
            stringInTail.get().isNotEmpty() || isBunsetsuCursorMoveSessionActive() ||
            !isInputViewShown || currentInputConnection==null) return false
        return _inputString.compareAndSet(expected,next)
    }
    private fun labSafe() = labSession.fullAccess() && !isPrivateMode && !currentInputType.isPassword() &&
        !suppressSuggestions && dictionaryInputConnection == null && !learningPausedForSession

    private fun labCandidates(input: String, original: List<Candidate>): List<Candidate> =
        runCatching {
            if (currentInputType.isPassword() || suppressSuggestions || dictionaryInputConnection != null ||
                input != inputString.value || isHenkan.get() ||
                currentInputModeForSession != InputMode.ModeJapanese ||
                stringInTail.get().isNotEmpty() || isBunsetsuCursorMoveSessionActive() ||
                (qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTYRomaji &&
                 qwertyMode.value != TenKeyQWERTYMode.TenKeyQWERTY)) original
            else if (labSession.showNumberStrip(input)) labSession.numberStripCandidates(input, original)
            else {
                val full=labSafe()
                val needsContext=labContextSafe() && labSession.technicalContextNeeded(input) ||
                    full && labSession.moneyContextNeeded(input)
                val leftContext=if(needsContext) runCatching {
                    currentInputConnection?.getTextBeforeCursor(input.length + 32, 0)?.toString().orEmpty()
                }.getOrDefault("") else ""
                if(!full)labSession.enrichStateless(input,original,leftContext)
                else {
                    labSession.setLearningAllowed(isLearningWriteEnabled())
                    labSession.enrich(input, original, leftContext)
                }
            }
        }.getOrDefault(original)
''')
after(ime,'override fun onDestroy() {','        labSession.shutdown()')
for anchor in ['override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {',
               'override fun onFinishInput() {','override fun onFinishInputView(finishingInput: Boolean) {']:
    after(ime,anchor,'        labSession.finish()')
after(ime,'super.onStartInputView(editorInfo, restarting)','        runCatching { labSession.begin(editorInfo) }')
replace(ime,'''currentCandidateStripCandidates = candidates
        currentCandidateStripFullCandidates = fullCandidates
        currentCandidateStripInput =''','''currentCandidateStripCandidates = labCandidates(input, candidates)
        currentCandidateStripFullCandidates = if (candidates === fullCandidates)
            currentCandidateStripCandidates else labCandidates(input, fullCandidates)
        currentCandidateStripInput =''')
# Preserve Lab candidates across alternate publishers, notably asynchronous Zenz strip updates.
replace(ime,'''                currentCandidateStripCandidates = candidates
                if (candidates.isEmpty()) {''','''                currentCandidateStripCandidates = if(input!=null)labCandidates(input,candidates) else candidates
                if(input!=null && input==inputString.value && candidates.isNotEmpty() && !isHenkan.get() &&
                    currentInputModeForSession==InputMode.ModeJapanese && !currentInputType.isPassword() &&
                    !suppressSuggestions && dictionaryInputConnection==null && stringInTail.get().isEmpty() &&
                    !isBunsetsuCursorMoveSessionActive() &&
                    (qwertyMode.value==TenKeyQWERTYMode.TenKeyQWERTYRomaji || qwertyMode.value==TenKeyQWERTYMode.TenKeyQWERTY)){
                    // An asynchronous short-list publisher may be the first result for this input.
                    // Never reuse expanded candidates belonging to the preceding composition.
                    currentCandidateStripFullCandidates=if(input==currentCandidateStripInput && currentCandidateStripFullCandidates.isNotEmpty())
                        labCandidates(input,currentCandidateStripFullCandidates)
                    else currentCandidateStripCandidates
                }
                if (candidates.isEmpty()) {''')
replace(ime,'''                currentCandidateStripCandidates = candidates
                currentCandidateStripFullCandidates = fullCandidates
                currentCandidateStripInput =''','''                currentCandidateStripCandidates = if(input!=null)labCandidates(input,candidates) else candidates
                currentCandidateStripFullCandidates = if(candidates===fullCandidates)currentCandidateStripCandidates
                    else if(input!=null)labCandidates(input,fullCandidates) else fullCandidates
                currentCandidateStripInput =''')
replace(ime,'''handleQwertyKeyRelease(qwertyKey, tap, variations, GestureType.Tap)''','''val beforeLab = inputString.value
                    handleQwertyKeyRelease(qwertyKey, tap, variations, GestureType.Tap)
                    runCatching {
                        if (labSafe()) labSession.record(beforeLab, inputString.value, tap,
                            qwertyKey == QWERTYKey.QWERTYKeyDelete)
                        else if (!currentInputType.isPassword() && !suppressSuggestions && dictionaryInputConnection==null &&
                            currentInputModeForSession==InputMode.ModeJapanese && stringInTail.get().isEmpty() &&
                            !isHenkan.get() && !isBunsetsuCursorMoveSessionActive())
                            labSession.recordReadOnly(beforeLab,inputString.value,tap,qwertyKey == QWERTYKey.QWERTYKeyDelete)
                    }''')
after(ime,'''private fun configureQwertyView(
        qwertyView: QWERTYKeyboardView,
        mainView: MainLayoutBinding,
    ) {''','''
        qwertyView.labSample = { c, x, y -> if (labSafe()) labSession.sample(c,x,y) }
        qwertyView.labOffset = { c -> if (labSafe()) labSession.offset(c) else null }
''')
after(ime,'val editTarget = sizeEditTarget(mode)\n        val independentTarget = independentSizeTarget(editTarget) ?: return legacy','''
        if (isPortrait && editTarget == KeyboardLayoutEditTarget.Romaji && !isKeyboardLayoutEditModeActive()) {
            val prefs = getSharedPreferences("lab01", 0)
            if (prefs.getBoolean("enabled",true) && prefs.getBoolean("size",false))
                return legacy.copy(qwertyHeightPref=prefs.getInt("height",280).coerceIn(200,380),
                    qwertyWidthPref=prefs.getInt("width",100).coerceIn(75,100))
        }''')
# Count physical key touches without modifying release, long press or conversion.
after(q,'    private val qwertyMode: StateFlow<QWERTYMode> = _qwertyMode.asStateFlow()','''
    fun labStatsLayer(): String {
        val locale = if (romajiModeState.value) "ja" else "en"
        val mode = when (qwertyMode.value) {
            QWERTYMode.Default -> "letters"
            QWERTYMode.Number -> "numbers"
            QWERTYMode.Symbol -> "symbols"
        }
        return "$locale-$mode"
    }
''')
after(ime,'                    Timber.d("Pressed Key: $qwertyKey")','''
                    runCatching {
                        if (labSafe()) labSession.recordKeyPress(qwertyView.labStatsLayer(), qwertyKey.toString())
                    }
''')
# Keep candidate selection styling and normal palette. Only tint non-highlighted normal candidates.
after(adapter,'        holder.itemView.isPressed = isHighlighted','''
        if (allowYomi && !isHighlighted && !isFormula && floatingPanelWidth<=0 &&
            holder.itemView.context.getSharedPreferences("lab01",0).let {
                it.getBoolean("enabled",true) && it.getBoolean("candidateInk",true)
            }) {
            val kind=lab.sumire.CandidateInk.kind(suggestion.string,suggestion.type.toInt())
            val light=androidx.core.graphics.ColorUtils.calculateLuminance(holder.text.currentTextColor)>0.5
            val color=when(kind){
                1 -> if(light) 0xff90caf9.toInt() else 0xff075ca8.toInt()
                2 -> if(light) 0xffce93d8.toInt() else 0xff76258d.toInt()
                3 -> if(light) 0xffffcc80.toInt() else 0xff9a4a00.toInt()
                else -> null
            }
            color?.let { holder.text.setTextColor(it) }
        }
''')
# Only remap an alphabetic hit to a neighbouring letter. Symbols and geometry edits are untouched.
replace(q,'    private fun findButtonUnder(x: Int, y: Int): View? {','''
    var labSample: ((Char, Float, Float) -> Unit)? = null
    var labOffset: ((Char) -> Pair<Float,Float>?)? = null

    private fun findButtonUnder(x: Int, y: Int): View? {
        val original = originalButtonUnder(x,y) ?: return null
        if (!geometry.isDefault || labOffset == null || qwertyMode.value != QWERTYMode.Default) return original
        return runCatching {
            val ch = (original as? QWERTYButton)?.glideKeyCharOrNull() ?: return original
            if (ch !in 'a'..'z') return original
            val delta = labOffset?.invoke(ch) ?: return original
            if(original.width<=0 || original.height<=0)return original
            // Only examine an edge tap. Compare both keys' learned centers and require a margin.
            val dx=(x-original.x)/original.width-0.5f
            val dy=(y-original.y)/original.height-0.5f
            if(kotlin.math.abs(dx)<0.36f && kotlin.math.abs(dy)<0.36f)return original
            fun distance(v:View,offset:Pair<Float,Float>):Float {
                val a=(x-v.x)/v.width-0.5f-offset.first
                val b=(y-v.y)/v.height-0.5f-offset.second
                return a*a+b*b
            }
            var best=original
            var cost=distance(original,delta)-0.08f
            val sx=(original.width*0.14f).toInt().coerceAtLeast(1)
            val sy=(original.height*0.14f).toInt().coerceAtLeast(1)
            val seen=mutableSetOf<View>(original)
            for(px in intArrayOf(-sx,0,sx))for(py in intArrayOf(-sy,0,sy)){
                val next=originalButtonUnder(x+px,y+py) as? QWERTYButton ?: continue
                if(!seen.add(next) || next.width<=0 || next.height<=0)continue
                val letter=next.glideKeyCharOrNull() ?: continue
                if(letter !in 'a'..'z')continue
                val offset=labOffset?.invoke(letter) ?: continue
                val d=distance(next,offset)
                if(d<cost){best=next;cost=d}
            }
            best
        }.getOrDefault(original)
    }

    private fun originalButtonUnder(x: Int, y: Int): View? {''')
after(q,'override fun onTouchEvent(event: MotionEvent): Boolean {','''
        if (!isCursorMode && geometry.isDefault && qwertyMode.value == QWERTYMode.Default &&
            (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN)) {
            runCatching {
                val x = event.getX(event.actionIndex)
                val y = event.getY(event.actionIndex)
                val key = originalButtonUnder(x.toInt(),y.toInt()) as? QWERTYButton
                val c = key?.glideKeyCharOrNull()
                if (key != null && c != null && c in 'a'..'z' && key.width>0 && key.height>0)
                    labSample?.invoke(c,(x-key.x)/key.width-0.5f,(y-key.y)/key.height-0.5f)
            }
        }''')
if abi == 'x86_64':
    after(target/'Lab.kt','        val mode=EditorPolicy.classify(editor.inputType,editor.imeOptions)','''        android.util.Log.i("LabTestKey","editor-policy "+mode)''')
    after(target/'Lab.kt','                    if(!replaced)refresh(snapshot.first)','''                    if (snapshot.second=="software" && answer=="software") android.util.Log.i("LabTestKey","core-ok")''')
    after(target/'Lab.kt','selectionRaw=trace.takeIf { it.first==input }?.second.orEmpty()','''
        if (c.string=="software") android.util.Log.i("LabTestKey","learn-prepared raw="+selectionRaw)''')
    after(target/'Lab.kt','if(adaptiveOn())LocalPrediction.learn(context,pending.first,raw,pending.second,preceding)','''
            if (pending.second=="software") android.util.Log.i("LabTestKey","learn-accepted raw="+raw)''')
    after(target/'LocalPrediction.kt','status=if(loaded.isSuccess)"復元済み" else if(!file(app).baseFile.exists())"学習データなし" else "復元失敗"','''
                    android.util.Log.i("LabTestKey","model-load "+status)''')
    replace(target/'LocalPrediction.kt','}.onSuccess { if(token==generation)status="保存済み" }','''}.onSuccess {
                if(token==generation)status="保存済み"
                android.util.Log.i("LabTestKey","model-saved")
            }''')
    after(target/'Lab.kt','val personal=if(full && adaptiveOn() && canLearn) LocalPrediction.suggest(input,raw,previousWord,typo) else emptyList()','''
        if (personal.contains("software") && (raw=="sof" || Words.normalize(input)=="そf")) android.util.Log.i("LabTestKey","adaptive-ok")''')
    after(target/'Lab.kt','        val snapshot=trace','''        android.util.Log.i("LabTestKey","fixture raw="+snapshot.second+" shown="+snapshot.first)''')
    after(q,'super.onLayout(changed, left, top, right, top + base)','''
        post {
            if (isShown) for ((child, key) in qwertyButtonMap) {
                if (!child.isShown || child.width<=0 || child.height<=0) continue
                val pos=IntArray(2)
                child.getLocationOnScreen(pos)
                android.util.Log.i("LabTestKey", "physical ${key.toString()} ${pos[0]+child.width/2} ${pos[1]+child.height/2}")
            }
            if (isShown) for (child in getVisibleQwertyLetterViews()) {
                val letter = (child as? QWERTYButton)?.glideKeyCharOrNull() ?: continue
                val pos = IntArray(2)
                child.getLocationOnScreen(pos)
                android.util.Log.i("LabTestKey", "$letter ${pos[0]+child.width/2} ${pos[1]+child.height/2}")
            }
        }''')

    # Observe the actual resolved content, including async Core and Zenz refresh paths.
    after(ime,'        currentCandidateStripContent = content','''
        val fixtureInput=inputString.value
        if(currentCandidateStripInput==fixtureInput){
            for(word in listOf("outlook","netflix","manakana","Microsoft","Photoshop","streaming","Microsoftの","message","storage","monitor","license","eマウント","Cドライブ","Tシャツ","F値","f値","B型","X線")){
                val a=content is CandidateStripContent.Candidates && content.candidates.any { it.string.equals(word,ignoreCase=true) }
                val b=fullContent is CandidateStripContent.Candidates && fullContent.candidates.any { it.string.equals(word,ignoreCase=true) }
                if(a && b) android.util.Log.i("LabTestKey",word+"-both-lists")
            }
            if(fixtureInput=="えまうんと" && content is CandidateStripContent.Candidates){
                val names=content.candidates.map { it.string }
                val iMount=names.indexOf("eマウント")
                val iAmount=names.indexOfFirst { it.equals("amount",ignoreCase=true) }
                val hasRaw=names.any { it.equals("emaunnto",ignoreCase=true) }
                if(iMount>=0 && (iAmount<0 || iMount<iAmount) && !hasRaw)
                    android.util.Log.i("LabTestKey","order-emaunto-ok")
            }
            if(fixtureInput=="あいこん" && content is CandidateStripContent.Candidates){
                val names=content.candidates.map { it.string }
                android.util.Log.i("LabTestKey","aikon-top "+names.take(8).joinToString(","))
                if(names.firstOrNull()=="アイコン")
                    android.util.Log.i("LabTestKey","order-aikon-ok")
            }
            if(fixtureInput=="あいこんが" && content is CandidateStripContent.Candidates){
                val names=content.candidates.map { it.string }
                android.util.Log.i("LabTestKey","aikonga-top "+names.take(8).joinToString(","))
                if(names.firstOrNull()=="アイコンが")
                    android.util.Log.i("LabTestKey","order-aikonga-ok")
            }
            val hasStrip=content is CandidateStripContent.Candidates && content.candidates.any { it.sourceId==lab.sumire.NumberStrip.SOURCE_ID }
            if(hasStrip) android.util.Log.i("LabTestKey","numstrip-active "+fixtureInput)
        }
        if(currentCandidateStripInput==fixtureInput && lab.sumire.Words.dictionaryRaw(fixtureInput)=="gmail"){
            val normalHas=content is CandidateStripContent.Candidates &&
                content.candidates.any { it.string.equals("gmail",ignoreCase=true) }
            val fullHas=fullContent is CandidateStripContent.Candidates &&
                fullContent.candidates.any { it.string.equals("gmail",ignoreCase=true) }
            android.util.Log.i("LabTestKey","gmail-state normal=$normalHas expanded=$fullHas")
            if(normalHas && fullHas) android.util.Log.i("LabTestKey","gmail-both-lists")
        }
''')
    after(ime,'customScreenCandidateResult.value = input to candidates\n        candidatePublishVersion++','''
        val strip = mainLayoutBinding?.suggestionRecyclerView
        strip?.postDelayed({
            if(input=="あい" && suggestionAdapter?.suggestions?.any { it.string=="AI" }==true &&
                suggestionAdapter?.suggestions?.any { it.string=="ai" }==true)
                android.util.Log.i("LabTestKey","ai-candidates")
            val target = if (input=="みり") "mm" else if(input!="software" && currentCandidateStripCandidates.any { it.string=="software" }) "software" else "QWERTY"
            val index = suggestionAdapter?.suggestions?.indexOfFirst { it.string==target } ?: -1
            if (index >= 0) {
                val found=strip.findViewHolderForAdapterPosition(index)?.itemView
                if (found!=null && found.isShown) {
                    val pos=IntArray(2)
                    found.getLocationOnScreen(pos)
                    android.util.Log.i("LabTestKey","${when(target) { "mm" -> "unit"; "software" -> "predict"; else -> "candidate" }} ${pos[0]+found.width/2} ${pos[1]+found.height/2}")
                }
            }
        },350L)
''')
    after(main_act,'''            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = bars.bottom,
            )''','''            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            android.util.Log.i("LabTestInsets","${bars.top} ${bars.bottom} ${ime.bottom}")
''')
    after(target/'LabSettingsBinder.kt','contentDescription = "Lab input"','''            addTextChangedListener(object:android.text.TextWatcher{
                override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int) {}
                override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int) {}
                override fun afterTextChanged(s:android.text.Editable?) {
                    val stage=when(s.toString()){
                        "くわ" -> 1
                        "QWERTY" -> 2
                        "QWERTYあい" -> 3
                        else -> 0
                    }
                    android.util.Log.i("LabTestKey","stage $stage")
                }
            })
''')
    after(root/'symbol_keyboard/src/main/java/com/kazumaproject/symbol_keyboard/CustomSymbolKeyboardView.kt',
          '        clipboardGroupTabRow.removeAllViews()',
          '        android.util.Log.i("LabTestKey", "builtin-clipboard-tabs " + tabs.joinToString("|") { it.label })')
    after(root/'symbol_keyboard/src/main/java/com/kazumaproject/symbol_keyboard/CustomSymbolKeyboardView.kt',
          '                bottomBarView.visibility = if (isClip) View.GONE else View.VISIBLE',
          '                if (isClip) android.util.Log.i("LabTestKey", "builtin-clipboard-bars bar=${clipboardGroupBar.visibility} cat=${categoryTab.visibility} bottom=${bottomBarView.visibility}")')
    after(ime,
          'val heightPx = geometryHeight(activeGeometryView, geometry, adjustedBaseHeight, candidateAreaHeight + dockedCandidateChromeHeight)',
          '        android.util.Log.i("LabTestKey", "lab-qwerty-height $heightPx base=$baseHeightPx adj=$adjustedBaseHeight")')

replace(ime,'''private fun convertScreenQwerty(converter: RomajiKanaConverter, text: String): String =
        if (isDefaultRomajiHenkanMap) converter.convertQWERTYZenkaku(text)
        else customRomajiScreenConverter?.convert(text) ?: text''','''private fun convertScreenQwerty(converter: RomajiKanaConverter, text: String): String {
        if (!isDefaultRomajiHenkanMap) return customRomajiScreenConverter?.convert(text) ?: text
        val kana = converter.convertQWERTYZenkaku(text)
        return runCatching {
            if (labSafe() && stringInTail.get().isEmpty()) labSession.preview(text,kana) { source -> converter.convertQWERTYZenkaku(source) } else kana
        }.getOrDefault(kana)
    }''')

# Reuse upstream zero-query freshness, privacy gates and candidate commit handling.
after(ime,'        val allowLearnedBigram = learnedRepositoryForSuggestion() != null\n        val activeLearningStrength = learningStrength', '''
        val labNext = if (labSafe() && isLearningWriteEnabled() && currentInputModeForSession == InputMode.ModeJapanese) {
            labSession.setLearningAllowed(true)
            labSession.nextWords(key).filterNot { NgWordMatcher.matchesAny(key, it, ngWords) }.map { word ->
                Candidate(string=word,type=ZERO_QUERY_CANDIDATE_TYPE,length=word.length.toUByte(),score=0)
            }
        } else emptyList()
''')
replace(ime,'                if (!includeEnglish) return@withContext existing','                if (!includeEnglish) return@withContext labNext + existing')
replace(ime,'                existing + continuations','                labNext + existing + continuations')
after(ime,'    private var zeroQueryCandidates: List<Candidate> = emptyList()', '    private var labPersonalZeroQuery = emptyList<Candidate>()')
after(ime,'    private fun clearZeroQueryShownState(refresh: Boolean = true) {','        labPersonalZeroQuery = emptyList()')
after(ime,'    private fun clearZeroQueryAllState(refresh: Boolean = true) {','        labPersonalZeroQuery = emptyList()')
after(ime,'    private fun commitZeroQueryCandidate(candidate: Candidate) {','''
        if (candidate in labPersonalZeroQuery && (!labSafe() || !isLearningWriteEnabled())) {
            clearZeroQueryAllState(refresh = true)
            return
        }
''')
after(ime,'            zeroQueryCandidates = candidates','''
            labPersonalZeroQuery = if (labSafe() && isLearningWriteEnabled()) labNext else emptyList()
            if (labNext.isNotEmpty() && labPersonalZeroQuery.isEmpty()) {
                zeroQueryCandidates = candidates.filterNot { it in labNext }
                if (zeroQueryCandidates.isEmpty()) { clearZeroQueryShownState(refresh = true); return@launch }
            }
''')

# A choice qualifies for learning only while the original click is executing and the editor accepts it.
replace(ime, "            processCandidate(\n                candidate = candidate,\n                insertString = insertString,\n                currentInputMode = currentInputMode,\n                position = position\n            )\n            setCursorLeftAfterCommitPair(candidate.string)", "            runCatching {\n                if (labSafe() && stringInTail.get().isEmpty() && currentInputMode == InputMode.ModeJapanese) {\n                    labSession.setLearningAllowed(isLearningWriteEnabled())\n                    labSession.prepareSelection(insertString,candidate,position) { count ->\n                        currentInputConnection?.getTextBeforeCursor(count,0)?.toString().orEmpty()\n                    }\n                }\n            }\n            try {\n                processCandidate(\n                    candidate = candidate,\n                    insertString = insertString,\n                    currentInputMode = currentInputMode,\n                    position = position\n                )\n            } finally { labSession.endSelection() }\n            setCursorLeftAfterCommitPair(candidate.string)")
after(ime,'val committed = connection.commitText(p0, p1)','''        runCatching {
            labSession.setLearningAllowed(labSafe() && isLearningWriteEnabled())
            labSession.committed(p0?.toString(),committed)
        }''')

# Word-oriented learning: use verified conversion path when a full candidate is committed.
# Keep actual committed text and context unchanged, but avoid storing a whole phrase as a unigram.
learning_session = package/'learning/session/ConversionLearningSession.kt'
replace(learning_session, '        policy: LearningEligibilityPolicy = LearningEligibilityPolicy(),\n    ): CompletedLearningSession?', '        policy: LearningEligibilityPolicy = LearningEligibilityPolicy(),\n        labWordOnly: Boolean = false,\n    ): CompletedLearningSession?')
replace(ime, '        val completed = conversionLearningSession.finishWithContext(\n            learnFirstCandidate', '        val completed = conversionLearningSession.finishWithContext(\n            labWordOnly = labSafe(),\n            learnFirstCandidate')
replace(learning_session, '        val entries = (segmentEntries + completeEntry).distinctBy { it.input to it.out }', '''        val entries = (segmentEntries + completeEntry).mapNotNull { entry ->
            if (!labWordOnly) return@mapNotNull entry
            if (entry.isPhrase) return@mapNotNull null
            val unit = lab.sumire.AdaptiveLexicon.learningUnit(entry.input, entry.out)
            if (unit[1] == entry.out) entry
            else entry.copy(input = unit[0], out = unit[1], leftId = null, rightId = null)
        }.distinctBy { it.input to it.out }''')
replace(ime, '''        conversionLearningSession.beginIfNeeded(originalReading)
        conversionLearningSession.record(
            LearningFragment(
                reading = segmentReading,''', '''        conversionLearningSession.beginIfNeeded(originalReading)
        val labPath = candidate.conversionSegments
        if (labSafe() && complete && originalReading == segmentReading &&
            SpecialCandidateKind.fromType(candidate.type) == null &&
            labPath.size > 1 && labPath.first().inputStart == 0 &&
            labPath.last().inputEnd == segmentReading.length &&
            labPath.all { it.inputStart >= 0 && it.inputEnd <= segmentReading.length && it.inputStart < it.inputEnd } &&
            labPath.zipWithNext().all { (a, b) -> a.inputEnd == b.inputStart } &&
            labPath.joinToString("") { it.output } == output
        ) {
            labPath.forEach { part ->
                val reading = segmentReading.substring(part.inputStart, part.inputEnd)
                // Identical short kana are grammatical context, not useful dictionary additions.
                conversionLearningSession.record(
                    LearningFragment(
                        reading = reading,
                        output = part.output,
                        candidateType = candidate.type,
                        candidateScore = candidate.score,
                        candidateIndex = if (reading == part.output && reading.length <= 2) 0 else candidateIndex,
                        explicitlySelected = explicitlySelected && !(reading == part.output && reading.length <= 2),
                    )
                )
            }
            persistCompletedLearningSession()
            return
        }
        conversionLearningSession.record(
            LearningFragment(
                reading = segmentReading,''')
