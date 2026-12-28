"""Lock user-facing layout selection to JP/EN ROMAJI without deleting stored layouts."""
from pathlib import Path
from patch_utils import replace


def apply(main: Path):
    package = main / "java/com/kazumaproject/markdownhelperkeyboard"
    settings = package / "setting_activity"
    ui = settings / "ui"
    res = main / "res"

    # All settings and preview callers see the same family as the IME. Keep the
    # serialized preference untouched so a future migration can restore it.
    prefs = settings / "AppPreference.kt"
    replace(prefs, '''    var keyboard_order: List<KeyboardType>
        get() {
            val fallback = defaultKeyboardOrder()
            if (!preferences.contains(KEYBOARD_ORDER.first)) return fallback
            val json = preferences.getString(KEYBOARD_ORDER.first, gson.toJson(fallback))
            return parseKeyboardOrder(json, fallback, preserveEmpty = true)
        }
        set(value) = preferences.edit {
            val json = gson.toJson(value)
            it.putString(KEYBOARD_ORDER.first, json)
        }''', '''    var keyboard_order: List<KeyboardType>
        get() = listOf(KeyboardType.ROMAJI)
        set(value) {
            // Sumire Lab uses one JP/EN QWERTY family. Preserve legacy stored order.
        }''')

    # Current unified size/position screen, not the obsolete ViewPager editors.
    geometry = ui / "keyboard_geometry/UnifiedKeyboardSettingsFragment.kt"
    replace(geometry, 'private var type = PreviewKeyboard.TENKEY', 'private var type = PreviewKeyboard.ROMAJI')
    replace(geometry, '    private var dedicated = false\n', '')
    replace(geometry, '''        type = savedInstanceState?.getString("type")?.let { runCatching { PreviewKeyboard.valueOf(it) }.getOrNull() }
            ?: argument?.let { runCatching { PreviewKeyboard.valueOf(it) }.getOrNull() } ?: PreviewKeyboard.TENKEY
        dedicated = type == PreviewKeyboard.GOJUON || type == PreviewKeyboard.CUSTOM
        landscape =''', '''        // Dedicated custom/Gojuon editors may still be reached by legacy management.
        // The ordinary size screen must always edit the active ROMAJI preference.
        type = when (argument) {
            "GOJUON" -> PreviewKeyboard.GOJUON
            "CUSTOM" -> PreviewKeyboard.CUSTOM
            else -> PreviewKeyboard.ROMAJI
        }
        sizeDrafts.keys.retainAll { it.startsWith("${target().name}:") }
        landscape =''')
    replace(geometry, '''        if (!dedicated) {
            top.addView(label(R.string.keyboard_layout_type))
            val types = radio(listOf(1 to R.string.keyboard_layout_tenkey, 2 to R.string.keyboard_layout_qwerty,
                3 to R.string.keyboard_layout_sumire, 4 to R.string.keyboard_layout_romaji, 5 to R.string.keyboard_layout_morse), vertical = true)
            types.id = R.id.keyboard_layout_type_selector
            types.check(when (type) { PreviewKeyboard.QWERTY -> 2; PreviewKeyboard.SUMIRE -> 3; PreviewKeyboard.ROMAJI -> 4; PreviewKeyboard.MORSE -> 5; else -> 1 })
            top.addView(types)
            types.setOnCheckedChangeListener { _, id ->
                type = when (id) { 2 -> PreviewKeyboard.QWERTY; 3 -> PreviewKeyboard.SUMIRE; 4 -> PreviewKeyboard.ROMAJI; 5 -> PreviewKeyboard.MORSE; else -> PreviewKeyboard.TENKEY }
                loadValues(); rebuildPreview(); buildBody()
            }
        }
''', '')
    replace(geometry, '''        top.addView(MaterialButton(ctx, null, MaterialR.attr.materialButtonOutlinedStyle).apply {
            isAllCaps = false
            setText(R.string.keyboard_layout_split_settings)
            setOnClickListener { navigateSafely(R.id.splitKeyboardPreferenceFragment) }
        })
''', '')

    # Replace the selection screen's old reorder, voice permission and database
    # observation path with one stable settings link. Preserve shared display names.
    selection = ui / "keyboard_selection/KeyboardSelectionFragment.kt"
    source = selection.read_text()
    marker = 'fun Context.getKeyboardDisplayName('
    if source.count(marker) != 1 or source.count('class KeyboardSelectionFragment : Fragment()') != 1:
        raise RuntimeError(f"{selection}: unexpected selection screen")
    tail = source[source.index(marker):]
    selection.write_text('''package com.kazumaproject.markdownhelperkeyboard.setting_activity.ui.keyboard_selection

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.kazumaproject.markdownhelperkeyboard.R
import com.kazumaproject.markdownhelperkeyboard.databinding.FragmentKeyboardSelectionBinding
import com.kazumaproject.markdownhelperkeyboard.ime_service.state.KeyboardType
import com.kazumaproject.markdownhelperkeyboard.setting_activity.ui.setting.navigateSafely
import dagger.hilt.android.AndroidEntryPoint

/** Single-family settings entry. Japanese and English still switch within ROMAJI. */
@AndroidEntryPoint
class KeyboardSelectionFragment : Fragment() {
    private var _binding: FragmentKeyboardSelectionBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentKeyboardSelectionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.keyboardSelectionView.layoutManager = LinearLayoutManager(requireContext())
        binding.keyboardSelectionView.adapter = KeyboardSelectionAdapter {
            navigateSafely(R.id.qwertyRomajiPreferenceFragment)
        }
    }

    override fun onDestroyView() {
        binding.keyboardSelectionView.adapter = null
        _binding = null
        super.onDestroyView()
    }
}

''' + tail)
    adapter = ui / "keyboard_selection/KeyboardSelectionAdapter.kt"
    if adapter.read_text().count('internal class KeyboardSelectionAdapter(') != 1:
        raise RuntimeError(f"{adapter}: unexpected selection adapter")
    adapter.write_text('''package com.kazumaproject.markdownhelperkeyboard.setting_activity.ui.keyboard_selection

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.kazumaproject.markdownhelperkeyboard.R
import com.kazumaproject.markdownhelperkeyboard.databinding.ListItemKeyboardBinding
import com.kazumaproject.markdownhelperkeyboard.ime_service.state.KeyboardType

internal class KeyboardSelectionAdapter(
    private val onSettings: () -> Unit,
) : RecyclerView.Adapter<KeyboardSelectionAdapter.KeyboardViewHolder>() {
    override fun getItemCount() = 1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = KeyboardViewHolder(
        ListItemKeyboardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: KeyboardViewHolder, position: Int) {
        val binding = holder.binding
        val context = binding.root.context
        val name = context.getKeyboardDisplayName(KeyboardType.ROMAJI)
        binding.keyboardName.text = name
        binding.keyboardSettings.setText(R.string.settings_settings_short)
        binding.keyboardSettings.contentDescription = name + ". " + binding.keyboardSettings.text
        binding.keyboardSettings.setOnClickListener { onSettings() }
    }

    class KeyboardViewHolder(val binding: ListItemKeyboardBinding) : RecyclerView.ViewHolder(binding.root)
}
''')

    # Remove the unused views from these layouts, not merely disable them.
    screen = res / "layout/fragment_keyboard_selection.xml"
    replace(screen, '''    <TextView android:layout_width="match_parent" android:layout_height="wrap_content"
        android:padding="16dp" android:text="@string/settings_keyboard_enabled_help" android:textAppearance="?attr/textAppearanceBodyMedium" />
''', '')
    replace(screen, '''    <com.google.android.material.button.MaterialButton xmlns:app="http://schemas.android.com/apk/res-auto"
        android:id="@+id/keyboard_startup_settings" style="@style/Widget.Material3.Button.TextButton"
        android:layout_width="match_parent" android:layout_height="wrap_content" android:minHeight="56dp"
        android:layout_marginHorizontal="12dp" android:text="@string/settings_keyboard_startup_settings" />
''', '')
    row = res / "layout/list_item_keyboard.xml"
    replace(row, '''    <TextView android:id="@+id/keyboard_available_heading" android:layout_width="match_parent" android:layout_height="wrap_content"
        android:paddingTop="20dp" android:paddingBottom="8dp" android:paddingStart="4dp"
        android:text="@string/settings_keyboard_available" android:textAppearance="?attr/textAppearanceTitleSmall" android:visibility="gone" />
''', '')
    replace(row, '''        <ImageView android:id="@+id/drag_handle" android:layout_width="48dp" android:layout_height="48dp"
            android:padding="12dp" android:src="@drawable/ic_drag_handle" android:contentDescription="@string/drag_handle_description" android:visibility="gone" />
''', '')
    replace(row, '''            <TextView android:id="@+id/keyboard_selected_badge" android:layout_width="wrap_content" android:layout_height="wrap_content"
                android:layout_marginTop="4dp" android:textColor="?attr/colorPrimary" android:textAppearance="?attr/textAppearanceLabelMedium" android:visibility="gone" />
            <TextView android:id="@+id/keyboard_summary" android:layout_width="match_parent" android:layout_height="wrap_content"
                android:layout_marginTop="4dp" android:textAppearance="?attr/textAppearanceBodySmall" android:textColor="?attr/colorOnSurfaceVariant" android:visibility="gone" />
''', '')
    replace(row, '''        <com.google.android.material.materialswitch.MaterialSwitch android:id="@+id/keyboard_enabled"
            android:layout_width="wrap_content" android:layout_height="48dp" android:minWidth="56dp" android:paddingStart="4dp" android:paddingEnd="4dp" />
''', '')

    # The old direct-number editor used the separate English QWERTY/TenKey
    # preferences. Route its legacy destination to the unified ROMAJI editor,
    # which already provides exact numeric values in its overflow menu.
    nav = res / "navigation/mobile_navigation.xml"
    replace(nav, '''android:name="com.kazumaproject.markdownhelperkeyboard.setting_activity.ui.keyboard_size_direct_input.KeyboardSizeDirectInputFragment"''',
        '''android:name="com.kazumaproject.markdownhelperkeyboard.setting_activity.ui.keyboard_geometry.UnifiedKeyboardSettingsFragment"''')
    replace(geometry, '''            R.id.keyboardSizeLandscapeFragment -> true
            else ->''', '''            R.id.keyboardSizeLandscapeFragment -> true
            R.id.keyboardSizeDirectInputFragment -> arguments?.getString("initialOrientation") == "landscape"
            else ->''')

    # Keep removed view IDs resolvable for old instrumentation sources, with no
    # associated runtime view. The stock upstream multi-layout tests are not
    # the behavioral contract of this QWERTY-only fork.
    (res / "values/lab_qwerty_compat_ids.xml").write_text('''<resources>
    <item type="id" name="keyboard_startup_settings" />
    <item type="id" name="keyboard_available_heading" />
    <item type="id" name="keyboard_enabled" />
    <item type="id" name="keyboard_selected_badge" />
    <item type="id" name="keyboard_summary" />
</resources>
''')
    replace(res / "values/strings.xml",
        '<string name="keyboard_selection_fragment_summary">Choose which keyboard layouts are available and their order</string>',
        '<string name="keyboard_selection_fragment_summary">Configure the QWERTY (Romaji) keyboard</string>')
    replace(res / "values-ja/strings.xml",
        '<string name="keyboard_selection_fragment_summary">利用するキーボードの種類と並び順を設定します</string>',
        '<string name="keyboard_selection_fragment_summary">ローマ字QWERTYキーボードを設定します</string>')
    replace(res / "values/settings_home_redesign.xml",
        '<string name="settings_keyboard_list_summary">Enabled keyboards, order and individual settings</string>',
        '<string name="settings_keyboard_list_summary">QWERTY (Romaji) settings</string>')
    replace(res / "values-ja/settings_home_redesign.xml",
        '<string name="settings_keyboard_list_summary">使うキーボード・並び順・個別設定</string>',
        '<string name="settings_keyboard_list_summary">ローマ字QWERTYの設定</string>')
