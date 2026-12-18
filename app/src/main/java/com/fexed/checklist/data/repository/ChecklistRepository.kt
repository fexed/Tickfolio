package com.fexed.checklist.data.repository

import com.fexed.checklist.data.local.ChecklistDao
import com.fexed.checklist.data.model.Checklist
import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.model.ChecklistRecurrence
import com.fexed.checklist.data.model.ChecklistWithItems
import com.fexed.checklist.data.model.normalizeTags
import com.fexed.checklist.data.preferences.AppPreferences
import com.fexed.checklist.data.preferences.ChecklistSortOption
import com.fexed.checklist.data.preferences.ChecklistItemSortOption
import com.fexed.checklist.data.preferences.MyDaySelection
import com.fexed.checklist.data.preferences.StartPageOption
import com.fexed.checklist.data.preferences.TagColorRecord
import com.fexed.checklist.data.preferences.ThemeMode
import com.fexed.checklist.data.preferences.UserPreferences
import com.fexed.checklist.util.RecurrenceSchedule
import java.util.Calendar
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.util.UUID

class ChecklistRepository(
    private val checklistDao: ChecklistDao,
    private val appPreferences: AppPreferences
) {
    val allChecklists: Flow<List<ChecklistWithItems>> = checklistDao.getAllChecklistsWithItems()

    val userPreferences: Flow<UserPreferences> = appPreferences.userPreferencesFlow
    val myDaySelection: Flow<MyDaySelection> = appPreferences.myDaySelectionFlow

    fun getChecklist(id: Long): Flow<ChecklistWithItems?> {
        return checklistDao.getChecklistWithItems(id)
    }

    suspend fun getChecklistById(id: Long): Checklist? {
        return checklistDao.getChecklistById(id)
    }

    suspend fun getLatestOpenedChecklist(): Checklist? {
        return checklistDao.getLatestOpenedChecklist()
    }

    suspend fun getChecklistsWithGeofence(): List<Checklist> {
        return checklistDao.getChecklistsWithGeofence()
    }

    suspend fun markChecklistOpened(id: Long) {
        val now = System.currentTimeMillis()
        checklistDao.updateLastOpened(id, now)
        appPreferences.setLastOpenedChecklistId(id)
    }

    suspend fun createChecklist(
        title: String,
        description: String = "",
        iconName: String = "list",
        colorTag: Long = 0L,
        reminderTime: Long? = null,
        geofenceLat: Double? = null,
        geofenceLng: Double? = null,
        geofenceRadius: Float = 200f,
        geofenceName: String? = null
    ): Long {
        val checklist = Checklist(
            title = title.trim(),
            description = description.trim(),
            iconName = iconName,
            colorTag = colorTag,
            createdAt = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            reminderTime = reminderTime,
            geofenceLat = geofenceLat,
            geofenceLng = geofenceLng,
            geofenceRadius = geofenceRadius,
            geofenceName = geofenceName
        )
        val id = checklistDao.insertChecklist(checklist)
        appPreferences.setLastOpenedChecklistId(id)
        return id
    }

    suspend fun updateChecklist(checklist: Checklist) {
        checklistDao.updateChecklist(
            checklist.copy(updatedAt = maxOf(System.currentTimeMillis(), checklist.updatedAt + 1))
        )
    }

    suspend fun updateChecklistReminders(
        checklistId: Long,
        reminderTime: Long?,
        geofenceLat: Double?,
        geofenceLng: Double?,
        geofenceRadius: Float,
        geofenceName: String?,
        recurrence: ChecklistRecurrence?,
        recurrenceTimeMinutes: Int,
        recurrenceDayOfWeek: Int,
        recurrenceDayOfMonth: Int,
        reminderRecurrence: ChecklistRecurrence?,
        reminderRecurrenceTimeMinutes: Int,
        reminderRecurrenceDayOfWeek: Int,
        reminderRecurrenceDayOfMonth: Int
    ) {
        val checklist = checklistDao.getChecklistById(checklistId) ?: return
        val now = System.currentTimeMillis()
        val normalizedTime = recurrenceTimeMinutes.coerceIn(0, 23 * 60 + 59)
        val normalizedDayOfWeek = recurrenceDayOfWeek.coerceIn(Calendar.SUNDAY, Calendar.SATURDAY)
        val normalizedDayOfMonth = recurrenceDayOfMonth.coerceIn(1, 31)
        val recurrenceConfigurationUnchanged =
            checklist.recurrenceFrequency == recurrence?.name &&
                checklist.recurrenceTimeMinutes == recurrence?.let { normalizedTime } &&
                checklist.recurrenceDayOfWeek == recurrence?.let { normalizedDayOfWeek } &&
                checklist.recurrenceDayOfMonth == recurrence?.let { normalizedDayOfMonth }
        val nextRecurrenceAt = if (recurrenceConfigurationUnchanged) {
            checklist.recurrenceNextAt
        } else recurrence?.let {
            RecurrenceSchedule.firstOccurrenceAfter(
                now = now,
                frequency = it,
                timeMinutes = normalizedTime,
                dayOfWeek = normalizedDayOfWeek,
                dayOfMonth = normalizedDayOfMonth
            )
        }
        val normalizedReminderTime = reminderRecurrenceTimeMinutes.coerceIn(0, 23 * 60 + 59)
        val normalizedReminderDayOfWeek = reminderRecurrenceDayOfWeek.coerceIn(
            Calendar.SUNDAY,
            Calendar.SATURDAY
        )
        val normalizedReminderDayOfMonth = reminderRecurrenceDayOfMonth.coerceIn(1, 31)
        val reminderConfigurationUnchanged =
            checklist.reminderRecurrenceFrequency == reminderRecurrence?.name &&
                checklist.reminderRecurrenceTimeMinutes == reminderRecurrence?.let { normalizedReminderTime } &&
                checklist.reminderRecurrenceDayOfWeek == reminderRecurrence?.let { normalizedReminderDayOfWeek } &&
                checklist.reminderRecurrenceDayOfMonth == reminderRecurrence?.let { normalizedReminderDayOfMonth }
        val nextReminderRecurrenceAt = if (reminderConfigurationUnchanged) {
            checklist.reminderRecurrenceNextAt
        } else reminderRecurrence?.let {
            RecurrenceSchedule.firstOccurrenceAfter(
                now = now,
                frequency = it,
                timeMinutes = normalizedReminderTime,
                dayOfWeek = normalizedReminderDayOfWeek,
                dayOfMonth = normalizedReminderDayOfMonth
            )
        }

        checklistDao.updateChecklist(
            checklist.copy(
                reminderTime = reminderTime,
                geofenceLat = geofenceLat,
                geofenceLng = geofenceLng,
                geofenceRadius = geofenceRadius,
                geofenceName = geofenceName,
                recurrenceFrequency = recurrence?.name,
                recurrenceTimeMinutes = recurrence?.let { normalizedTime },
                recurrenceDayOfWeek = recurrence?.let { normalizedDayOfWeek },
                recurrenceDayOfMonth = recurrence?.let { normalizedDayOfMonth },
                recurrenceNextAt = nextRecurrenceAt,
                reminderRecurrenceFrequency = reminderRecurrence?.name,
                reminderRecurrenceTimeMinutes = reminderRecurrence?.let { normalizedReminderTime },
                reminderRecurrenceDayOfWeek = reminderRecurrence?.let { normalizedReminderDayOfWeek },
                reminderRecurrenceDayOfMonth = reminderRecurrence?.let { normalizedReminderDayOfMonth },
                reminderRecurrenceNextAt = nextReminderRecurrenceAt,
                updatedAt = maxOf(now, checklist.updatedAt + 1)
            )
        )
    }

    suspend fun deleteChecklist(id: Long) {
        checklistDao.deleteChecklistWithTombstone(id, System.currentTimeMillis())
    }

    suspend fun duplicateChecklist(checklistId: Long): Long? {
        val existing = checklistDao.getChecklistWithItems(checklistId).firstOrNull() ?: return null
        val newChecklist = existing.checklist.copy(
            id = 0,
            title = "${existing.checklist.title} (Copy)",
            createdAt = System.currentTimeMillis(),
            lastOpenedAt = System.currentTimeMillis(),
            syncId = UUID.randomUUID().toString(),
            updatedAt = System.currentTimeMillis()
        )
        val newId = checklistDao.insertChecklist(newChecklist)
        val newItems = existing.items.map { item ->
            item.copy(
                id = 0,
                checklistId = newId,
                syncId = UUID.randomUUID().toString(),
                isCompleted = false,
                completedChecks = 0,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                dueNotificationSentAt = null
            )
        }
        checklistDao.insertItems(newItems)
        return newId
    }

    // Checklist Items
    suspend fun addItem(
        checklistId: Long,
        title: String,
        description: String = "",
        tags: List<String> = emptyList(),
        imageUri: String? = null,
        requiredChecks: Int = 1,
        dueAt: Long? = null,
        dueRecurrenceFrequency: ChecklistRecurrence? = null,
        link: String = ""
    ): Long {
        val item = ChecklistItem(
            checklistId = checklistId,
            title = title.trim(),
            description = description.trim(),
            link = link.trim(),
            tags = normalizeTags(tags),
            imageUri = imageUri,
            isCompleted = false,
            requiredChecks = requiredChecks.coerceAtLeast(1),
            completedChecks = 0,
            createdAt = System.currentTimeMillis(),
            dueAt = dueAt,
            dueRecurrenceFrequency = dueRecurrenceFrequency?.name
        )
        return checklistDao.insertItem(item)
    }

    suspend fun updateItem(item: ChecklistItem) {
        checklistDao.updateItem(
            item.copy(updatedAt = maxOf(System.currentTimeMillis(), item.updatedAt + 1))
        )
    }

    suspend fun moveItems(ids: Set<Long>, destinationChecklistId: Long) {
        if (ids.isEmpty()) return
        checklistDao.moveItemsToChecklist(
            itemIds = ids.toList(),
            destinationChecklistId = destinationChecklistId,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteItem(id: Long) {
        checklistDao.deleteItemWithTombstone(id, System.currentTimeMillis())
    }

    suspend fun toggleItemCompleted(id: Long, isCompleted: Boolean) {
        checklistDao.setItemCompleted(id, isCompleted, System.currentTimeMillis())
    }

    suspend fun setItemCheckCount(id: Long, completedChecks: Int) {
        checklistDao.setItemCheckCount(id, completedChecks, System.currentTimeMillis())
    }

    suspend fun applyWearProgress(syncId: String, completedChecks: Int, updatedAt: Long): Boolean {
        return checklistDao.applyWearProgress(syncId, completedChecks, updatedAt) == 1
    }

    suspend fun resetAllItems(checklistId: Long) {
        checklistDao.resetAllItems(checklistId, System.currentTimeMillis())
    }

    suspend fun completeAllItems(checklistId: Long) {
        checklistDao.completeAllItems(checklistId, System.currentTimeMillis())
    }

    // Settings
    suspend fun setStartPage(option: StartPageOption) {
        appPreferences.setStartPage(option)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        appPreferences.setThemeMode(mode)
    }

    suspend fun setHandwritingFontEnabled(enabled: Boolean) {
        appPreferences.setHandwritingFontEnabled(enabled)
    }

    suspend fun setMyDayItemSelected(date: LocalDate, itemSyncId: String, selected: Boolean) {
        appPreferences.setMyDayItemSelected(date, itemSyncId, selected)
    }

    suspend fun toggleMyDayItemSelection(date: LocalDate, itemSyncId: String) {
        appPreferences.toggleMyDayItemSelection(date, itemSyncId)
    }

    suspend fun setChecklistSortOption(option: ChecklistSortOption) {
        appPreferences.setChecklistSortOption(option)
    }

    suspend fun setChecklistSortAscending(ascending: Boolean) {
        appPreferences.setChecklistSortAscending(ascending)
    }

    suspend fun setPinnedChecklistId(id: Long?) {
        appPreferences.setPinnedChecklistId(id)
    }

    suspend fun setChecklistItemSortOption(option: ChecklistItemSortOption) {
        appPreferences.setChecklistItemSortOption(option)
    }

    suspend fun setTagColor(tag: String, colorArgb: Int) {
        appPreferences.setTagColor(tag, colorArgb)
    }

    suspend fun assignTagColor(tag: String, colorArgb: Int) {
        appPreferences.setTagColor(tag, colorArgb, isNewAssignment = true)
    }

    suspend fun setTagColors(tagColors: Map<String, TagColorRecord>) {
        appPreferences.setTagColors(tagColors)
    }

    suspend fun setDriveFolderName(name: String) {
        appPreferences.setDriveFolderName(name)
    }
}
