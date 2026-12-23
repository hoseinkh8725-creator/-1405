package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.FreeSlotRange
import com.example.ui.MainUiState
import com.example.ui.components.JalaliDatePickerDialog
import com.example.ui.theme.SmartCalendarThemeExtras
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.example.util.ScheduleAnalyzer

@Composable
fun FreeSlotsScreen(
    uiState: MainUiState,
    onReserveSlot: (epochDay: Long, startMinute: Int, durationMinutes: Int) -> Unit,
    onUpdateWorkHours: (startMinute: Int, endMinute: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = SmartCalendarThemeExtras.colors
    val today = remember { JalaliCalendar.todayEpochDay() }
    var selectedRange by remember { mutableStateOf(FreeSlotRange.TOMORROW) }
    var minDuration by remember { mutableIntStateOf(60) }
    var customStart by remember { mutableLongStateOf(today) }
    var customEnd by remember { mutableLongStateOf(today + 3) }
    var showPickStart by remember { mutableStateOf(false) }
    var showPickEnd by remember { mutableStateOf(false) }

    val (rangeStart, rangeEnd) = when (selectedRange) {
        FreeSlotRange.TODAY -> today to today
        FreeSlotRange.TOMORROW -> (today + 1) to (today + 1)
        FreeSlotRange.THIS_WEEK -> today to (today + 6)
        FreeSlotRange.CUSTOM -> minOf(customStart, customEnd) to maxOf(customStart, customEnd)
    }

    val freeSlots = remember(
        uiState.allEvents,
        rangeStart,
        rangeEnd,
        minDuration,
        uiState.settings.workStartMinute,
        uiState.settings.workEndMinute
    ) {
        ScheduleAnalyzer.findFreeSlotsInRange(
            events = uiState.allEvents,
            startDay = rangeStart,
            endDay = rangeEnd,
            minDurationMinutes = minDuration,
            workStartMinute = uiState.settings.workStartMinute,
            workEndMinute = uiState.settings.workEndMinute
        )
    }

    val durations = listOf(30, 60, 120, 180)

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
                            text = "زمان‌های آزاد",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "یافتن هوشمند بازه‌های خالی برنامه",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(semantic.successContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EventAvailable,
                            contentDescription = null,
                            tint = semantic.onSuccessContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Filter card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "بازه زمانی",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(FreeSlotRange.entries) { range ->
                                    FilterChip(
                                        selected = selectedRange == range,
                                        onClick = { selectedRange = range },
                                        label = { Text(range.labelFa) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                            if (selectedRange == FreeSlotRange.CUSTOM) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(onClick = { showPickStart = true }) {
                                        Text("از: ${JalaliCalendar.epochDayToJalali(customStart).formatShort()}")
                                    }
                                    TextButton(onClick = { showPickEnd = true }) {
                                        Text("تا: ${JalaliCalendar.epochDayToJalali(customEnd).formatShort()}")
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "حداقل مدت زمان مورد نیاز",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(durations) { dur ->
                                    FilterChip(
                                        selected = minDuration == dur,
                                        onClick = { minDuration = dur },
                                        label = { Text(PersianFormat.duration(dur)) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "محدوده ساعات مجاز",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${PersianFormat.time(uiState.settings.workStartMinute)} تا ${PersianFormat.time(uiState.settings.workEndMinute)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Results heading
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "بازه‌های پیشنهادی",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${PersianFormat.digits(freeSlots.size)} بازه یافت شد",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (freeSlots.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "در این بازه زمان خالی به مدت حداقل ${PersianFormat.duration(minDuration)} پیدا نشد.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(freeSlots) { slot ->
                    val j = JalaliCalendar.epochDayToJalali(slot.epochDay)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(semantic.success)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${PersianFormat.time(slot.startMinute)} تا ${PersianFormat.time(slot.endMinute)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${j.formatHeader()} • ${PersianFormat.duration(slot.durationMinutes)} آزاد",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = semantic.successContainer,
                                onClick = {
                                    onReserveSlot(
                                        slot.epochDay,
                                        slot.startMinute,
                                        minOf(minDuration, slot.durationMinutes)
                                    )
                                },
                                modifier = Modifier.testTag("reserve_slot_${slot.epochDay}_${slot.startMinute}")
                            ) {
                                Text(
                                    text = "+ رزرو",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = semantic.onSuccessContainer,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPickStart) {
        JalaliDatePickerDialog(
            initialEpochDay = customStart,
            title = "تاریخ شروع بازه",
            onSelect = { customStart = it; showPickStart = false },
            onDismiss = { showPickStart = false }
        )
    }
    if (showPickEnd) {
        JalaliDatePickerDialog(
            initialEpochDay = customEnd,
            title = "تاریخ پایان بازه",
            onSelect = { customEnd = it; showPickEnd = false },
            onDismiss = { showPickEnd = false }
        )
    }
}
