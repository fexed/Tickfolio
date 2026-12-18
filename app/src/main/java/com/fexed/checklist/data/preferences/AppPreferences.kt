package com.fexed.checklist.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.fexed.checklist.data.model.tagKey
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "checklist_settings")

data class TagColorRecord(
    val colorArgb: Int,
    val updatedAt: Long,
    val assignedAt: Long = updatedAt
)

data class MyDaySelection(
    val dateKey: String?,
    val itemSyncIds: Set<String>
)

enum class StartPageOption(val label: String, val description: String) {
    ALL_CHECKLISTS("All Checklists", "Always show the full list of checklists on launch"),
    LATEST_OPENED("Latest Opened", "Automatically open the most recently viewed checklist")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Paper Light"),
    DARK("Parchment Dark")
}

enum class ChecklistSortOption {
    TITLE,
    DUE_DATE,
    LAST_EDITED,
    CREATED,
    LAST_OPENED
}

enum class ChecklistItemSortOption {
    NAME,
    CREATED,
    TAG
}

data class UserPreferences(
    val startPage: StartPageOption,
    val themeMode: ThemeMode,
    val lastOpenedChecklistId: Long?,
    val handwritingFontEnabled: Boolean = false,
    val driveBackupEnabled: Boolean = false,
    val driveConsentAsked: Boolean = false,
    val driveFolderName: String = "Tickfolio",
    val lastDriveSyncAt: Long? = null,
    val driveSyncError: String? = null,
    val checklistSortOption: ChecklistSortOption = ChecklistSortOption.LAST_OPENED,
    val checklistSortAscending: Boolean = false,
    val tagColors: Map<String, TagColorRecord> = emptyMap(),
    val pinnedChecklistId: Long? = null,
    val checklistItemSortOption: ChecklistItemSortOption = ChecklistItemSortOption.CREATED
)

class AppPreferences(private val context: Context) {

    companion object {
        val KEY_START_PAGE = stringPreferencesKey("start_page")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_HANDWRITING_FONT_ENABLED = booleanPreferencesKey("handwriting_font_enabled")
        val KEY_LAST_OPENED_ID = longPreferencesKey("last_opened_id")
        val KEY_DRIVE_BACKUP_ENABLED = booleanPreferencesKey("drive_backup_enabled")
        val KEY_DRIVE_CONSENT_ASKED = booleanPreferencesKey("drive_consent_asked")
        val KEY_DRIVE_FOLDER_NAME = stringPreferencesKey("drive_folder_name")
        val KEY_LAST_DRIVE_SYNC_AT = longPreferencesKey("last_drive_sync_at")
        val KEY_DRIVE_SYNC_ERROR = stringPreferencesKey("drive_sync_error")
        val KEY_CHECKLIST_SORT_OPTION = stringPreferencesKey("checklist_sort_option")
        val KEY_CHECKLIST_SORT_ASCENDING = booleanPreferencesKey("checklist_sort_ascending")
        val KEY_PINNED_CHECKLIST_ID = longPreferencesKey("pinned_checklist_id")
        val KEY_CHECKLIST_ITEM_SORT_OPTION = stringPreferencesKey("checklist_item_sort_option")
        val KEY_TAG_COLORS = stringPreferencesKey("tag_colors")
        val KEY_MY_DAY_DATE = stringPreferencesKey("my_day_date")
        val KEY_MY_DAY_ITEM_SYNC_IDS = stringPreferencesKey("my_day_item_sync_ids")
    }
    private val gson = Gson()
    private val tagColorsType = object : TypeToken<Map<String, TagColorRecord>>() {}.type

    val userPreferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val startPageName = prefs[KEY_START_PAGE] ?: StartPageOption.ALL_CHECKLISTS.name
        val startPage = try {
            StartPageOption.valueOf(startPageName)
        } catch (_: Exception) {
            StartPageOption.ALL_CHECKLISTS
        }

        val themeModeName = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = try {
            ThemeMode.valueOf(themeModeName)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }

        val lastOpenedId = prefs[KEY_LAST_OPENED_ID]
        val checklistSortOption = try {
            ChecklistSortOption.valueOf(
                prefs[KEY_CHECKLIST_SORT_OPTION] ?: ChecklistSortOption.LAST_OPENED.name
            )
        } catch (_: IllegalArgumentException) {
            ChecklistSortOption.LAST_OPENED
        }
        val checklistItemSortOption = try {
            ChecklistItemSortOption.valueOf(
                prefs[KEY_CHECKLIST_ITEM_SORT_OPTION] ?: ChecklistItemSortOption.CREATED.name
            )
        } catch (_: IllegalArgumentException) {
            ChecklistItemSortOption.CREATED
        }

        UserPreferences(
            startPage = startPage,
            themeMode = themeMode,
            lastOpenedChecklistId = lastOpenedId,
            handwritingFontEnabled = prefs[KEY_HANDWRITING_FONT_ENABLED] ?: false,
            driveBackupEnabled = prefs[KEY_DRIVE_BACKUP_ENABLED] ?: false,
            driveConsentAsked = prefs[KEY_DRIVE_CONSENT_ASKED] ?: false,
            driveFolderName = prefs[KEY_DRIVE_FOLDER_NAME] ?: "Tickfolio",
            lastDriveSyncAt = prefs[KEY_LAST_DRIVE_SYNC_AT],
            driveSyncError = prefs[KEY_DRIVE_SYNC_ERROR],
            checklistSortOption = checklistSortOption,
            checklistSortAscending = prefs[KEY_CHECKLIST_SORT_ASCENDING] ?: false,
            tagColors = prefs[KEY_TAG_COLORS]?.let {
                gson.fromJson<Map<String, TagColorRecord>>(it, tagColorsType).orEmpty()
            }.orEmpty(),
            pinnedChecklistId = prefs[KEY_PINNED_CHECKLIST_ID],
            checklistItemSortOption = checklistItemSortOption
        )
    }

    val myDaySelectionFlow: Flow<MyDaySelection> = context.dataStore.data.map { prefs ->
        MyDaySelection(
            dateKey = prefs[KEY_MY_DAY_DATE],
            itemSyncIds = prefs[KEY_MY_DAY_ITEM_SYNC_IDS]
                ?.split(',')
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
        )
    }

    suspend fun setMyDayItemSelected(date: LocalDate, itemSyncId: String, selected: Boolean) {
        require(itemSyncId.isNotBlank()) { "Item sync ID must not be blank" }
        updateMyDayItemSelection(date.toString(), itemSyncId) { current ->
            if (selected) current + itemSyncId else current - itemSyncId
        }
    }

    suspend fun toggleMyDayItemSelection(date: LocalDate, itemSyncId: String) {
        require(itemSyncId.isNotBlank()) { "Item sync ID must not be blank" }
        updateMyDayItemSelection(date.toString(), itemSyncId) { current ->
            if (itemSyncId in current) current - itemSyncId else current + itemSyncId
        }
    }

    private suspend fun updateMyDayItemSelection(
        dateKey: String,
        itemSyncId: String,
        transform: (Set<String>) -> Set<String>
    ) {
        context.dataStore.edit { prefs ->
            val current = if (prefs[KEY_MY_DAY_DATE] == dateKey) {
                prefs[KEY_MY_DAY_ITEM_SYNC_IDS]
                    ?.split(',')
                    ?.filter { it.isNotBlank() }
                    ?.toSet()
                    .orEmpty()
            } else {
                emptySet()
            }
            val updated = transform(current)
            prefs[KEY_MY_DAY_DATE] = dateKey
            prefs[KEY_MY_DAY_ITEM_SYNC_IDS] = updated.sorted().joinToString(",")
        }
    }

    suspend fun setStartPage(option: StartPageOption) {
        context.dataStore.edit { prefs ->
            prefs[KEY_START_PAGE] = option.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setHandwritingFontEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HANDWRITING_FONT_ENABLED] = enabled
        }
    }

    suspend fun setChecklistSortOption(option: ChecklistSortOption) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CHECKLIST_SORT_OPTION] = option.name
        }
    }

    suspend fun setChecklistSortAscending(ascending: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CHECKLIST_SORT_ASCENDING] = ascending
        }
    }

    suspend fun setPinnedChecklistId(id: Long?) {
        context.dataStore.edit { prefs ->
            if (id == null) {
                prefs.remove(KEY_PINNED_CHECKLIST_ID)
            } else {
                prefs[KEY_PINNED_CHECKLIST_ID] = id
            }
        }
    }

    suspend fun setChecklistItemSortOption(option: ChecklistItemSortOption) {
        context.dataStore.edit { prefs ->
            prefs[KEY_CHECKLIST_ITEM_SORT_OPTION] = option.name
        }
    }

    suspend fun setTagColor(tag: String, colorArgb: Int, isNewAssignment: Boolean = false) {
        val key = tagKey(tag)
        require(key.isNotEmpty()) { "Tag must not be blank" }
        context.dataStore.edit { prefs ->
            val colors = prefs[KEY_TAG_COLORS]
                ?.let { gson.fromJson<Map<String, TagColorRecord>>(it, tagColorsType).orEmpty() }
                .orEmpty()
                .toMutableMap()
            val now = System.currentTimeMillis()
            val existing = colors[key]
            val updatedAt = maxOf(now, (existing?.updatedAt ?: 0L) + 1)
            colors[key] = TagColorRecord(
                colorArgb = colorArgb,
                updatedAt = updatedAt,
                assignedAt = if (isNewAssignment) {
                    updatedAt
                } else {
                    existing?.assignedAt?.takeIf { it > 0L } ?: existing?.updatedAt ?: updatedAt
                }
            )
            prefs[KEY_TAG_COLORS] = gson.toJson(colors)
        }
    }

    suspend fun setTagColors(tagColors: Map<String, TagColorRecord>) {
        val normalizedTagColors = tagColors.mapKeys { tagKey(it.key) }
        context.dataStore.edit { prefs ->
            val localColors = prefs[KEY_TAG_COLORS]
                ?.let { gson.fromJson<Map<String, TagColorRecord>>(it, tagColorsType).orEmpty() }
                .orEmpty()
            val mergedColors = (localColors.keys + normalizedTagColors.keys).associateWith { key ->
                val local = localColors[key]
                val incoming = normalizedTagColors[key]
                if (incoming != null && (local == null || incoming.updatedAt > local.updatedAt)) {
                    incoming
                } else {
                    local ?: incoming!!
                }
            }
            prefs[KEY_TAG_COLORS] = gson.toJson(mergedColors)
        }
    }

    suspend fun setLastOpenedChecklistId(id: Long) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_OPENED_ID] = id
        }
    }

    suspend fun setDriveBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DRIVE_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setDriveConsentAsked() {
        context.dataStore.edit { prefs ->
            prefs[KEY_DRIVE_CONSENT_ASKED] = true
        }
    }

    suspend fun setDriveFolderName(name: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_DRIVE_FOLDER_NAME] = name.trim()
        }
    }

    suspend fun setLastDriveSyncAt(timestamp: Long) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_DRIVE_SYNC_AT] = timestamp
            prefs.remove(KEY_DRIVE_SYNC_ERROR)
        }
    }

    suspend fun setDriveSyncError(error: String?) {
        context.dataStore.edit { prefs ->
            if (error == null) prefs.remove(KEY_DRIVE_SYNC_ERROR)
            else prefs[KEY_DRIVE_SYNC_ERROR] = error
        }
    }
}
