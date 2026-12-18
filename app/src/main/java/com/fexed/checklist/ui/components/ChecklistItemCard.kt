package com.fexed.checklist.ui.components

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fexed.checklist.R
import coil.compose.AsyncImage
import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.model.ChecklistRecurrence
import com.fexed.checklist.data.model.normalizeTags
import com.fexed.checklist.data.preferences.TagColorRecord
import com.fexed.checklist.data.preferences.ThemeMode
import com.fexed.checklist.ui.theme.ChecklistTheme
import com.fexed.checklist.util.RecurrenceSchedule
import java.io.File

@Composable
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
fun ChecklistItemCard(
    item: ChecklistItem,
    onProgressChange: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMove: () -> Unit = {},
    onViewImage: (String) -> Unit,
    tagColors: Map<String, TagColorRecord> = emptyMap(),
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    onSelectionClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    val checkControlDescription = stringResource(
        R.string.item_check_control_desc,
        item.title,
        item.completedChecks,
        item.requiredChecks
    )
    val checkControlState = stringResource(
        R.string.item_checks_progress,
        item.completedChecks,
        item.requiredChecks
    )
    val isSingleLineItem = item.description.isBlank() &&
        item.link.isBlank() &&
        item.tags.isEmpty() &&
        item.dueAt == null &&
        item.requiredChecks <= 1 &&
        item.imageUri.isNullOrBlank()

    val cardColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            item.isCompleted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(durationMillis = 200),
        label = "itemCardColor"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(
                        alpha = if (item.isCompleted) 0.2f else 0.45f
                    )
                },
                shape = RoundedCornerShape(12.dp)
            )
            .semantics {
                contentDescription = checkControlDescription
                stateDescription = checkControlState
                selected = isSelected
            }
            .combinedClickable(
                role = Role.Checkbox,
                onLongClickLabel = if (onLongClick == null) null else stringResource(
                    if (isSelected) {
                        R.string.deselect_checklist_item_desc
                    } else {
                        R.string.select_checklist_item_desc
                    }
                ),
                onClick = {
                    if (onSelectionClick != null) {
                        onSelectionClick()
                    } else {
                        onProgressChange(if (item.isCompleted) 0 else item.completedChecks + 1)
                    }
                },
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (item.isCompleted) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = if (isSingleLineItem) {
                Alignment.CenterVertically
            } else {
                Alignment.Top
            }
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(40.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (item.isCompleted) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    CircularProgressIndicator(
                        progress = {
                            item.completedChecks.coerceIn(0, item.requiredChecks).toFloat() /
                                item.requiredChecks.coerceAtLeast(1)
                        },
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        strokeWidth = 2.5.dp
                    )
                    if (item.completedChecks > 0) {
                        Text(
                            text = item.completedChecks.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Content: Title, Description, Tags
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )

                if (item.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (item.isCompleted) 0.5f else 0.85f
                        )
                    )
                }

                if (item.link.isNotBlank()) {
                    ChecklistLinkPreview(
                        link = item.link,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                item.dueAt?.let { dueAt ->
                    val recurrence = item.dueRecurrenceFrequency
                        ?.let { name -> ChecklistRecurrence.values().firstOrNull { it.name == name } }
                    val displayedDueAt = recurrence?.let {
                        RecurrenceSchedule.nextOccurrenceAtOrAfter(dueAt, System.currentTimeMillis(), it)
                    } ?: dueAt
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Event,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (displayedDueAt < System.currentTimeMillis() && !item.isCompleted) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Text(
                            text = stringResource(
                                if (displayedDueAt < System.currentTimeMillis() && !item.isCompleted) {
                                    R.string.item_due_overdue
                                } else {
                                    R.string.item_due_date_display
                                },
                                DateUtils.formatDateTime(
                                    context,
                                    displayedDueAt,
                                    DateUtils.FORMAT_SHOW_DATE or
                                        DateUtils.FORMAT_ABBREV_MONTH or
                                        DateUtils.FORMAT_SHOW_TIME or
                                        DateUtils.FORMAT_SHOW_YEAR
                                )
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (displayedDueAt < System.currentTimeMillis() && !item.isCompleted) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    recurrence?.let {
                        Text(
                            text = stringResource(
                                R.string.item_due_recurrence_summary,
                                when (it) {
                                    ChecklistRecurrence.DAILY -> stringResource(R.string.recurrence_daily)
                                    ChecklistRecurrence.WEEKLY -> stringResource(R.string.recurrence_weekly)
                                    ChecklistRecurrence.MONTHLY -> stringResource(R.string.recurrence_monthly)
                                }
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (item.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        normalizeTags(item.tags).forEach { tag ->
                            TagChip(
                                tag = tag,
                                colorArgb = tagColorFor(tag, tagColors)
                            )
                        }
                    }
                }

                if (item.requiredChecks > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = { onProgressChange(item.completedChecks - 1) },
                            enabled = item.completedChecks > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = stringResource(R.string.decrease_item_checks),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.item_checks_progress,
                                item.completedChecks,
                                item.requiredChecks
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Attached Picture Thumbnail (if present)
            if (!item.imageUri.isNullOrBlank()) {
                val imageFile = File(item.imageUri)
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp, top = 4.dp)
                        .size(54.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onViewImage(item.imageUri) },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = stringResource(R.string.item_photo_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(54.dp)
                    )
                }
            }

            // More Options Dropdown
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_item_options_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    if (!item.imageUri.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.menu_view_photo)) },
                            leadingIcon = {
                                Icon(Icons.Default.Image, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onViewImage(item.imageUri)
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_edit_item)) },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_move_item)) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onMove()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_delete_item)) },
                        leadingIcon = {
                            Icon(Icons.Default.Delete, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Preview(name = "Item Card - Incomplete", showBackground = true, backgroundColor = 0xFFF8F4EC)
@Composable
private fun ChecklistItemCardPreview() {
    ChecklistTheme(themeMode = ThemeMode.LIGHT) {
        ChecklistItemCard(
            item = ChecklistItem(
                id = 1,
                checklistId = 1,
                title = "Check Engine Oil Level",
                description = "Warm up engine, wipe dipstick, ensure level is between min and max",
                tags = listOf("Engine"),
                isCompleted = false
            ),
            onProgressChange = {},
            onEdit = {},
            onDelete = {},
            onViewImage = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(name = "Item Card - Completed (Dark)", showBackground = true, backgroundColor = 0xFF171513)
@Composable
private fun ChecklistItemCardCompletedPreview() {
    ChecklistTheme(themeMode = ThemeMode.DARK) {
        ChecklistItemCard(
            item = ChecklistItem(
                id = 2,
                checklistId = 1,
                title = "Passport & International ID",
                description = "Kept in front pocket of backpack",
                tags = listOf("Documents"),
                requiredChecks = 3,
                completedChecks = 1
            ),
            onProgressChange = {},
            onEdit = {},
            onDelete = {},
            onViewImage = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
