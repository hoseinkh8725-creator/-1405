package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.EventTemplate
import com.example.data.model.RecurrenceType
import com.example.ui.QuickAddSheetState
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.components.TimeAndDurationDialog
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NlpQuickAddSheet(
    state: QuickAddSheetState,
    templates: List<EventTemplate>,
    onRawTextChange: (String) -> Unit,
    onApplyTemplate: (EventTemplate) -> Unit,
    onUpdateFields: ((QuickAddSheetState) -> QuickAddSheetState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showRecurrenceDialog by remember { mutableStateOf(false) }
    var showPriorityDialog by remember { mutableStateOf(false) }
    var showTitleDialog by remember { mutableStateOf(false) }

    val jalaliDate = remember(state.epochDay) { JalaliCalendar.epochDayToJalali(state.epochDay) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (state.editingEventId == null) "ثبت هوشمند رویداد" else "ویرایش رویداد",
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("nlp_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن پنل", modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Stage 1: NLP natural language input
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (state.editingEventId == null) {
                        "رویداد خود را به زبان ساده فارسی بنویسید"
                    } else {
                        "عنوان رویداد"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = state.rawText,
                    onValueChange = onRawTextChange,
                    placeholder = {
                        Text("مثلاً: فردا ساعت ۵ عصر با آقای رضایی به مدت یک ساعت و نیم در دفتر مرکزی")
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nlp_textarea")
                )

                // Templates row
                if (state.editingEventId == null && templates.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            Text(
                                text = "قالب‌ها:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(templates) { tpl ->
                            AssistChip(
                                onClick = { onApplyTemplate(tpl) },
                                label = { Text(tpl.name) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(tpl.category.colorHex))
                                    )
                                },
                                modifier = Modifier.testTag("template_chip_${tpl.id}")
                            )
                        }
                    }
                }
            }

            // Stage 2: Structured editable preview card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "اطلاعات استخراج‌شده (برای ویرایش لمس کنید)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "تحلیل خودکار",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (state.title.isNotBlank() && state.editingEventId == null) {
                        AssistChip(
                            onClick = { showTitleDialog = true },
                            label = { Text("عنوان: ${state.title}") }
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { showDatePicker = true },
                            label = { Text(jalaliDate.formatHeader()) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("nlp_date_chip")
                        )

                        AssistChip(
                            onClick = { showTimePicker = true },
                            label = {
                                Text("${PersianFormat.timeRange(state.startMinute, state.durationMinutes)} (${PersianFormat.duration(state.durationMinutes)})")
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("nlp_time_chip")
                        )

                        AssistChip(
                            onClick = { showLocationDialog = true },
                            label = { Text(state.location.ifBlank { "افزودن مکان" }) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("nlp_location_chip")
                        )

                        AssistChip(
                            onClick = { showCategoryDialog = true },
                            label = { Text("دسته: ${state.category.titleFa}") },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(state.category.colorHex))
                                )
                            },
                            modifier = Modifier.testTag("nlp_category_chip")
                        )

                        AssistChip(
                            onClick = { showRecurrenceDialog = true },
                            label = { Text(state.recurrence.titleFa) },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Repeat,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("nlp_recurrence_chip")
                        )

                        AssistChip(
                            onClick = { showPriorityDialog = true },
                            label = { Text("اولویت: ${state.priority.titleFa}") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.Flag,
                                    contentDescription = null,
                                    tint = if (state.priority == EventPriority.URGENT) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )

                        FilterChip(
                            selected = state.reminderEnabled,
                            onClick = { onUpdateFields { it.copy(reminderEnabled = !it.reminderEnabled) } },
                            label = { Text(if (state.reminderEnabled) "یادآوری فعال" else "بدون یادآوری") },
                            leadingIcon = {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Stage 3: Conflict Alert Banner + Instant Free Slot Suggestions
            AnimatedVisibility(visible = state.conflict.hasConflict) {
                val firstConflict = state.conflict.conflictingEvents.firstOrNull()
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("conflict_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "هشدار تداخل",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            val conflictDesc = if (firstConflict != null) {
                                "این زمان با رویداد «${firstConflict.event.title} - ${PersianFormat.timeRange(firstConflict.startMinute, firstConflict.durationMinutes)}» هم‌پوشانی دارد."
                            } else {
                                "این زمان با رویداد دیگری هم‌پوشانی دارد."
                            }
                            Text(
                                text = conflictDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }

                        if (state.conflict.suggestedSlots.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "پیشنهاد زمان آزاد:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                                state.conflict.suggestedSlots.forEachIndexed { idx, slot ->
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                        onClick = {
                                            onUpdateFields {
                                                it.copy(
                                                    startMinute = slot.startMinute,
                                                    durationMinutes = slot.durationMinutes
                                                )
                                            }
                                        },
                                        modifier = Modifier.testTag("conflict_suggestion_$idx")
                                    ) {
                                        Text(
                                            text = "${PersianFormat.time(slot.startMinute)} تا ${PersianFormat.time(slot.endMinute)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Confirm & Save button
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nlp_save_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = if (state.editingEventId == null) "  تایید و ثبت رویداد" else "  ذخیره تغییرات",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
    }

    if (showDatePicker) {
        JalaliDatePickerDialog(
            initialEpochDay = state.epochDay,
            onSelect = { day ->
                onUpdateFields { it.copy(epochDay = day, hasExplicitDate = true) }
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }

    if (showTimePicker) {
        TimeAndDurationDialog(
            initialStartMinute = state.startMinute,
            initialDurationMinutes = state.durationMinutes,
            onConfirm = { startMin, durMin ->
                onUpdateFields {
                    it.copy(startMinute = startMin, durationMinutes = durMin, hasExplicitTime = true)
                }
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false }
        )
    }

    if (showTitleDialog) {
        TextEditDialog(
            title = "ویرایش عنوان رویداد",
            initialValue = state.title,
            placeholder = "عنوان رویداد",
            onConfirm = { value ->
                onUpdateFields { it.copy(title = value) }
                showTitleDialog = false
            },
            onDismiss = { showTitleDialog = false }
        )
    }

    if (showLocationDialog) {
        TextEditDialog(
            title = "مکان رویداد",
            initialValue = state.location,
            placeholder = "مثلاً دفتر مرکزی یا آنلاین",
            onConfirm = { value ->
                onUpdateFields { it.copy(location = value) }
                showLocationDialog = false
            },
            onDismiss = { showLocationDialog = false }
        )
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("انتخاب دسته‌بندی") },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EventCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.category == cat,
                            onClick = {
                                onUpdateFields { it.copy(category = cat) }
                                showCategoryDialog = false
                            },
                            label = { Text(cat.titleFa) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex))
                                )
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) { Text("بستن") }
            }
        )
    }

    if (showRecurrenceDialog) {
        AlertDialog(
            onDismissRequest = { showRecurrenceDialog = false },
            title = { Text("الگوی تکرار رویداد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RecurrenceType.entries.forEach { rec ->
                        FilterChip(
                            selected = state.recurrence == rec,
                            onClick = {
                                onUpdateFields { it.copy(recurrence = rec) }
                                showRecurrenceDialog = false
                            },
                            label = { Text(rec.titleFa) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecurrenceDialog = false }) { Text("بستن") }
            }
        )
    }

    if (showPriorityDialog) {
        AlertDialog(
            onDismissRequest = { showPriorityDialog = false },
            title = { Text("اولویت رویداد") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EventPriority.entries.forEach { pr ->
                        FilterChip(
                            selected = state.priority == pr,
                            onClick = {
                                onUpdateFields { it.copy(priority = pr) }
                                showPriorityDialog = false
                            },
                            label = { Text(pr.titleFa) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPriorityDialog = false }) { Text("بستن") }
            }
        )
    }
}

@Composable
private fun TextEditDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { Button(onClick = { onConfirm(value) }) { Text("تایید") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
