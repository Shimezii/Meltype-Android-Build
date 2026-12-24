"""Patch the pinned upstream floating clipboard without changing stored clipboard content."""
from pathlib import Path
import sys

def apply(file):
    def replace(old,new):
        s=file.read_text()
        if s.count(old)!=1:raise RuntimeError(f"{file}: expected one anchor: {old[:90]}")
        file.write_text(s.replace(old,new))

    replace('    private val adapter = Items()', '''    private val groups = lab.sumire.ClipboardGroups(context)
    private var allItems = emptyList<ClipboardItem>()
    private val adapter = Items()''')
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
        val rows = buildList {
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
            val groupedIds = HashSet<Long>()
            for(slot in 0 until lab.sumire.ClipboardGroups.COUNT){
                val members = if (autoOrg) {
                    pinned.filter { groups.group(it.id()) == slot } +
                        unpinned.filter { groups.group(it.id()) == slot }
                } else {
                    pinned.filter { groups.group(it.id()) == slot && groups.isManual(it.id()) }
                }
                if(members.isNotEmpty()){
                    members.forEach { groupedIds.add(it.id()) }
                    add(Row.Header("group.$slot",groups.name(slot)))
                    addAll(members.map{Row.Content(it)})
                }
            }
            val unclassifiedPinned=pinned.filter{it.id() !in groupedIds}
            if (unclassifiedPinned.isNotEmpty()) {
                add(Row.Header("pinned",context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_pinned)))
                addAll(unclassifiedPinned.map { Row.Content(it) })
            }
            val unclassifiedHistory=unpinned.filter{it.id() !in groupedIds}
            if (unclassifiedHistory.isNotEmpty()) {
                add(Row.Header("history",context.getString(com.kazumaproject.symbol_keyboard.R.string.symbol_clipboard_section_unpinned)))
                addAll(unclassifiedHistory.map { Row.Content(it) })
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
    replace('''        data class Header(val resource: Int) : Row''','''        data class Header(val key: String,val title:String) : Row''')
    replace('''a is Row.Header && b is Row.Header -> a.resource == b.resource''','''a is Row.Header && b is Row.Header -> a.key == b.key''')
    replace('''                    holder.text.setText(row.resource)''','''                    holder.text.text=row.title''')

if __name__ == "__main__":
    apply(Path(sys.argv[1]))
