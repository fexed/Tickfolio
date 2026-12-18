package com.fexed.checklist.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.model.ChecklistRecurrence
import com.fexed.checklist.data.model.ChecklistWithItems
import com.fexed.checklist.data.model.normalizeTags
import com.fexed.checklist.data.model.tagKey
import com.fexed.checklist.data.preferences.TagColorRecord
import com.fexed.checklist.data.preferences.ChecklistItemSortOption
import com.fexed.checklist.data.repository.ChecklistRepository
import com.fexed.checklist.ui.components.nextTagColor
import com.fexed.checklist.ui.components.tagColorFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DetailUiState(
    val checklistWithItems: ChecklistWithItems? = null,
    val selectedTag: String? = null,
    val searchQuery: String = "",
    val tagColors: Map<String, TagColorRecord> = emptyMap(),
    val hideCompleted: Boolean = false,
    val itemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.CREATED,
    val isLoading: Boolean = true
) {
    val filteredItems: List<ChecklistItem>
        get() {
            val items = checklistWithItems?.items ?: emptyList()
            val filtered = items.filter { item ->
                val matchesTag = selectedTag == null || item.tags.any {
                    it.equals(selectedTag, ignoreCase = true)
                }
                val matchesSearch = searchQuery.isBlank() ||
                        item.title.contains(searchQuery, ignoreCase = true) ||
                        item.description.contains(searchQuery, ignoreCase = true) ||
                        item.tags.any { it.contains(searchQuery, ignoreCase = true) }
                val matchesHideCompleted = !hideCompleted || !item.isCompleted
                matchesTag && matchesSearch && matchesHideCompleted
            }
            return sortChecklistItems(filtered, itemSortOption)
        }
}

class ChecklistDetailViewModel(
    private val checklistId: Long,
    private val repository: ChecklistRepository
) : ViewModel() {

    private val tagColorAssignmentMutex = Mutex()
    private val _selectedTag = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _hideCompleted = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.markChecklistOpened(checklistId)
        }
    }

    val uiState: StateFlow<DetailUiState> = combine(
        repository.getChecklist(checklistId),
        _selectedTag,
        _searchQuery,
        _hideCompleted,
        repository.userPreferences
    ) { checklistWithItems, tag, query, hideComp, preferences ->
        DetailUiState(
            checklistWithItems = checklistWithItems,
            selectedTag = tag,
            searchQuery = query,
            tagColors = preferences.tagColors,
            hideCompleted = hideComp,
            itemSortOption = preferences.checklistItemSortOption,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DetailUiState()
    )

    val allChecklists: StateFlow<List<ChecklistWithItems>> = repository.allChecklists.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun onTagSelected(tag: String?) {
        _selectedTag.value = tag
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun setTagColor(tag: String, colorArgb: Int) {
        viewModelScope.launch {
            repository.setTagColor(tag, colorArgb)
        }
    }

    fun toggleHideCompleted() {
        _hideCompleted.value = !_hideCompleted.value
    }

    fun setItemSortOption(option: ChecklistItemSortOption) {
        viewModelScope.launch {
            repository.setChecklistItemSortOption(option)
        }
    }

    fun setItemCheckCount(id: Long, completedChecks: Int) {
        viewModelScope.launch {
            repository.setItemCheckCount(id, completedChecks)
        }
    }

    fun setItemsCompleted(items: List<ChecklistItem>, completed: Boolean) {
        viewModelScope.launch {
            items.forEach { item ->
                repository.setItemCheckCount(
                    id = item.id,
                    completedChecks = if (completed) item.requiredChecks else 0
                )
            }
        }
    }

    fun addItem(
        title: String,
        description: String,
        link: String,
        tags: List<String>,
        imageUri: String?,
        requiredChecks: Int,
        dueAt: Long?,
        dueRecurrenceFrequency: ChecklistRecurrence?
    ) {
        viewModelScope.launch {
            assignColorsForNewTags(tags)
            repository.addItem(
                checklistId = checklistId,
                title = title,
                description = description,
                tags = tags,
                imageUri = imageUri,
                requiredChecks = requiredChecks,
                dueAt = dueAt,
                dueRecurrenceFrequency = dueRecurrenceFrequency,
                link = link
            )
        }
    }

    fun updateItem(
        item: ChecklistItem,
        title: String,
        description: String,
        link: String,
        tags: List<String>,
        imageUri: String?,
        requiredChecks: Int,
        dueAt: Long?,
        dueRecurrenceFrequency: ChecklistRecurrence?
    ) {
        viewModelScope.launch {
            assignColorsForNewTags(tags)
            val completedChecks = item.completedChecks.coerceIn(0, requiredChecks)
            repository.updateItem(
                item.copy(
                    title = title,
                    description = description,
                    link = link,
                    tags = normalizeTags(tags),
                    imageUri = imageUri,
                    isCompleted = completedChecks >= requiredChecks,
                    requiredChecks = requiredChecks,
                    completedChecks = completedChecks,
                    dueAt = dueAt,
                    dueRecurrenceFrequency = dueRecurrenceFrequency?.name,
                    dueNotificationSentAt = if (item.dueAt == dueAt) {
                        item.dueNotificationSentAt
                    } else {
                        null
                    }
                )
            )
        }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            repository.deleteItem(id)
        }
    }

    private suspend fun assignColorsForNewTags(tags: List<String>) {
        tagColorAssignmentMutex.withLock {
            val existingTags = repository.allChecklists.first()
                .flatMap { checklist -> checklist.items.flatMap { it.tags } }
            val existingTagKeys = existingTags.mapTo(mutableSetOf(), ::tagKey)
            val colors = repository.userPreferences.first().tagColors
            val existingColors = colors.values.map { it.colorArgb }.toMutableList()
            existingTags
                .distinctBy(::tagKey)
                .filter { colors[tagKey(it)] == null }
                .forEach { existingColors += tagColorFor(it, colors) }
            var lastAddedColor = colors.values.maxByOrNull {
                it.assignedAt.takeIf { assignedAt -> assignedAt > 0L } ?: it.updatedAt
            }?.colorArgb

            normalizeTags(tags).forEach { tag ->
                val key = tagKey(tag)
                if (key !in existingTagKeys && colors[key] == null) {
                    val color = nextTagColor(existingColors, lastAddedColor)
                    repository.assignTagColor(tag, color)
                    existingColors += color
                    lastAddedColor = color
                }
            }
        }
    }

    fun deleteItems(ids: Set<Long>) {
        viewModelScope.launch {
            ids.forEach { repository.deleteItem(it) }
        }
    }

    fun moveItems(ids: Set<Long>, destinationChecklistId: Long) {
        viewModelScope.launch {
            repository.moveItems(ids, destinationChecklistId)
        }
    }

    fun resetAllItems() {
        viewModelScope.launch {
            repository.resetAllItems(checklistId)
        }
    }

    fun completeAllItems() {
        viewModelScope.launch {
            repository.completeAllItems(checklistId)
        }
    }

    fun updateChecklist(title: String, description: String, iconName: String) {
        viewModelScope.launch {
            val current = uiState.value.checklistWithItems?.checklist ?: return@launch
            repository.updateChecklist(current.copy(title = title, description = description, iconName = iconName))
        }
    }

    fun updateReminders(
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
        viewModelScope.launch {
            repository.updateChecklistReminders(
                checklistId = checklistId,
                reminderTime = reminderTime,
                geofenceLat = geofenceLat,
                geofenceLng = geofenceLng,
                geofenceRadius = geofenceRadius,
                geofenceName = geofenceName,
                recurrence = recurrence,
                recurrenceTimeMinutes = recurrenceTimeMinutes,
                recurrenceDayOfWeek = recurrenceDayOfWeek,
                recurrenceDayOfMonth = recurrenceDayOfMonth,
                reminderRecurrence = reminderRecurrence,
                reminderRecurrenceTimeMinutes = reminderRecurrenceTimeMinutes,
                reminderRecurrenceDayOfWeek = reminderRecurrenceDayOfWeek,
                reminderRecurrenceDayOfMonth = reminderRecurrenceDayOfMonth
            )
        }
    }

    fun deleteChecklist(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteChecklist(checklistId)
            onDeleted()
        }
    }
}

class ChecklistDetailViewModelFactory(
    private val checklistId: Long,
    private val repository: ChecklistRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ChecklistDetailViewModel(checklistId, repository) as T
    }
}
