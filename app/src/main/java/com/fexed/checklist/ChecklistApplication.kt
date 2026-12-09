package com.fexed.checklist

import android.app.Application
import android.util.Log
import com.fexed.checklist.BuildConfig
import com.fexed.checklist.data.local.ChecklistDatabase
import com.fexed.checklist.data.preferences.AppPreferences
import com.fexed.checklist.data.reminder.GeofenceManager
import com.fexed.checklist.data.reminder.ItemDueDateScheduler
import com.fexed.checklist.data.reminder.RecurringChecklistReminderScheduler
import com.fexed.checklist.data.recurrence.RecurringChecklistScheduler
import com.fexed.checklist.data.sync.DriveSyncScheduler
import com.fexed.checklist.data.repository.ChecklistRepository
import com.fexed.checklist.data.wear.WearSync
import com.fexed.checklist.shortcuts.ChecklistShortcut
import com.fexed.checklist.shortcuts.ChecklistShortcutUpdater
import com.fexed.checklist.ui.screens.overview.sortChecklists
import com.fexed.checklist.util.SampleDataProvider
import com.fexed.checklist.widget.ChecklistWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ChecklistApplication : Application() {

    val database by lazy { ChecklistDatabase.getDatabase(this) }
    val appPreferences by lazy { AppPreferences(this) }
    val repository by lazy { ChecklistRepository(database.checklistDao(), appPreferences) }
    val geofenceManager by lazy { GeofenceManager(this) }

    private val applicationScope = CoroutineScope(Dispatchers.IO)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        RecurringChecklistScheduler.ensureScheduled(this)
        if (!BuildConfig.GOOGLE_DRIVE_ENABLED) {
            DriveSyncScheduler.cancel(this)
        }
        publishWearSnapshot()
        applicationScope.launch {
            database.invalidationTracker
                .createFlow("checklists", "checklist_items")
                .debounce(1_000)
                .collect {
                    publishWearSnapshot()
                }
        }
        applicationScope.launch {
            combine(repository.allChecklists, repository.userPreferences) { checklists, preferences ->
                sortChecklists(
                    checklists = checklists,
                    option = preferences.checklistSortOption,
                    ascending = preferences.checklistSortAscending,
                    pinnedChecklistId = preferences.pinnedChecklistId
                ).map { checklist ->
                    ChecklistShortcut(
                        id = checklist.checklist.id,
                        title = checklist.checklist.title
                    )
                }
            }
                .distinctUntilChanged()
                .collect { checklists ->
                    ChecklistShortcutUpdater.update(this@ChecklistApplication, checklists)
                }
        }
        applicationScope.launch {
            ItemDueDateScheduler.reconcile(
                this@ChecklistApplication,
                database.checklistDao().getItemsWithDueDates()
            )
        }
        applicationScope.launch {
            database.invalidationTracker
                .createFlow("checklist_items")
                .debounce(500)
                .collect {
                    ItemDueDateScheduler.reconcile(
                        this@ChecklistApplication,
                        database.checklistDao().getItemsWithDueDates()
                    )
                }
        }
        applicationScope.launch {
            database.invalidationTracker
                .createFlow("checklists", "checklist_items")
                .debounce(500)
                .collect {
                    RecurringChecklistReminderScheduler.reconcile(
                        this@ChecklistApplication,
                        database.checklistDao().getAllChecklistsForWidget()
                    )
                }
        }
        applicationScope.launch {
            database.invalidationTracker
                .createFlow("checklists", "checklist_items", "sync_tombstones")
                .debounce(250)
                .collect {
                    ChecklistWidgetUpdater.updateAll(this@ChecklistApplication)
                }
        }
        if (BuildConfig.GOOGLE_DRIVE_ENABLED) {
            applicationScope.launch {
                database.invalidationTracker
                    .createFlow("checklists", "checklist_items", "sync_tombstones")
                    .debounce(2_000)
                    .collect {
                        val backupEnabled = appPreferences.userPreferencesFlow
                            .map { it.driveBackupEnabled }
                            .first()
                        if (backupEnabled) DriveSyncScheduler.enqueueNow(this@ChecklistApplication)
                    }
            }
            applicationScope.launch {
                appPreferences.userPreferencesFlow
                    .map { Triple(it.driveBackupEnabled, it.driveFolderName, it.tagColors) }
                    .distinctUntilChanged()
                    .collect { (enabled, _, _) ->
                        if (enabled) {
                            DriveSyncScheduler.ensureScheduled(this@ChecklistApplication)
                            DriveSyncScheduler.enqueueNow(this@ChecklistApplication)
                        } else {
                            DriveSyncScheduler.cancel(this@ChecklistApplication)
                        }
                    }
            }
        }
        applicationScope.launch {
            appPreferences.userPreferencesFlow
                .map { it.themeMode }
                .distinctUntilChanged()
                .collect {
                    ChecklistWidgetUpdater.updateAll(this@ChecklistApplication)
                }
        }
    }

    private fun publishWearSnapshot() {
        applicationScope.launch {
            try {
                WearSync.publishChecklists(this@ChecklistApplication, database.checklistDao())
            } catch (error: Exception) {
                Log.e("TickfolioWearSync", "Unable to publish checklist snapshot to Wear OS", error)
            }
        }
    }
}
