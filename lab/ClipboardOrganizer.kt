// SPDX-License-Identifier: GPL-3.0-or-later
package lab.sumire

import com.kazumaproject.core.data.clipboard.ClipboardItem

/**
 * Shared clipboard grouping, tab counting, section ordering, and badge formatting logic
 * reused by both FloatingClipboardView (app) and CustomSymbolKeyboardView / ClipboardAdapter (symbol_keyboard).
 */
object ClipboardOrganizer {
    data class TabSpec(val slot: Int, val label: String)
    data class Section(val key: String, val title: String, val items: List<ClipboardItem>)
    data class Result(
        val totalCount: Int,
        val groupCounts: List<Int>,
        val tabs: List<TabSpec>,
        val sections: List<Section>,
    )

    fun itemId(item: ClipboardItem): Long = when (item) {
        is ClipboardItem.Text -> item.id
        is ClipboardItem.Image -> item.id
        ClipboardItem.Empty -> Long.MIN_VALUE
    }

    fun isPinned(item: ClipboardItem): Boolean = when (item) {
        is ClipboardItem.Text -> item.isPinned
        is ClipboardItem.Image -> item.isPinned
        ClipboardItem.Empty -> false
    }

    fun badgeText(item: ClipboardItem, groups: ClipboardGroups): String {
        val slot = groups.group(itemId(item))
        val kindMark = when {
            item is ClipboardItem.Image -> "🖼"
            slot == 0 -> "🔗"
            slot == 1 -> "#"
            slot == 2 -> "📝"
            else -> "•"
        }
        val pinMark = if (isPinned(item)) "📌 " else ""
        return "$pinMark$kindMark"
    }

    fun organize(
        items: List<ClipboardItem>,
        groups: ClipboardGroups,
        selectedTab: Int,
        pinnedHeader: String,
        unpinnedHeader: String,
    ): Result {
        val visible = items.filter { it !== ClipboardItem.Empty }
        val autoOrg = groups.isAutoOrganizeEnabled()
        val pinned = visible.filter { isPinned(it) }
        val unpinned = visible.filterNot { isPinned(it) }

        if (autoOrg) {
            for (it in unpinned) {
                val id = itemId(it)
                if (id > 0 && groups.group(id) < 0 && !groups.isManual(id)) {
                    val slot = ClipboardClassifier.classify(
                        if (it is ClipboardItem.Text) it.text else null,
                        it is ClipboardItem.Image,
                        false
                    )
                    groups.autoAssign(id, slot, false, false)
                }
            }
        }

        fun slotMembers(slot: Int): List<ClipboardItem> = if (autoOrg) {
            pinned.filter { groups.group(itemId(it)) == slot } +
                unpinned.filter { groups.group(itemId(it)) == slot }
        } else {
            pinned.filter { groups.group(itemId(it)) == slot && groups.isManual(itemId(it)) }
        }

        val groupCounts = (0 until ClipboardGroups.COUNT).map { slotMembers(it).size }
        val tabs = listOf(TabSpec(-1, "すべて (${visible.size})")) +
            (0 until ClipboardGroups.COUNT).map { slot ->
                TabSpec(slot, "${groups.name(slot)} (${groupCounts.getOrElse(slot) { 0 }})")
            }

        val sections = buildList {
            if (selectedTab in 0 until ClipboardGroups.COUNT) {
                val members = slotMembers(selectedTab)
                if (members.isNotEmpty()) {
                    add(Section("group.$selectedTab", groups.name(selectedTab), members))
                }
            } else {
                val groupedIds = HashSet<Long>()
                for (slot in 0 until ClipboardGroups.COUNT) {
                    val members = slotMembers(slot)
                    if (members.isNotEmpty()) {
                        members.forEach { groupedIds.add(itemId(it)) }
                        add(Section("group.$slot", groups.name(slot), members))
                    }
                }
                val unclassifiedPinned = pinned.filter { itemId(it) !in groupedIds }
                if (unclassifiedPinned.isNotEmpty()) {
                    add(Section("pinned", pinnedHeader, unclassifiedPinned))
                }
                val unclassifiedHistory = unpinned.filter { itemId(it) !in groupedIds }
                if (unclassifiedHistory.isNotEmpty()) {
                    add(Section("history", unpinnedHeader, unclassifiedHistory))
                }
            }
        }

        return Result(
            totalCount = visible.size,
            groupCounts = groupCounts,
            tabs = tabs,
            sections = sections,
        )
    }
}
