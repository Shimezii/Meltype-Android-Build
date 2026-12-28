"""IME clipboard integration: classification, deduplication and retention."""
from pathlib import Path
from patch_utils import replace, after

def apply(ime: Path):
    # Offline rule-based clipboard auto-organization, deduplication (promote to top), and protected expiration.
    replace(ime,'''                        // 2. DBに保存されている最新のメタデータを取得
                        val lastSavedItem = clipboardHistoryRepository.getLatestItem()

                        // 3. 重複チェック
                        // 最新の実データを取得して比較 (テキストのみ。画像はパス比較などで代用検討)
                        val isDuplicate = if (lastSavedItem == null) {
                            false
                        } else {
                            when {
                                newItem is ClipboardItem.Text && lastSavedItem.itemType == ItemType.TEXT -> {
                                    // DBのpreviewではなくファイルの実体と、現在のクリップボードを比較
                                    val lastFullText = clipboardHistoryRepository.getFullText(lastSavedItem)
                                    newItem.text == lastFullText
                                }

                                else -> false // 画像の厳密な比較はコストが高いため、一旦 false
                            }
                        }

                        // 4. 重複していなければ保存
                        if (!isDuplicate) {
                            if (isClipboardHistoryFeatureEnabled) {
                                Timber.d("Saving new clipboard item to file and DB.")
                                // ここで Repository の新メソッドを呼ぶ (ファイル保存 + DB挿入)
                                clipboardHistoryRepository.insertFromClipboard(newItem)
                                cleanupExpiredClipboardItemsIfNeededNow()
                            }
                        }''','''                        val labGroups = lab.sumire.ClipboardGroups(this@IMEService)
                        val autoOrg = labGroups.isAutoOrganizeEnabled()
                        var promotedDuplicate = false
                        if (autoOrg && newItem is ClipboardItem.Text) {
                            val snapshotItems = clipboardHistoryRepository.getHistorySnapshot()
                            val existing = snapshotItems.firstOrNull { cand ->
                                cand.itemType == ItemType.TEXT &&
                                    clipboardHistoryRepository.getFullText(cand) == newItem.text
                            }
                            if (existing != null) {
                                clipboardHistoryRepository.update(existing.copy(timestamp = System.currentTimeMillis()))
                                promotedDuplicate = true
                            }
                        }
                        val lastSavedItem = if (promotedDuplicate) null else clipboardHistoryRepository.getLatestItem()
                        val isDuplicate = promotedDuplicate || if (lastSavedItem == null) {
                            false
                        } else {
                            when {
                                newItem is ClipboardItem.Text && lastSavedItem.itemType == ItemType.TEXT -> {
                                    val lastFullText = clipboardHistoryRepository.getFullText(lastSavedItem)
                                    newItem.text == lastFullText
                                }
                                else -> false
                            }
                        }
                        if (!isDuplicate && isClipboardHistoryFeatureEnabled) {
                            Timber.d("Saving new clipboard item to file and DB.")
                            clipboardHistoryRepository.insertFromClipboard(newItem)
                            if (autoOrg) {
                                val saved = clipboardHistoryRepository.getLatestItem()
                                if (saved != null) {
                                    val slot = lab.sumire.ClipboardClassifier.classify(
                                        if (newItem is ClipboardItem.Text) newItem.text else null,
                                        newItem is ClipboardItem.Image,
                                        isSensitive
                                    )
                                    labGroups.autoAssign(saved.id, slot, saved.isPinned, isSensitive)
                                    withContext(Dispatchers.Main.immediate) {
                                        if (currentClipboardItems.isNotEmpty()) clipboardFloat?.updateItems(currentClipboardItems)
                                    }
                                }
                            }
                            cleanupExpiredClipboardItemsIfNeededNow()
                        }''')
    replace(ime,'''    private suspend fun cleanupExpiredClipboardItemsIfNeededNow() {
        if (!isClipboardUnpinnedAutoDeleteEnabled()) return
        clipboardHistoryRepository.deleteExpiredUnpinnedItems(clipboardUnpinnedRetentionHours())
    }

    private fun filterClipboardHistoryListByRetention(
        historyList: List<ClipboardHistoryItem>
    ): List<ClipboardHistoryItem> {
        if (!isClipboardUnpinnedAutoDeleteEnabled()) return historyList
        val threshold = System.currentTimeMillis() -
                clipboardUnpinnedRetentionHours() * 60L * 60L * 1000L
        return historyList.filter { item ->
            item.isPinned || item.timestamp >= threshold
        }
    }''','''    private suspend fun cleanupExpiredClipboardItemsIfNeededNow() {
        if (!isClipboardUnpinnedAutoDeleteEnabled()) return
        val groups = lab.sumire.ClipboardGroups(this@IMEService)
        val threshold = System.currentTimeMillis() -
                clipboardUnpinnedRetentionHours() * 60L * 60L * 1000L
        val expired = clipboardHistoryRepository.getHistorySnapshot().filter { item ->
            item.timestamp < threshold && lab.sumire.ClipboardClassifier.canAutoDelete(item.isPinned, groups.isManual(item.id))
        }
        expired.forEach { item ->
            clipboardHistoryRepository.deleteById(item.id)
            groups.remove(item.id)
        }
    }

    private fun filterClipboardHistoryListByRetention(
        historyList: List<ClipboardHistoryItem>
    ): List<ClipboardHistoryItem> {
        if (!isClipboardUnpinnedAutoDeleteEnabled()) return historyList
        val groups = lab.sumire.ClipboardGroups(this@IMEService)
        val threshold = System.currentTimeMillis() -
                clipboardUnpinnedRetentionHours() * 60L * 60L * 1000L
        return historyList.filter { item ->
            !lab.sumire.ClipboardClassifier.canAutoDelete(item.isPinned, groups.isManual(item.id)) || item.timestamp >= threshold
        }
    }''')
    after(ime,'            clipboardHistoryRepository.deleteById(id)','            lab.sumire.ClipboardGroups(this@IMEService).remove(id)')
