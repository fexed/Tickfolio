package com.fexed.checklist.ui.screens.detail

import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.preferences.ChecklistItemSortOption
import java.util.Locale

internal fun sortChecklistItems(
    items: List<ChecklistItem>,
    option: ChecklistItemSortOption
): List<ChecklistItem> {
    val comparator = when (option) {
        ChecklistItemSortOption.NAME -> compareBy<ChecklistItem> {
            it.title.lowercase(Locale.ROOT)
        }.thenBy { it.createdAt }

        ChecklistItemSortOption.CREATED -> compareBy<ChecklistItem> {
            it.createdAt
        }.thenBy { it.position }

        ChecklistItemSortOption.TAG -> Comparator<ChecklistItem> { first, second ->
            val firstTag = first.tags.minByOrNull { it.lowercase(Locale.ROOT) }
            val secondTag = second.tags.minByOrNull { it.lowercase(Locale.ROOT) }
            when {
                firstTag == null && secondTag != null -> 1
                firstTag != null && secondTag == null -> -1
                else -> compareValues(
                    firstTag?.lowercase(Locale.ROOT),
                    secondTag?.lowercase(Locale.ROOT)
                )
            }
        }.thenBy { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.createdAt }
    }
    return items.sortedWith(comparator.thenBy { it.id })
}
