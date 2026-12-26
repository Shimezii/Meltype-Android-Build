"""Patch both the floating clipboard and the built-in symbol-keyboard clipboard with unified group tabs and a 2-column card grid."""
from pathlib import Path
import sys


def _replace(file: Path, old: str, new: str):
    s = file.read_text()
    if s.count(old) != 1:
        raise RuntimeError(f"{file}: expected one anchor: {old[:100]}")
    file.write_text(s.replace(old, new))


def apply(file: Path):
    """Patch FloatingClipboardView.kt to use shared ClipboardOrganizer, group tabs, and 2-column cards."""
    _replace(
        file,
        'import androidx.recyclerview.widget.LinearLayoutManager',
        'import androidx.recyclerview.widget.GridLayoutManager\nimport android.widget.HorizontalScrollView',
    )
    _replace(
        file,
        '    private val adapter = Items()',
        '''    private val groups = lab.sumire.ClipboardGroups(context)
    private var allItems = emptyList<ClipboardItem>()
    private var selectedTab = -1
    private val tabRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(2), dp(2), dp(2), dp(4))
    }
    private val tabScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        isFocusable = false
        addView(tabRow, ViewGroup.LayoutParams(-2, -2))
    }
    private val adapter = Items()''',
    )
    _replace(
        file,
        '''    private val recycler = RecyclerView(context).apply {
        layoutManager = LinearLayoutManager(context)
        adapter = this@FloatingClipboardView.adapter
    }''',
        '''    private val gridLayout = GridLayoutManager(context, 2).apply {
        spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (position in 0 until adapter.itemCount && adapter.currentList.getOrNull(position) is Row.Header) 2 else 1
            }
        }
    }
    private val recycler = RecyclerView(context).apply {
        layoutManager = gridLayout
        adapter = this@FloatingClipboardView.adapter
    }''',
    )
    _replace(
        file,
        '''            addView(history, LinearLayout.LayoutParams(-1, dp(48)))
            addView(error, LinearLayout.LayoutParams(-1, -2))''',
        '''            addView(history, LinearLayout.LayoutParams(-1, dp(44)))
            addView(tabScroll, LinearLayout.LayoutParams(-1, -2))
            addView(error, LinearLayout.LayoutParams(-1, -2))''',
    )
    _replace(
        file,
        '''        val visible = items.filter { it !== ClipboardItem.Empty }
        val rows = buildList {
            val pinned = visible.filter { it.pinned() }
            val unpinned = visible.filterNot { it.pinned() }
            if (pinned.isNotEmpty()) {
                add(Row.Header(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_pinned))
                addAll(pinned.map { Row.Content(it) })
            }
            if (unpinned.isNotEmpty()) {
                add(Row.Header(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_unpinned))
                addAll(unpinned.map { Row.Content(it) })
            }
        }''',
        '''        allItems = items
        val organized = lab.sumire.ClipboardOrganizer.organize(
            items = items,
            groups = groups,
            selectedTab = selectedTab,
            pinnedHeader = context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_pinned),
            unpinnedHeader = context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_unpinned),
        )
        rebuildTabs(organized.tabs)
        val rows = buildList {
            organized.sections.forEach { section ->
                if (section.title.isNotBlank()) add(Row.Header(section.key, section.title))
                addAll(section.items.map { Row.Content(it) })
            }
        }''',
    )
    _replace(
        file,
        '''        empty.visibility = if (visible.isEmpty()) VISIBLE else GONE
        adapter.submitList(rows)
    }''',
        '''        empty.visibility = if (rows.isEmpty()) VISIBLE else GONE
        adapter.submitList(rows)
    }

    private fun rebuildTabs(tabs: List<lab.sumire.ClipboardOrganizer.TabSpec>) {
        tabRow.removeAllViews()
        val activeInk = if (ColorUtils.calculateLuminance(accent) > 0.5) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        tabs.forEach { tab ->
            val active = selectedTab == tab.slot
            val chip = TextView(context).apply {
                text = tab.label
                textSize = 12f
                isFocusable = false
                setSingleLine(true)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                setTextColor(if (active) activeInk else inkColor)
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(if (active) accent else this@FloatingClipboardView.colors.candidate)
                }
                KeyboardFontApplicator.apply(this, font)
                setOnClickListener {
                    if (selectedTab != tab.slot) {
                        selectedTab = tab.slot
                        updateItems(allItems)
                    }
                }
            }
            tabRow.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }
    }''',
    )
    _replace(
        file,
        '''        if (!busy && !editing) onAction(item, action)''',
        '''        if (!busy && !editing) {
            if (action == ClipboardItemAction.DELETE) {
                groups.remove(item.id())
                updateItems(allItems)
            } else if (action == ClipboardItemAction.UNPIN) {
                if (!groups.isAutoOrganizeEnabled()) groups.assign(item.id(), -1)
                updateItems(allItems)
            }
            onAction(item, action)
        }''',
    )
    _replace(
        file,
        '''    private fun showMenu(anchor: View, item: ClipboardItem) {
        dismissMenu()
        val actions = listOf(
            ClipboardItemAction.PASTE to com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_paste,
            (if (item.pinned()) ClipboardItemAction.UNPIN else ClipboardItemAction.PIN) to
                (if (item.pinned()) com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_unpin
                else com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_pin),
            ClipboardItemAction.DELETE to com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_delete,
        )''',
        '''    private fun showMenu(anchor: View, item: ClipboardItem, chooseGroup: Boolean = false) {
        dismissMenu()
        val actions: List<Pair<String, () -> Unit>> = if (chooseGroup) {
            (0 until lab.sumire.ClipboardGroups.COUNT).map { slot ->
                groups.name(slot) to {
                    if (!busy && !editing && item.id() > 0) {
                        groups.assign(item.id(), slot)
                        if (!item.pinned()) dispatch(item, ClipboardItemAction.PIN)
                        updateItems(allItems)
                    }
                }
            } + listOf("分類なし（ピン留め維持）" to {
                groups.assign(item.id(), -1)
                updateItems(allItems)
            })
        } else listOf(
            context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_paste) to { dispatch(item, ClipboardItemAction.PASTE) },
            context.getString(if (item.pinned()) com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_unpin
                else com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_pin) to {
                dispatch(item, if (item.pinned()) ClipboardItemAction.UNPIN else ClipboardItemAction.PIN)
            },
            "グループに分類" to { showMenu(anchor, item, true) },
            context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_delete) to { dispatch(item, ClipboardItemAction.DELETE) },
        )''',
    )
    _replace(file, '''        actions.forEach { (action, resource) ->''', '''        actions.forEach { (title, action) ->''')
    _replace(file, '''                setText(resource); textSize = 16f; setTextColor(inkColor)''', '''                text = title; textSize = 16f; setTextColor(inkColor)''')
    _replace(file, '''                tag = action\n''', '')
    _replace(file, '''                setOnClickListener { popup.dismiss(); dispatch(item, action) }''', '''                setOnClickListener { popup.dismiss(); action() }''')
    _replace(
        file,
        '''        empty.setTextColor(inkColor)
        error.setTextColor(inkColor)
        adapter.notifyDataSetChanged()''',
        '''        empty.setTextColor(inkColor)
        error.setTextColor(inkColor)
        updateItems(allItems)
        adapter.notifyDataSetChanged()''',
    )
    _replace(file, '''        data class Header(val resource: Int) : Row''', '''        data class Header(val key: String, val title: String) : Row''')
    _replace(file, '''a is Row.Header && b is Row.Header -> a.resource == b.resource''', '''a is Row.Header && b is Row.Header -> a.key == b.key''')
    _replace(
        file,
        '''        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(8), dp(12), dp(8))
                isFocusable = false
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply {
                    setMargins(dp(2), dp(3), dp(2), dp(3))
                }
            }
            val text = TextView(context).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END }
            val image = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            row.addView(text, LinearLayout.LayoutParams(-1, -2))
            row.addView(image, LinearLayout.LayoutParams(-1, dp(120)))
            return Holder(row, text, image)
        }''',
        '''        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.TOP
                setPadding(dp(10), dp(8), dp(10), dp(8))
                isFocusable = false
                layoutParams = RecyclerView.LayoutParams(-1, -2).apply {
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                }
            }
            val badge = TextView(context).apply {
                textSize = 11f
                gravity = Gravity.END
                setSingleLine(true)
            }
            val text = TextView(context).apply { maxLines = 3; ellipsize = TextUtils.TruncateAt.END }
            val image = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
            row.addView(badge, LinearLayout.LayoutParams(-1, -2))
            row.addView(text, LinearLayout.LayoutParams(-1, -2))
            row.addView(image, LinearLayout.LayoutParams(-1, dp(72)))
            return Holder(row, badge, text, image)
        }''',
    )
    _replace(
        file,
        '''            holder.text.setTextColor(inkColor)
            KeyboardFontApplicator.apply(holder.text, font)
            holder.image.setImageDrawable(null)
            holder.image.visibility = GONE
            holder.itemView.setOnClickListener(null)
            holder.itemView.setOnLongClickListener(null)
            when (val row = getItem(position)) {
                is Row.Header -> {
                    holder.text.setText(row.resource)
                    holder.text.textSize = 12f
                    holder.itemView.minimumHeight = dp(32)
                    holder.itemView.background = null
                    holder.itemView.isClickable = false
                    holder.itemView.contentDescription = null
                }
                is Row.Content -> {
                    val item = row.item
                    holder.text.textSize = 16f
                    holder.itemView.minimumHeight = dp(64)
                    holder.text.text = if (item is ClipboardItem.Text) item.text else context.getString(R.string.floating_clipboard_image)
                    if (item is ClipboardItem.Image) {
                        holder.image.visibility = VISIBLE
                        holder.image.setImageBitmap(item.bitmap)
                    }
                    holder.itemView.contentDescription = holder.text.text
                    holder.itemView.background = RippleDrawable(
                        ColorStateList.valueOf(ColorUtils.setAlphaComponent(inkColor, 32)),
                        GradientDrawable().apply { cornerRadius = dp(10).toFloat(); setColor(this@FloatingClipboardView.colors.candidate) }, null)
                    holder.itemView.setOnClickListener { dispatch(item, ClipboardItemAction.PASTE) }
                    holder.itemView.setOnLongClickListener {
                        if (!busy && !editing) showMenu(it, item)
                        true
                    }
                }
            }''',
        '''            holder.text.setTextColor(inkColor)
            holder.badge.setTextColor(ColorUtils.setAlphaComponent(inkColor, 180))
            KeyboardFontApplicator.apply(holder.text, font)
            KeyboardFontApplicator.apply(holder.badge, font)
            holder.image.setImageDrawable(null)
            holder.image.visibility = GONE
            holder.badge.visibility = GONE
            holder.itemView.setOnClickListener(null)
            holder.itemView.setOnLongClickListener(null)
            when (val row = getItem(position)) {
                is Row.Header -> {
                    holder.text.text = row.title
                    holder.text.textSize = 12f
                    holder.itemView.minimumHeight = dp(24)
                    holder.itemView.background = null
                    holder.itemView.isClickable = false
                    holder.itemView.contentDescription = null
                }
                is Row.Content -> {
                    val item = row.item
                    holder.text.textSize = 13.5f
                    holder.itemView.minimumHeight = dp(68)
                    holder.badge.text = lab.sumire.ClipboardOrganizer.badgeText(item, groups)
                    holder.badge.visibility = VISIBLE
                    holder.text.text = if (item is ClipboardItem.Text) item.text else context.getString(R.string.floating_clipboard_image)
                    if (item is ClipboardItem.Image) {
                        holder.image.visibility = VISIBLE
                        holder.image.setImageBitmap(item.bitmap)
                    }
                    holder.itemView.contentDescription = holder.text.text
                    holder.itemView.background = RippleDrawable(
                        ColorStateList.valueOf(ColorUtils.setAlphaComponent(inkColor, 32)),
                        GradientDrawable().apply { cornerRadius = dp(12).toFloat(); setColor(this@FloatingClipboardView.colors.candidate) }, null)
                    holder.itemView.setOnClickListener { dispatch(item, ClipboardItemAction.PASTE) }
                    holder.itemView.setOnLongClickListener {
                        if (!busy && !editing) showMenu(it, item)
                        true
                    }
                }
            }''',
    )
    _replace(
        file,
        '''    private class Holder(view: View, val text: TextView, val image: ImageView) : RecyclerView.ViewHolder(view)''',
        '''    private class Holder(view: View, val badge: TextView, val text: TextView, val image: ImageView) : RecyclerView.ViewHolder(view)''',
    )


def apply_builtin(root: Path):
    """Patch built-in symbol_keyboard clipboard UI:
    - Single compact 36dp top bar: fixed left ← back button + scrollable group tabs (with counts).
    - Hide upstream top clipboard toggle row (category_tab_layout) and bottom_bar in CLIPBOARD mode.
    - Compress section header and card margins/padding so 3+ rows of cards fit cleanly.
    """
    sym = root / 'symbol_keyboard/src/main'

    # 1. Replace top clipboard bar layout in both portrait and landscape symbol_keyboard_main_layout.xml
    for rel in ['res/layout/symbol_keyboard_main_layout.xml', 'res/layout-land/symbol_keyboard_main_layout.xml']:
        layout = sym / rel
        _replace(
            layout,
            '''    <!-- 中央の RecyclerView を左右ボタンの間に挟む -->
    <androidx.recyclerview.widget.RecyclerView
        android:id="@+id/symbol_candidate_recycler_view"
        android:layout_width="0dp"
        android:layout_height="0dp"
        android:overScrollMode="never"
        app:layout_constraintBottom_toTopOf="@id/bottom_bar"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/category_tab_layout" />''',
            '''    <LinearLayout
        android:id="@+id/clipboard_group_bar"
        android:layout_width="0dp"
        android:layout_height="36dp"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="4dp"
        android:paddingEnd="4dp"
        android:visibility="gone"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/category_tab_layout">

        <TextView
            android:id="@+id/clipboard_back_button"
            android:layout_width="34dp"
            android:layout_height="30dp"
            android:layout_marginEnd="4dp"
            android:contentDescription="戻る"
            android:gravity="center"
            android:text="←"
            android:textSize="18sp"
            android:textStyle="bold" />

        <HorizontalScrollView
            android:id="@+id/clipboard_group_tab_scroll"
            android:layout_width="0dp"
            android:layout_height="match_parent"
            android:layout_weight="1"
            android:clipToPadding="false"
            android:scrollbars="none">

            <LinearLayout
                android:id="@+id/clipboard_group_tab_row"
                android:layout_width="wrap_content"
                android:layout_height="match_parent"
                android:gravity="center_vertical"
                android:orientation="horizontal" />
        </HorizontalScrollView>
    </LinearLayout>

    <!-- 中央の RecyclerView を左右ボタンの間に挟む -->
    <androidx.recyclerview.widget.RecyclerView
        android:id="@+id/symbol_candidate_recycler_view"
        android:layout_width="0dp"
        android:layout_height="0dp"
        android:overScrollMode="never"
        app:layout_constraintBottom_toTopOf="@id/bottom_bar"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toBottomOf="@id/clipboard_group_bar" />''',
        )

    # 2. Compress clipboard_section_header.xml for maximum card rows
    (sym / 'res/layout/clipboard_section_header.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<com.google.android.material.textview.MaterialTextView xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/clipboard_header_text"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:paddingHorizontal="8dp"
    android:paddingTop="3dp"
    android:paddingBottom="1dp"
    android:textColor="?attr/colorOnSurfaceVariant"
    android:textSize="11sp"
    android:textStyle="bold" />
''')

    # 3. Compact 2-column clipboard_item_view.xml (margin 2dp, padding 8x4dp, cornerRadius 10dp, minHeight 50dp)
    (sym / 'res/layout/clipboard_item_view.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:layout_margin="2dp">

    <com.google.android.material.card.MaterialCardView
        android:id="@+id/clipboard_text_card_view"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:minHeight="50dp"
        app:cardCornerRadius="10dp"
        app:cardElevation="0dp"
        app:strokeWidth="0dp">

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:paddingStart="8dp"
            android:paddingTop="4dp"
            android:paddingEnd="8dp"
            android:paddingBottom="4dp">

            <com.google.android.material.textview.MaterialTextView
                android:id="@+id/clipboard_badge_text"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:gravity="end"
                android:maxLines="1"
                android:textSize="10sp" />

            <com.google.android.material.textview.MaterialTextView
                android:id="@+id/clipboard_text_view"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:ellipsize="end"
                android:gravity="start|top"
                android:maxLines="3"
                android:textAlignment="viewStart"
                android:textColor="?attr/colorOnSurface"
                android:textSize="12.5sp" />

            <com.google.android.material.imageview.ShapeableImageView
                android:id="@+id/clipboard_image_view"
                android:layout_width="match_parent"
                android:layout_height="56dp"
                android:layout_marginTop="2dp"
                android:scaleType="fitCenter"
                android:visibility="gone"
                app:shapeAppearanceOverlay="@style/ShapeAppearance.Material3.Corner.Medium" />

        </LinearLayout>

    </com.google.android.material.card.MaterialCardView>

</FrameLayout>
''')

    # 4. Patch ClipboardAdapter.kt to use ClipboardOrganizer badges, theme colors, and group assignment submenu
    adapter_file = sym / 'java/com/kazumaproject/symbol_keyboard/ClipboardAdapter.kt'
    _replace(
        adapter_file,
        '    private var onItemClickListener: ((ClipboardItem) -> Unit)? = null\n    private var onItemActionListener: ((ClipboardItem, ClipboardItemAction) -> Unit)? = null',
        '''    private var onItemClickListener: ((ClipboardItem) -> Unit)? = null
    private var onItemActionListener: ((ClipboardItem, ClipboardItemAction) -> Unit)? = null
    private var onGroupsChangedListener: (() -> Unit)? = null
    private var cardBgColor: Int? = null
    private var cardTextColor: Int? = null

    fun setOnGroupsChangedListener(listener: (() -> Unit)?) {
        this.onGroupsChangedListener = listener
    }

    fun setThemeColors(cardBg: Int, textColor: Int) {
        this.cardBgColor = cardBg
        this.cardTextColor = textColor
        notifyDataSetChanged()
    }''',
    )
    _replace(
        adapter_file,
        '''    inner class ClipboardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageView: ImageView = itemView.findViewById(R.id.clipboard_image_view)
        private val textCardView: MaterialCardView =
            itemView.findViewById(R.id.clipboard_text_card_view)
        private val textView: MaterialTextView = itemView.findViewById(R.id.clipboard_text_view)''',
        '''    inner class ClipboardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageView: ImageView = itemView.findViewById(R.id.clipboard_image_view)
        private val textCardView: MaterialCardView =
            itemView.findViewById(R.id.clipboard_text_card_view)
        private val badgeView: MaterialTextView = itemView.findViewById(R.id.clipboard_badge_text)
        private val textView: MaterialTextView = itemView.findViewById(R.id.clipboard_text_view)''',
    )
    _replace(
        adapter_file,
        '''        fun bind(item: ClipboardItem) {
            when (item) {
                is ClipboardItem.Image -> {
                    imageView.visibility = View.VISIBLE
                    textCardView.visibility = View.GONE
                    imageView.setImageBitmap(item.bitmap)
                    imageView.scaleType = ImageView.ScaleType.FIT_CENTER
                }

                is ClipboardItem.Text -> {
                    imageView.setImageDrawable(null)
                    imageView.visibility = View.GONE
                    textCardView.visibility = View.VISIBLE
                    textView.text = item.text
                    KeyboardFontApplicator.apply(textView, keyboardFontSnapshot)
                }

                is ClipboardItem.Empty -> {
                    imageView.setImageDrawable(null)
                    imageView.visibility = View.GONE
                    textCardView.visibility = View.GONE
                }
            }
        }''',
        '''        fun bind(item: ClipboardItem) {
            val groups = lab.sumire.ClipboardGroups(itemView.context)
            cardBgColor?.let { textCardView.setCardBackgroundColor(it) }
            cardTextColor?.let {
                textView.setTextColor(it)
                badgeView.setTextColor(androidx.core.graphics.ColorUtils.setAlphaComponent(it, 180))
            }
            when (item) {
                is ClipboardItem.Image -> {
                    textCardView.visibility = View.VISIBLE
                    badgeView.text = lab.sumire.ClipboardOrganizer.badgeText(item, groups)
                    badgeView.visibility = View.VISIBLE
                    textView.visibility = View.GONE
                    imageView.visibility = View.VISIBLE
                    imageView.setImageBitmap(item.bitmap)
                    imageView.scaleType = ImageView.ScaleType.FIT_CENTER
                    itemView.contentDescription = "画像"
                }

                is ClipboardItem.Text -> {
                    imageView.setImageDrawable(null)
                    imageView.visibility = View.GONE
                    textCardView.visibility = View.VISIBLE
                    badgeView.text = lab.sumire.ClipboardOrganizer.badgeText(item, groups)
                    badgeView.visibility = View.VISIBLE
                    textView.visibility = View.VISIBLE
                    textView.text = item.text
                    itemView.contentDescription = item.text
                    KeyboardFontApplicator.apply(textView, keyboardFontSnapshot)
                    KeyboardFontApplicator.apply(badgeView, keyboardFontSnapshot)
                }

                is ClipboardItem.Empty -> {
                    imageView.setImageDrawable(null)
                    imageView.visibility = View.GONE
                    textCardView.visibility = View.GONE
                }
            }
        }''',
    )
    _replace(
        adapter_file,
        '''    private fun showClipboardActionMenu(anchor: View, item: ClipboardItem) {
        dismissActivePopupMenu()
        val popupMenu = PopupMenu(anchor.context, anchor)
        activeClipboardMenuItems.clear()
        fun addAction(action: ClipboardItemAction, order: Int, titleResource: Int) {
            val title = anchor.context.getString(titleResource)
            val menuItem = popupMenu.menu.add(0, action.ordinal, order, title)
            activeClipboardMenuItems += menuItem to title
        }
        addAction(ClipboardItemAction.PASTE, 0, R.string.symbol_clipboard_action_paste)
        addAction(
            if (item.isPinned()) ClipboardItemAction.UNPIN else ClipboardItemAction.PIN,
            1,
            if (item.isPinned()) {
                R.string.symbol_clipboard_action_unpin
            } else {
                R.string.symbol_clipboard_action_pin
            },
        )
        addAction(ClipboardItemAction.DELETE, 2, R.string.symbol_clipboard_action_delete)
        popupMenu.setOnDismissListener {
            if (activeClipboardPopupMenu === popupMenu) {
                activeClipboardPopupMenu = null
                activeClipboardMenuItems.clear()
            }
        }
        popupMenu.setOnMenuItemClickListener { menuItem ->
            val action = ClipboardItemAction.values()[menuItem.itemId]
            onItemActionListener?.invoke(item, action)
            true
        }
        activeClipboardPopupMenu = popupMenu
        updateClipboardPopupTitles()
        popupMenu.show()
    }''',
        '''    private fun showClipboardActionMenu(anchor: View, item: ClipboardItem, chooseGroup: Boolean = false) {
        dismissActivePopupMenu()
        val popupMenu = PopupMenu(anchor.context, anchor)
        activeClipboardMenuItems.clear()
        val groups = lab.sumire.ClipboardGroups(anchor.context)
        val itemId = lab.sumire.ClipboardOrganizer.itemId(item)
        val handlers = mutableMapOf<Int, () -> Unit>()
        fun addEntry(id: Int, order: Int, title: String, handler: () -> Unit) {
            val menuItem = popupMenu.menu.add(0, id, order, title)
            activeClipboardMenuItems += menuItem to title
            handlers[id] = handler
        }
        if (chooseGroup) {
            for (slot in 0 until lab.sumire.ClipboardGroups.COUNT) {
                addEntry(100 + slot, slot, groups.name(slot)) {
                    if (itemId > 0) {
                        groups.assign(itemId, slot)
                        if (!item.isPinned()) onItemActionListener?.invoke(item, ClipboardItemAction.PIN)
                        onGroupsChangedListener?.invoke()
                    }
                }
            }
            addEntry(199, lab.sumire.ClipboardGroups.COUNT, "分類なし（ピン留め維持）") {
                groups.assign(itemId, -1)
                onGroupsChangedListener?.invoke()
            }
        } else {
            addEntry(0, 0, anchor.context.getString(R.string.symbol_clipboard_action_paste)) {
                onItemActionListener?.invoke(item, ClipboardItemAction.PASTE)
            }
            val pinAction = if (item.isPinned()) ClipboardItemAction.UNPIN else ClipboardItemAction.PIN
            val pinTitle = anchor.context.getString(
                if (item.isPinned()) R.string.symbol_clipboard_action_unpin else R.string.symbol_clipboard_action_pin
            )
            addEntry(1, 1, pinTitle) {
                if (pinAction == ClipboardItemAction.UNPIN && !groups.isAutoOrganizeEnabled()) {
                    groups.assign(itemId, -1)
                }
                onItemActionListener?.invoke(item, pinAction)
                onGroupsChangedListener?.invoke()
            }
            addEntry(2, 2, "グループに分類") {
                anchor.post { showClipboardActionMenu(anchor, item, true) }
            }
            addEntry(3, 3, anchor.context.getString(R.string.symbol_clipboard_action_delete)) {
                groups.remove(itemId)
                onItemActionListener?.invoke(item, ClipboardItemAction.DELETE)
                onGroupsChangedListener?.invoke()
            }
        }
        popupMenu.setOnDismissListener {
            if (activeClipboardPopupMenu === popupMenu) {
                activeClipboardPopupMenu = null
                activeClipboardMenuItems.clear()
            }
        }
        popupMenu.setOnMenuItemClickListener { menuItem ->
            handlers[menuItem.itemId]?.invoke()
            true
        }
        activeClipboardPopupMenu = popupMenu
        updateClipboardPopupTitles()
        popupMenu.show()
    }''',
    )

    # 5. Patch CustomSymbolKeyboardView.kt:
    #    - hide category_tab_layout (top toggle row) and bottom_bar in CLIPBOARD mode
    #    - wire clipboard_back_button (←) on left of single compact tab row
    sym_view = sym / 'java/com/kazumaproject/symbol_keyboard/CustomSymbolKeyboardView.kt'
    _replace(
        sym_view,
        '    private val categoryTab: TabLayout\n    private val modeTab: TabLayout\n    private val recycler: RecyclerView',
        '''    private val categoryTab: TabLayout
    private val clipboardGroupBar: LinearLayout
    private val clipboardBackButton: TextView
    private val clipboardGroupTabRow: LinearLayout
    private val bottomBarView: LinearLayout
    private val modeTab: TabLayout
    private val recycler: RecyclerView
    private val clipboardGroups = lab.sumire.ClipboardGroups(context)
    private var selectedClipboardTab: Int = -1''',
    )
    _replace(
        sym_view,
        '        categoryTab = findViewById(R.id.category_tab_layout)\n        modeTab = findViewById(R.id.mode_tab_layout)',
        '''        categoryTab = findViewById(R.id.category_tab_layout)
        clipboardGroupBar = findViewById(R.id.clipboard_group_bar)
        clipboardBackButton = findViewById(R.id.clipboard_back_button)
        clipboardGroupTabRow = findViewById(R.id.clipboard_group_tab_row)
        bottomBarView = findViewById(R.id.bottom_bar)
        modeTab = findViewById(R.id.mode_tab_layout)
        clipboardBackButton.setOnClickListener {
            returnListener?.onClick()
        }''',
    )
    _replace(
        sym_view,
        '''        clipboardAdapter.setOnItemActionListener { item, action ->
            clipboardItemLongClickListener?.onAction(item, action)
        }''',
        '''        clipboardAdapter.setOnItemActionListener { item, action ->
            clipboardItemLongClickListener?.onAction(item, action)
        }
        clipboardAdapter.setOnGroupsChangedListener {
            if (currentMode == SymbolMode.CLIPBOARD) {
                updateSymbolsForCategory(0)
            }
        }''',
    )
    _replace(
        sym_view,
        '''        if (currentMode == SymbolMode.CLIPBOARD) {
            buildCategoryTabs()
        }

        symbolAdapter.setThemeColors(''',
        '''        clipboardAdapter.setThemeColors(
            cardBg = themeKeyBackgroundColor,
            textColor = iconColor,
        )
        clipboardBackButton.setTextColor(iconColor)
        clipboardBackButton.background = GradientDrawable().apply {
            cornerRadius = dpToPx(8).toFloat()
            setColor(themeKeyBackgroundColor)
        }
        if (currentMode == SymbolMode.CLIPBOARD) {
            buildCategoryTabs()
            updateSymbolsForCategory(0)
        }

        symbolAdapter.setThemeColors(''',
    )
    _replace(
        sym_view,
        '''    private fun buildClipboardListItems(items: List<ClipboardItem>): List<ClipboardListItem> {
        val pinned = items.filter { it.isPinned() }
        val unpinned = items.filterNot { it.isPinned() }
        return buildList {
            if (pinned.isNotEmpty()) {
                add(ClipboardListItem.Header(resources.getString(R.string.symbol_clipboard_section_pinned)))
                addAll(pinned.map { ClipboardListItem.Content(it) })
            }
            if (unpinned.isNotEmpty()) {
                add(ClipboardListItem.Header(resources.getString(R.string.symbol_clipboard_section_unpinned)))
                addAll(unpinned.map { ClipboardListItem.Content(it) })
            }
        }
    }''',
        '''    private fun rebuildClipboardGroupTabs(tabs: List<lab.sumire.ClipboardOrganizer.TabSpec>) {
        clipboardGroupTabRow.removeAllViews()
        clipboardBackButton.setTextColor(themeIconColor)
        clipboardBackButton.background = GradientDrawable().apply {
            cornerRadius = dpToPx(8).toFloat()
            setColor(themeKeyBackgroundColor)
        }
        val activeInk = if (ColorUtils.calculateLuminance(themeSelectedIconColor) > 0.5) Color.BLACK else Color.WHITE
        tabs.forEach { tab ->
            val active = selectedClipboardTab == tab.slot
            val chip = TextView(context).apply {
                text = tab.label
                textSize = 11f
                isFocusable = false
                setSingleLine(true)
                setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4))
                setTextColor(if (active) activeInk else themeIconColor)
                background = GradientDrawable().apply {
                    cornerRadius = dpToPx(10).toFloat()
                    setColor(if (active) themeSelectedIconColor else themeKeyBackgroundColor)
                }
                KeyboardFontApplicator.apply(this, keyboardFontSnapshot)
                setOnClickListener {
                    if (selectedClipboardTab != tab.slot) {
                        selectedClipboardTab = tab.slot
                        updateSymbolsForCategory(0)
                    }
                }
            }
            clipboardGroupTabRow.addView(
                chip,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(dpToPx(2), 0, dpToPx(2), 0)
                },
            )
        }
    }

    private fun buildClipboardListItems(items: List<ClipboardItem>): List<ClipboardListItem> {
        val organized = lab.sumire.ClipboardOrganizer.organize(
            items = items,
            groups = clipboardGroups,
            selectedTab = selectedClipboardTab,
            pinnedHeader = resources.getString(R.string.symbol_clipboard_section_pinned),
            unpinnedHeader = resources.getString(R.string.symbol_clipboard_section_unpinned),
        )
        rebuildClipboardGroupTabs(organized.tabs)
        return buildList {
            organized.sections.forEach { section ->
                if (section.title.isNotBlank()) add(ClipboardListItem.Header(section.title))
                addAll(section.items.map { ClipboardListItem.Content(it) })
            }
        }
    }''',
    )
    _replace(
        sym_view,
        '''                when (currentMode) {
                    SymbolMode.CLIPBOARD -> {
                        recycler.adapter = clipboardAdapter''',
        '''                val isClip = currentMode == SymbolMode.CLIPBOARD
                clipboardGroupBar.visibility = if (isClip) View.VISIBLE else View.GONE
                categoryTab.visibility = if (isClip) View.GONE else View.VISIBLE
                bottomBarView.visibility = if (isClip) View.GONE else View.VISIBLE
                when (currentMode) {
                    SymbolMode.CLIPBOARD -> {
                        recycler.adapter = clipboardAdapter''',
    )


if __name__ == "__main__":
    p = Path(sys.argv[1])
    if len(sys.argv) > 2 and sys.argv[2] == "--builtin":
        apply_builtin(p)
    else:
        apply(p)
