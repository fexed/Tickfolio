package com.fexed.checklist.shortcuts

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.fexed.checklist.EXTRA_OPEN_CHECKLIST_ID
import com.fexed.checklist.MainActivity
import com.fexed.checklist.R

internal data class ChecklistShortcut(
    val id: Long,
    val title: String
)

internal object ChecklistShortcutUpdater {
    private const val TAG = "ChecklistShortcuts"

    fun update(context: Context, checklists: List<ChecklistShortcut>) {
        val shortcuts = checklists
            .take(ShortcutManagerCompat.getMaxShortcutCountPerActivity(context))
            .mapIndexed { rank, checklist ->
                ShortcutInfoCompat.Builder(context, "checklist-${checklist.id}")
                    .setShortLabel(checklist.title)
                    .setLongLabel(checklist.title)
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setRank(rank)
                    .setIntent(
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            putExtra(EXTRA_OPEN_CHECKLIST_ID, checklist.id)
                        }
                    )
                    .build()
            }

        if (!ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)) {
            Log.w(TAG, "Launcher declined the dynamic checklist shortcuts update")
        }
    }
}
