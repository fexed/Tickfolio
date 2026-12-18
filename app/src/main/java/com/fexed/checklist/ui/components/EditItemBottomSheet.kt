package com.fexed.checklist.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.text.format.DateFormat as AndroidDateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fexed.checklist.R
import com.fexed.checklist.data.model.ChecklistItem
import com.fexed.checklist.data.model.ChecklistRecurrence
import com.fexed.checklist.data.model.normalizeTags
import com.fexed.checklist.data.model.tagKey
import com.fexed.checklist.data.preferences.TagColorRecord
import com.fexed.checklist.data.preferences.ThemeMode
import com.fexed.checklist.ui.theme.ChecklistTheme
import com.fexed.checklist.util.ImageStorageHelper
import java.io.File
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditItemBottomSheet(
    sheetState: SheetState,
    initialItem: ChecklistItem? = null,
    availableTags: List<String> = emptyList(),
    tagColors: Map<String, TagColorRecord> = emptyMap(),
    onTagColorChange: (String, Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        description: String,
        link: String,
        tags: List<String>,
        imageUri: String?,
        requiredChecks: Int,
        dueAt: Long?,
        dueRecurrenceFrequency: ChecklistRecurrence?
    ) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var title by remember { mutableStateOf(initialItem?.title ?: "") }
    var description by remember { mutableStateOf(initialItem?.description ?: "") }
    var link by remember(initialItem?.syncId) { mutableStateOf(initialItem?.link.orEmpty()) }
    var tagInput by remember { mutableStateOf("") }
    var selectedTags by remember(initialItem?.syncId) {
        mutableStateOf(initialItem?.tags.orEmpty())
    }
    var colorPickerTag by remember { mutableStateOf<String?>(null) }
    var imageUri by remember { mutableStateOf(initialItem?.imageUri) }
    var titleError by remember { mutableStateOf(false) }
    var linkError by remember { mutableStateOf(false) }
    var requiredChecks by remember { mutableStateOf(initialItem?.requiredChecks?.toString() ?: "1") }
    var requiredChecksError by remember { mutableStateOf(false) }
    var dueAt by remember(initialItem?.syncId) { mutableStateOf(initialItem?.dueAt) }
    var dueRecurrenceFrequency by remember(initialItem?.syncId) {
        mutableStateOf(
            ChecklistRecurrence.values().firstOrNull {
                it.name == initialItem?.dueRecurrenceFrequency
            }
        )
    }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var showDiscardChangesDialog by remember { mutableStateOf(false) }

    fun showDueDatePicker() {
        val current = Calendar.getInstance().apply {
            dueAt?.let(::setTimeInMillis)
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val selected = Calendar.getInstance().apply {
                    dueAt?.let { setTimeInMillis(it) }
                    set(year, month, dayOfMonth)
                }
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        selected.set(Calendar.HOUR_OF_DAY, hourOfDay)
                        selected.set(Calendar.MINUTE, minute)
                        selected.set(Calendar.SECOND, 0)
                        selected.set(Calendar.MILLISECOND, 0)
                        dueAt = selected.timeInMillis
                    },
                    current.get(Calendar.HOUR_OF_DAY),
                    current.get(Calendar.MINUTE),
                    AndroidDateFormat.is24HourFormat(context)
                ).show()
            },
            current.get(Calendar.YEAR),
            current.get(Calendar.MONTH),
            current.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = ImageStorageHelper.saveImageToInternalStorage(context, uri)
            if (savedPath != null) {
                // If there was an old image, delete it
                if (imageUri != null && imageUri != initialItem?.imageUri) {
                    ImageStorageHelper.deleteImage(imageUri)
                }
                imageUri = savedPath
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (file != null) {
            if (success) {
                val savedPath = ImageStorageHelper.saveImageToInternalStorage(context, Uri.fromFile(file))
                if (savedPath != null) {
                    if (imageUri != null && imageUri != initialItem?.imageUri) {
                        ImageStorageHelper.deleteImage(imageUri)
                    }
                    imageUri = savedPath
                }
            }
            if (file.exists()) file.delete()
        }
    }

    fun hasNewItemContent(): Boolean =
        title.isNotBlank() ||
            description.isNotBlank() ||
            link.isNotBlank() ||
            tagInput.isNotBlank() ||
            selectedTags.isNotEmpty() ||
            imageUri != null ||
            requiredChecks != "1" ||
            dueAt != null ||
            dueRecurrenceFrequency != null

    fun saveItemIfValid(): Boolean {
        val checkCount = requiredChecks.toIntOrNull()
        titleError = title.isBlank()
        linkError = link.isNotBlank() && !isSupportedChecklistLink(link)
        requiredChecksError = checkCount == null || checkCount < 1
        if (titleError || linkError || checkCount == null || checkCount < 1) return false

        onConfirm(
            title.trim(),
            description.trim(),
            link.trim(),
            normalizeTags(selectedTags + tagInput),
            imageUri,
            checkCount,
            dueAt,
            dueRecurrenceFrequency
        )
        return true
    }

    fun requestDismiss() {
        if (initialItem != null) {
            showDiscardChangesDialog = true
        } else if (!hasNewItemContent()) {
            pendingCameraFile?.let { if (it.exists()) it.delete() }
            pendingCameraFile = null
            onDismiss()
        } else if (!saveItemIfValid()) {
            coroutineScope.launch { sheetState.show() }
        }
    }

    fun discardEdit() {
        if (imageUri != initialItem?.imageUri) {
            ImageStorageHelper.deleteImage(imageUri)
        }
        pendingCameraFile?.let { if (it.exists()) it.delete() }
        pendingCameraFile = null
        showDiscardChangesDialog = false
        onDismiss()
    }

    val sheetContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
        ) {
            Text(
                text = if (initialItem == null) stringResource(R.string.sheet_title_new_item) else stringResource(R.string.sheet_title_edit_item),
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Title
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    if (it.isNotBlank()) titleError = false
                },
                label = { Text(stringResource(R.string.label_item_title)) },
                placeholder = { Text(stringResource(R.string.placeholder_item_title)) },
                isError = titleError,
                supportingText = if (titleError) {
                    { Text(stringResource(R.string.error_title_required)) }
                } else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = requiredChecks,
                onValueChange = {
                    requiredChecks = it.filter(Char::isDigit)
                    requiredChecksError = false
                },
                label = { Text(stringResource(R.string.label_required_checks)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = requiredChecksError,
                supportingText = if (requiredChecksError) {
                    { Text(stringResource(R.string.error_required_checks)) }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Description / Notes
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.label_item_description)) },
                placeholder = { Text(stringResource(R.string.placeholder_item_description)) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = link,
                onValueChange = {
                    link = it
                    if (it.isBlank() || isSupportedChecklistLink(it)) linkError = false
                },
                label = { Text(stringResource(R.string.label_item_link)) },
                placeholder = { Text(stringResource(R.string.placeholder_item_link)) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    keyboardType = KeyboardType.Uri
                ),
                isError = linkError,
                supportingText = if (linkError) {
                    { Text(stringResource(R.string.error_item_link_invalid)) }
                } else {
                    { Text(stringResource(R.string.item_link_optional_description)) }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
            if (link.isNotBlank() && !linkError && isSupportedChecklistLink(link)) {
                ChecklistLinkPreview(
                    link = link.trim(),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Tags
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text(stringResource(R.string.label_item_tag)) },
                    placeholder = { Text(stringResource(R.string.placeholder_item_tag)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
                IconButton(
                    onClick = {
                        selectedTags = normalizeTags(selectedTags + tagInput)
                        tagInput = ""
                    },
                    enabled = tagInput.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_tag_desc))
                }
            }

            if (selectedTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.selected_tags_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    normalizeTags(selectedTags).forEach { selectedTag ->
                        TagChip(
                            tag = selectedTag,
                            colorArgb = tagColorFor(selectedTag, tagColors),
                            onClick = {
                                selectedTags = selectedTags.filterNot {
                                    it.equals(selectedTag, ignoreCase = true)
                                }
                            }
                        )
                        IconButton(
                            onClick = { colorPickerTag = selectedTag },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Palette,
                                contentDescription = stringResource(R.string.choose_tag_color_desc, selectedTag),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Tag suggestions chips
            if (availableTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.label_existing_tags),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availableTags.forEach { existingTag ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TagChip(
                                tag = existingTag,
                                isSelected = selectedTags.any { it.equals(existingTag, ignoreCase = true) },
                                colorArgb = tagColorFor(existingTag, tagColors),
                                onClick = {
                                    selectedTags = if (selectedTags.any { it.equals(existingTag, ignoreCase = true) }) {
                                        selectedTags.filterNot { it.equals(existingTag, ignoreCase = true) }
                                    } else {
                                        normalizeTags(selectedTags + existingTag)
                                    }
                                }
                            )
                            IconButton(
                                onClick = { colorPickerTag = existingTag },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Palette,
                                    contentDescription = stringResource(R.string.choose_tag_color_desc, existingTag),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.item_due_date_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = ::showDueDatePicker,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dueAt?.let {
                            java.text.DateFormat.getDateTimeInstance().format(Date(it))
                        } ?: stringResource(R.string.item_due_date_set),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dueAt != null) {
                    TextButton(onClick = {
                        dueAt = null
                        dueRecurrenceFrequency = null
                    }) {
                        Text(stringResource(R.string.item_due_date_clear))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.item_due_recurrence_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = dueRecurrenceFrequency == null,
                    onClick = { dueRecurrenceFrequency = null },
                    label = { Text(stringResource(R.string.recurrence_none)) }
                )
                ChecklistRecurrence.values().forEach { frequency ->
                    FilterChip(
                        selected = dueRecurrenceFrequency == frequency,
                        onClick = { dueRecurrenceFrequency = frequency },
                        enabled = dueAt != null,
                        label = {
                            Text(
                                when (frequency) {
                                    ChecklistRecurrence.DAILY -> stringResource(R.string.recurrence_daily)
                                    ChecklistRecurrence.WEEKLY -> stringResource(R.string.recurrence_weekly)
                                    ChecklistRecurrence.MONTHLY -> stringResource(R.string.recurrence_monthly)
                                }
                            )
                        }
                    )
                }
            }
            if (dueRecurrenceFrequency != null) {
                Text(
                    text = stringResource(R.string.item_due_recurrence_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (dueAt == null) {
                Text(
                    text = stringResource(R.string.item_due_recurrence_requires_date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Picture section
            Text(
                text = stringResource(R.string.label_attached_photo),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (imageUri.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val (uri, file) = ImageStorageHelper.createTempCameraUri(context)
                            pendingCameraFile = file
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_camera))
                    }

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.btn_gallery))
                    }
                }
            } else {
                val imageFile = File(imageUri!!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = stringResource(R.string.item_photo_desc),
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.photo_attached),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row {
                            TextButton(
                                onClick = {
                                    val (uri, file) = ImageStorageHelper.createTempCameraUri(context)
                                    pendingCameraFile = file
                                    cameraLauncher.launch(uri)
                                }
                            ) {
                                Text(stringResource(R.string.btn_retake))
                            }
                            TextButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text(stringResource(R.string.btn_gallery))
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            if (imageUri != initialItem?.imageUri) {
                                ImageStorageHelper.deleteImage(imageUri)
                            }
                            imageUri = null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.remove_photo_desc),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = ::requestDismiss) {
                    Text(
                        stringResource(if (initialItem == null) R.string.action_done else R.string.action_cancel),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { saveItemIfValid() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(if (initialItem == null) stringResource(R.string.btn_add_item) else stringResource(R.string.action_save))
                }
            }
        }
    }

    if (LocalInspectionMode.current) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            tonalElevation = 6.dp
        ) {
            sheetContent()
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = ::requestDismiss,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            sheetContent()
        }
    }

    if (showDiscardChangesDialog) {
        AlertDialog(
            onDismissRequest = {
                showDiscardChangesDialog = false
                coroutineScope.launch { sheetState.show() }
            },
            title = { Text(stringResource(R.string.dialog_title_discard_item_changes)) },
            text = { Text(stringResource(R.string.dialog_msg_discard_item_changes)) },
            confirmButton = {
                TextButton(onClick = ::discardEdit) {
                    Text(stringResource(R.string.action_discard))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardChangesDialog = false
                        coroutineScope.launch { sheetState.show() }
                    }
                ) {
                    Text(stringResource(R.string.action_keep_editing))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    colorPickerTag?.let { tag ->
        TagColorPickerDialog(
            tag = tag,
            selectedColor = tagColors[tagKey(tag)]?.colorArgb ?: tagColorFor(tag, tagColors),
            onDismiss = { colorPickerTag = null },
            onColorSelected = { color ->
                onTagColorChange(tag, color)
                colorPickerTag = null
            }
        )
    }
}

private fun isSupportedChecklistLink(value: String): Boolean {
    val uri = runCatching { java.net.URI(value.trim()) }.getOrNull() ?: return false
    return uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "New checklist item", showBackground = true)
@Composable
private fun EditItemBottomSheetPreview() {
    ChecklistTheme(themeMode = ThemeMode.LIGHT) {
        EditItemBottomSheet(
            sheetState = rememberModalBottomSheetState(
                skipPartiallyExpanded = true,
                confirmValueChange = { true }
            ),
            availableTags = listOf("Essentials", "Documents", "Clothing"),
            onDismiss = {},
            onConfirm = { _, _, _, _, _, _, _, _ -> }
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagColorPickerDialog(
    tag: String,
    selectedColor: Int,
    onDismiss: () -> Unit,
    onColorSelected: (Int) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_tag_color_title, tag)) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TagColorPaletteChromatic.forEach { colorArgb ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(colorArgb))
                            .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .clickable { onColorSelected(colorArgb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (colorArgb == selectedColor) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
