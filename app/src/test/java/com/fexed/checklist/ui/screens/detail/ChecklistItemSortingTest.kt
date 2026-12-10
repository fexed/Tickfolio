package com.fexed.checklist.ui.screens.detail

import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.model.Checklist
import com.fexed.checklist.data.model.ChecklistWithItems
import com.fexed.checklist.data.preferences.ChecklistItemSortOption
import org.junit.Assert.assertEquals
import org.junit.Test

class ChecklistItemSortingTest {
    private fun item(
        id: Long,
        title: String,
        createdAt: Long,
        tags: List<String> = emptyList(),
        position: Int = 0
    ) = ChecklistItem(
        id = id,
        checklistId = 1,
        title = title,
        createdAt = createdAt,
        tags = tags,
        position = position
    )

    @Test
    fun sortsItemsByNameIgnoringCase() {
        val source = listOf(
            item(1, "zebra", 1),
            item(2, "Apple", 2),
            item(3, "banana", 3)
        )

        assertEquals(
            listOf("Apple", "banana", "zebra"),
            sortChecklistItems(source, ChecklistItemSortOption.NAME).map { it.title }
        )
    }

    @Test
    fun sortsItemsByCreationTimeAndUsesPositionForTies() {
        val source = listOf(
            item(1, "Later", 20),
            item(2, "Second", 10, position = 2),
            item(3, "First", 10, position = 1)
        )

        assertEquals(
            listOf("First", "Second", "Later"),
            sortChecklistItems(source, ChecklistItemSortOption.CREATED).map { it.title }
        )
    }

    @Test
    fun sortsByAlphabeticalTagAndKeepsUntaggedItemsLast() {
        val source = listOf(
            item(1, "No tag", 1),
            item(2, "Work", 2, tags = listOf("Work", "alpha")),
            item(3, "Books", 3, tags = listOf("Books")),
            item(4, "Art", 4, tags = listOf("art"))
        )

        assertEquals(
            listOf("Work", "Art", "Books", "No tag"),
            sortChecklistItems(source, ChecklistItemSortOption.TAG).map { it.title }
        )
    }

    @Test
    fun checklistTagFiltersRemainAlphabeticallyOrdered() {
        val checklist = ChecklistWithItems(
            checklist = Checklist(id = 1, title = "Trip"),
            items = listOf(
                item(1, "First", 1, tags = listOf("zebra", "beta")),
                item(2, "Second", 2, tags = listOf("Alpha"))
            )
        )

        assertEquals(listOf("Alpha", "beta", "zebra"), checklist.tags)
    }
}
