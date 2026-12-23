package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.ui.CalendarViewMode
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EventCard
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.example.util.ScheduleAnalyzer

@Composable
fun CalendarScreen(
    uiState: MainUiState,
    autoFocusSearch: Boolean = false,
    onSelectDay: (Long) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onOpenExport: () -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDuplicateEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    onDeleteEvents: (List<CalendarEvent>) -> Unit,
    modifier: Modifier = Modifier
) {
    var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
    var searchQuery by remember { mutableStateOf("") }
    var showSearch by remember(autoFocusSearch) { mutableStateOf(autoFocusSearch) }
    var selectedCategory by remember { mutableStateOf<EventCategory?>(null) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var singlePendingDelete by remember { mutableStateOf<CalendarEvent?>(null) }
    var showBulkDeleteDialog by remember { mutableStateOf(false) }

    val monthJalali = remember(uiState.calendarMonthStart) {
        JalaliCalendar.epochDayToJalali(uiState.calendarMonthStart)
    }
    val selectedJalali = remember(uiState.selectedDay) {
        JalaliCalendar.epochDayToJalali(uiState.selectedDay)
    }
    val todayDay = remember { JalaliCalendar.todayEpochDay() }

    val filteredEvents = remember(uiState.allEvents, selectedCategory, searchQuery) {
        val normQuery = PersianFormat.normalizeDigits(searchQuery.trim()).lowercase()
        uiState.allEvents.filter { ev ->
            val catMatch = selectedCategory == null || ev.category == selectedCategory
            val textMatch = normQuery.isEmpty() ||
                PersianFormat.normalizeDigits(ev.title).lowercase().contains(normQuery) ||
                PersianFormat.normalizeDigits(ev.location).lowercase().contains(normQuery) ||
                ev.category.titleFa.contains(normQuery)
            catMatch && textMatch
        }
    }

    val visibleInstances = remember(filteredEvents, viewMode, uiState.selectedDay, searchQuery) {
        if (searchQuery.isNotBlank()) {
            val baseStart = uiState.selectedDay - 30
            val baseEnd = uiState.selectedDay + 60
            ScheduleAnalyzer.eventsInRange(filteredEvents, baseStart, baseEnd)
        } else {
            when (viewMode) {
                CalendarViewMode.DAY, CalendarViewMode.MONTH ->
                    ScheduleAnalyzer.eventsOnDay(filteredEvents, uiState.selectedDay)
                CalendarViewMode.WEEK -> {
                    val weekStart = JalaliCalendar.startOfPersianWeek(uiState.selectedDay)
                    ScheduleAnalyzer.eventsInRange(filteredEvents, weekStart, weekStart + 6)
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${monthJalali.monthName()} ${PersianFormat.digits(monthJalali.year)}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "تقویم شمسی و مدیریت رویدادها",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                            IconButton(
                                onClick = { showSearch = !showSearch },
                                modifier = Modifier.testTag("calendar_search_toggle")
                            ) {
                                Icon(
                                    imageVector = if (showSearch) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = "جستجو",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                            IconButton(
                                onClick = onOpenExport,
                                modifier = Modifier.testTag("calendar_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TableChart,
                                    contentDescription = "خروجی جدولی و گزارش",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (multiSelectMode) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            IconButton(
                                onClick = {
                                    multiSelectMode = !multiSelectMode
                                    if (!multiSelectMode) selectedIds = emptySet()
                                },
                                modifier = Modifier.testTag("calendar_multiselect_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = "انتخاب گروهی",
                                    tint = if (multiSelectMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Search input
            item {
                AnimatedVisibility(visible = showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("جستجو در عنوان، مکان یا دسته...") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "پاک کردن")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calendar_search_input")
                    )
                }
            }

            // Segmented control: روز | هفته | ماه
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        CalendarViewMode.entries.forEach { mode ->
                            val isActive = mode == viewMode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) MaterialTheme.colorScheme.surface else Color.Transparent,
                                border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                                onClick = { viewMode = mode },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("calendar_mode_${mode.name}")
                            ) {
                                Text(
                                    text = mode.labelFa,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isActive) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Category filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("همه") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(EventCategory.entries) { cat ->
                        val isSel = selectedCategory == cat
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedCategory = if (isSel) null else cat },
                            label = { Text(cat.titleFa) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSel) MaterialTheme.colorScheme.onPrimary else Color(cat.colorHex)
                                        )
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Monthly Jalali Calendar Grid
            if (viewMode == CalendarViewMode.MONTH && searchQuery.isBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { onShiftMonth(-1) }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "ماه قبل")
                                }
                                TextButton(onClick = { onSelectDay(todayDay) }) {
                                    Text("رفتن به امروز")
                                }
                                IconButton(onClick = { onShiftMonth(1) }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "ماه بعد")
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                JalaliCalendar.WEEKDAY_SHORT.forEachIndexed { idx, s ->
                                    Text(
                                        text = s,
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (idx == 6) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            val startOffset = JalaliCalendar.persianDayOfWeek(uiState.calendarMonthStart)
                            val daysInMonth = JalaliCalendar.monthLength(monthJalali.year, monthJalali.month)
                            val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                for (week in 0 until totalCells / 7) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        for (dow in 0..6) {
                                            val cellIdx = week * 7 + dow
                                            val dayNum = cellIdx - startOffset + 1
                                            if (dayNum in 1..daysInMonth) {
                                                val cellEpoch = uiState.calendarMonthStart + (dayNum - 1)
                                                val isSel = cellEpoch == uiState.selectedDay
                                                val isToday = cellEpoch == todayDay
                                                val dayEvents = ScheduleAnalyzer.eventsOnDay(filteredEvents, cellEpoch)

                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            when {
                                                                isSel -> MaterialTheme.colorScheme.primary
                                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                                else -> Color.Transparent
                                                            }
                                                        )
                                                        .clickable { onSelectDay(cellEpoch) },
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    Text(
                                                        text = PersianFormat.digits(dayNum),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = when {
                                                            isSel -> MaterialTheme.colorScheme.onPrimary
                                                            dow == 6 -> MaterialTheme.colorScheme.error
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                    if (dayEvents.isNotEmpty()) {
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            dayEvents.take(3).forEach { ev ->
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(if (dayEvents.size == 1) 14.dp else 5.dp)
                                                                        .height(4.dp)
                                                                        .clip(RoundedCornerShape(999.dp))
                                                                        .background(
                                                                            if (isSel) {
                                                                                MaterialTheme.colorScheme.onPrimary
                                                                            } else {
                                                                                Color(ev.event.category.colorHex)
                                                                            }
                                                                        )
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // List header & Bulk delete bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sectionTitle = when {
                        searchQuery.isNotBlank() -> "نتایج جستجو (${PersianFormat.digits(visibleInstances.size)})"
                        viewMode == CalendarViewMode.WEEK -> "برنامه هفته (${PersianFormat.digits(visibleInstances.size)})"
                        else -> "برنامه ${selectedJalali.formatHeader()}"
                    }
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (multiSelectMode && selectedIds.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            onClick = { showBulkDeleteDialog = true },
                            modifier = Modifier.testTag("bulk_delete_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "حذف ${PersianFormat.digits(selectedIds.size)} مورد",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            if (visibleInstances.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "رویدادی مطابق فیلتر انتخابی یافت نشد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp)
                        )
                    }
                }
            } else {
                var lastDay = Long.MIN_VALUE
                visibleInstances.forEach { inst ->
                    if ((viewMode == CalendarViewMode.WEEK || searchQuery.isNotBlank()) && inst.epochDay != lastDay) {
                        lastDay = inst.epochDay
                        item(key = "header_${inst.epochDay}") {
                            Text(
                                text = JalaliCalendar.epochDayToJalali(inst.epochDay).formatFull(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                    item(key = "cal_ev_${inst.event.id}_${inst.epochDay}") {
                        EventCard(
                            event = inst.event,
                            globalReminderEnabled = uiState.settings.globalReminderEnabled,
                            multiSelectMode = multiSelectMode,
                            selected = inst.event.id in selectedIds,
                            onToggleSelect = {
                                selectedIds = if (inst.event.id in selectedIds) {
                                    selectedIds - inst.event.id
                                } else {
                                    selectedIds + inst.event.id
                                }
                            },
                            onEdit = { onEditEvent(inst.event) },
                            onDuplicate = { onDuplicateEvent(inst.event) },
                            onDeleteRequest = { singlePendingDelete = inst.event }
                        )
                    }
                }
            }
        }
    }

    singlePendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف رویداد",
            message = "آیا از حذف «${target.title}» مطمئن هستید؟",
            onConfirm = {
                onDeleteEvent(target)
                singlePendingDelete = null
            },
            onDismiss = { singlePendingDelete = null }
        )
    }

    if (showBulkDeleteDialog) {
        val toDelete = uiState.allEvents.filter { it.id in selectedIds }
        ConfirmDeleteDialog(
            title = "حذف گروهی رویدادها",
            message = "آیا از حذف ${PersianFormat.digits(toDelete.size)} رویداد انتخاب‌شده مطمئن هستید؟",
            onConfirm = {
                onDeleteEvents(toDelete)
                selectedIds = emptySet()
                multiSelectMode = false
                showBulkDeleteDialog = false
            },
            onDismiss = { showBulkDeleteDialog = false }
        )
    }
}
