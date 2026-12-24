"""Patch the pinned upstream floating clipboard with group tabs and a 2-column card grid."""
from pathlib import Path
import sys

def apply(file):
    def replace(old,new):
        s=file.read_text()
        if s.count(old)!=1:raise RuntimeError(f"{file}: expected one anchor: {old[:90]}")
        file.write_text(s.replace(old,new))

    replace('import androidx.recyclerview.widget.LinearLayoutManager',
            'import androidx.recyclerview.widget.GridLayoutManager\nimport android.widget.HorizontalScrollView')
    replace('    private val adapter = Items()', '''    private val groups = lab.sumire.ClipboardGroups(context)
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
    private val adapter = Items()''')
    replace('''    private val recycler = RecyclerView(context).apply {
        layoutManager = LinearLayoutManager(context)
        adapter = this@FloatingClipboardView.adapter
    }''','''    private val gridLayout = GridLayoutManager(context, 2).apply {
        spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (position in 0 until adapter.itemCount && adapter.currentList.getOrNull(position) is Row.Header) 2 else 1
            }
        }
    }
    private val recycler = RecyclerView(context).apply {
        layoutManager = gridLayout
        adapter = this@FloatingClipboardView.adapter
    }''')
    replace('''            addView(history, LinearLayout.LayoutParams(-1, dp(48)))
            addView(error, LinearLayout.LayoutParams(-1, -2))''','''            addView(history, LinearLayout.LayoutParams(-1, dp(44)))
            addView(tabScroll, LinearLayout.LayoutParams(-1, -2))
            addView(error, LinearLayout.LayoutParams(-1, -2))''')
    replace('''        val visible = items.filter { it !== ClipboardItem.Empty }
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
        }''','''        allItems = items
        val visible = items.filter { it !== ClipboardItem.Empty }
        val autoOrg = groups.isAutoOrganizeEnabled()
        val pinned = visible.filter { it.pinned() }
        val unpinned = visible.filterNot { it.pinned() }
        if (autoOrg) {
            for (it in unpinned) {
                if (it.id() > 0 && groups.group(it.id()) < 0 && !groups.isManual(it.id())) {
                    val slot = lab.sumire.ClipboardClassifier.classify(
                        if (it is ClipboardItem.Text) it.text else null,
                        it is ClipboardItem.Image,
                        false
                    )
                    groups.autoAssign(it.id(), slot, false, false)
                }
            }
        }
        fun slotMembers(slot: Int): List<ClipboardItem> = if (autoOrg) {
            pinned.filter { groups.group(it.id()) == slot } +
                unpinned.filter { groups.group(it.id()) == slot }
        } else {
            pinned.filter { groups.group(it.id()) == slot && groups.isManual(it.id()) }
        }
        rebuildTabs(visible.size, (0 until lab.sumire.ClipboardGroups.COUNT).map { slotMembers(it).size })
        val rows = buildList {
            if (selectedTab in 0 until lab.sumire.ClipboardGroups.COUNT) {
                val members = slotMembers(selectedTab)
                if (members.isNotEmpty()) {
                    add(Row.Header("group.$selectedTab", groups.name(selectedTab)))
                    addAll(members.map { Row.Content(it) })
                }
            } else {
                val groupedIds = HashSet<Long>()
                for (slot in 0 until lab.sumire.ClipboardGroups.COUNT) {
                    val members = slotMembers(slot)
                    if (members.isNotEmpty()) {
                        members.forEach { groupedIds.add(it.id()) }
                        add(Row.Header("group.$slot", groups.name(slot)))
                        addAll(members.map { Row.Content(it) })
                    }
                }
                val unclassifiedPinned = pinned.filter { it.id() !in groupedIds }
                if (unclassifiedPinned.isNotEmpty()) {
                    add(Row.Header("pinned", context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_pinned)))
                    addAll(unclassifiedPinned.map { Row.Content(it) })
                }
                val unclassifiedHistory = unpinned.filter { it.id() !in groupedIds }
                if (unclassifiedHistory.isNotEmpty()) {
                    add(Row.Header("history", context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_unpinned)))
                    addAll(unclassifiedHistory.map { Row.Content(it) })
                }
            }
        }''')
    replace('''        empty.visibility = if (visible.isEmpty()) VISIBLE else GONE
        adapter.submitList(rows)
    }''','''        empty.visibility = if (rows.isEmpty()) VISIBLE else GONE
        adapter.submitList(rows)
    }

    private fun rebuildTabs(totalCount: Int, groupCounts: List<Int>) {
        tabRow.removeAllViews()
        val tabs = listOf(-1 to "すべて ($totalCount)") +
            (0 until lab.sumire.ClipboardGroups.COUNT).map { slot ->
                slot to "${groups.name(slot)} (${groupCounts.getOrElse(slot) { 0 }})"
            }
        val activeInk = if (ColorUtils.calculateLuminance(accent) > 0.5) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        tabs.forEach { (slot, label) ->
            val active = selectedTab == slot
            val chip = TextView(context).apply {
                text = label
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
                    if (selectedTab != slot) {
                        selectedTab = slot
                        updateItems(allItems)
                    }
                }
            }
            tabRow.addView(chip, LinearLayout.LayoutParams(-2, -2).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }
    }''')
    replace('''        if (!busy && !editing) onAction(item, action)''','''        if (!busy && !editing) {
            if(action==ClipboardItemAction.DELETE){
                groups.remove(item.id())
                updateItems(allItems)
            } else if(action==ClipboardItemAction.UNPIN){
                if(!groups.isAutoOrganizeEnabled()) groups.assign(item.id(),-1)
                updateItems(allItems)
            }
            onAction(item, action)
        }''')
    replace('''    private fun showMenu(anchor: View, item: ClipboardItem) {
        dismissMenu()
        val actions = listOf(
            ClipboardItemAction.PASTE to com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_paste,
            (if (item.pinned()) ClipboardItemAction.UNPIN else ClipboardItemAction.PIN) to
                (if (item.pinned()) com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_unpin
                else com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_pin),
            ClipboardItemAction.DELETE to com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_delete,
        )''','''    private fun showMenu(anchor: View, item: ClipboardItem, chooseGroup:Boolean=false) {
        dismissMenu()
        val actions:List<Pair<String,()->Unit>> = if(chooseGroup){
            (0 until lab.sumire.ClipboardGroups.COUNT).map { slot ->
                groups.name(slot) to {
                    if(!busy && !editing && item.id()>0){
                        groups.assign(item.id(),slot)
                        if(!item.pinned())dispatch(item,ClipboardItemAction.PIN)
                        updateItems(allItems)
                    }
                }
            } + listOf("分類なし（ピン留め維持）" to {
                groups.assign(item.id(),-1)
                updateItems(allItems)
            })
        }else listOf(
            context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_paste) to {dispatch(item,ClipboardItemAction.PASTE)},
            context.getString(if (item.pinned()) com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_unpin
                else com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_pin) to {
                dispatch(item,if(item.pinned())ClipboardItemAction.UNPIN else ClipboardItemAction.PIN)
            },
            "グループに分類" to {showMenu(anchor,item,true)},
            context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_action_delete) to {dispatch(item,ClipboardItemAction.DELETE)},
        )''')
    replace('''        actions.forEach { (action, resource) ->''','''        actions.forEach { (title, action) ->''')
    replace('''                setText(resource); textSize = 16f; setTextColor(inkColor)''','''                text=title; textSize = 16f; setTextColor(inkColor)''')
    replace('''                tag = action
''','')
    replace('''                setOnClickListener { popup.dismiss(); dispatch(item, action) }''','''                setOnClickListener { popup.dismiss(); action() }''')
    replace('''        empty.setTextColor(inkColor)
        error.setTextColor(inkColor)
        adapter.notifyDataSetChanged()''','''        empty.setTextColor(inkColor)
        error.setTextColor(inkColor)
        updateItems(allItems)
        adapter.notifyDataSetChanged()''')
    replace('''        data class Header(val resource: Int) : Row''','''        data class Header(val key: String,val title:String) : Row''')
    replace('''a is Row.Header && b is Row.Header -> a.resource == b.resource''','''a is Row.Header && b is Row.Header -> a.key == b.key''')
    replace('''        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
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
        }''','''        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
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
        }''')
    replace('''            holder.text.setTextColor(inkColor)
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
            }''','''            holder.text.setTextColor(inkColor)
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
                    val slot = groups.group(item.id())
                    val kindMark = when {
                        item is ClipboardItem.Image -> "🖼"
                        slot == 0 -> "🔗"
                        slot == 1 -> "#"
                        slot == 2 -> "📝"
                        else -> "•"
                    }
                    val pinMark = if (item.pinned()) "📌 " else ""
                    holder.badge.text = "$pinMark$kindMark"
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
            }''')
    replace('''    private class Holder(view: View, val text: TextView, val image: ImageView) : RecyclerView.ViewHolder(view)''',
            '''    private class Holder(view: View, val badge: TextView, val text: TextView, val image: ImageView) : RecyclerView.ViewHolder(view)''')

if __name__ == "__main__":
    apply(Path(sys.argv[1]))
