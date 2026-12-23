package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CalendarEvent
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EventCard
import com.example.ui.components.FreeGapDivider
import com.example.ui.theme.SmartCalendarThemeExtras
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.example.util.ScheduleAnalyzer

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onSelectDay: (Long) -> Unit,
    onQuickBarTextChange: (String) -> Unit,
    onSubmitQuickNlp: (String) -> Unit,
    onOpenQuickAddPrefilled: (Long, Int, Int) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onDuplicateEvent: (CalendarEvent) -> Unit,
    onDeleteEvent: (CalendarEvent) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onNavigateToCalendarSearch: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = SmartCalendarThemeExtras.colors.isDark
    val selectedJalali = remember(uiState.selectedDay) {
        JalaliCalendar.epochDayToJalali(uiState.selectedDay)
    }
    val todayDay = remember { JalaliCalendar.todayEpochDay() }
    val weekStart = remember(uiState.selectedDay) {
        JalaliCalendar.startOfPersianWeek(uiState.selectedDay)
    }
    val dayInstances = remember(uiState.allEvents, uiState.selectedDay) {
        ScheduleAnalyzer.eventsOnDay(uiState.allEvents, uiState.selectedDay)
    }

    var eventPendingDelete by remember { mutableStateOf<CalendarEvent?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                onSubmitQuickNlp(spoken)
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
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = selectedJalali.formatHeader(),
                                style = MaterialTheme.typography.displayLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${PersianFormat.digits(dayInstances.size)} رویداد",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        val subLabel = when (uiState.selectedDay) {
                            todayDay -> "امروز • ${PersianFormat.digits(selectedJalali.year)}"
                            todayDay + 1 -> "فردا • ${PersianFormat.digits(selectedJalali.year)}"
                            todayDay - 1 -> "دیروز • ${PersianFormat.digits(selectedJalali.year)}"
                            else -> "سال ${PersianFormat.digits(selectedJalali.year)}"
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            IconButton(
                                onClick = { onToggleTheme(isDark) },
                                modifier = Modifier.testTag("home_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                    contentDescription = "تغییر حالت روشن و تاریک",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            IconButton(
                                onClick = onNavigateToCalendarSearch,
                                modifier = Modifier.testTag("home_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "جستجو در رویدادها",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Horizontal 7-day Week Strip
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (i in 0..6) {
                            val dayEpoch = weekStart + i
                            val j = JalaliCalendar.epochDayToJalali(dayEpoch)
                            val isSelected = dayEpoch == uiState.selectedDay
                            val isToday = dayEpoch == todayDay
                            val dayEvents = ScheduleAnalyzer.eventsOnDay(uiState.allEvents, dayEpoch)
                            val dotColor = dayEvents.firstOrNull()?.event?.category?.colorHex?.let { Color(it) }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.primaryContainer
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { onSelectDay(dayEpoch) }
                                    .padding(vertical = 8.dp)
                                    .testTag("week_day_$i"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = JalaliCalendar.WEEKDAY_SHORT[i],
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        i == 6 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Text(
                                    text = PersianFormat.digits(j.day),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        i == 6 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                dotColor == null -> Color.Transparent
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                else -> dotColor
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Quick NLP Input Bar
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (uiState.quickBarText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.quick_nlp_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = uiState.quickBarText,
                                onValueChange = onQuickBarTextChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = { onSubmitQuickNlp(uiState.quickBarText) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .testTag("quick_nlp_input")
                            )
                        }
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                    )
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "رویداد خود را بگویید...")
                                }
                                runCatching { speechLauncher.launch(intent) }
                                    .onFailure {
                                        onNotify("تشخیص گفتار روی این دستگاه در دسترس نیست")
                                    }
                            },
                            modifier = Modifier.testTag("quick_nlp_mic")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "ورود صوتی",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            IconButton(
                                onClick = { onSubmitQuickNlp(uiState.quickBarText) },
                                modifier = Modifier.testTag("quick_nlp_send")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "تحلیل و ثبت سریع",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Events timeline + Free gaps
            if (dayInstances.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 24.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.EventNote,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = "امروز برنامه آزادی دارید!",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "می‌توانید با زبان طبیعی فارسی مثل «فردا ساعت ۵ عصر جلسه در دفتر» به‌سرعت رویداد ثبت کنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { onSubmitQuickNlp("") },
                                modifier = Modifier.testTag("empty_state_add_button")
                            ) {
                                Text("ثبت اولین رویداد")
                            }
                        }
                    }
                }
            } else {
                var maxEndSoFar = dayInstances.first().endMinute
                dayInstances.forEachIndexed { idx, instance ->
                    if (idx > 0) {
                        val gapStart = maxEndSoFar
                        val gapEnd = instance.startMinute
                        if (gapEnd - gapStart > 30) {
                            item(key = "gap_${instance.event.id}_$gapStart") {
                                FreeGapDivider(
                                    startMinute = gapStart,
                                    endMinute = gapEnd,
                                    onClick = {
                                        onOpenQuickAddPrefilled(
                                            uiState.selectedDay,
                                            gapStart,
                                            (gapEnd - gapStart).coerceAtMost(90)
                                        )
                                    }
                                )
                            }
                        }
                        maxEndSoFar = maxOf(maxEndSoFar, instance.endMinute)
                    }

                    item(key = "event_${instance.event.id}_${instance.epochDay}") {
                        AnimatedVisibility(visible = true) {
                            EventCard(
                                event = instance.event,
                                globalReminderEnabled = uiState.settings.globalReminderEnabled,
                                onEdit = { onEditEvent(instance.event) },
                                onDuplicate = { onDuplicateEvent(instance.event) },
                                onDeleteRequest = { eventPendingDelete = instance.event }
                            )
                        }
                    }
                }
            }
        }
    }

    eventPendingDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف رویداد",
            message = "آیا از حذف «${target.title}» مطمئن هستید؟ پس از حذف امکان بازگردانی فوری وجود دارد.",
            onConfirm = {
                onDeleteEvent(target)
                eventPendingDelete = null
            },
            onDismiss = { eventPendingDelete = null }
        )
    }
}
