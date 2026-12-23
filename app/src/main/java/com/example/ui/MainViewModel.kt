package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SmartCalendarApp
import com.example.data.local.AppSettings
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.EventTemplate
import com.example.data.model.RecurrenceType
import com.example.data.model.ThemeMode
import com.example.reminder.ReminderScheduler
import com.example.util.ConflictResult
import com.example.util.EventInstance
import com.example.util.ExportBackupManager
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat
import com.example.util.PersianNlpParser
import com.example.util.ScheduleAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UndoOperation {
    data class Added(val eventId: Long) : UndoOperation
    data class Updated(val previous: CalendarEvent) : UndoOperation
    data class Deleted(val deletedEvents: List<CalendarEvent>) : UndoOperation
}

data class SnackbarMessage(
    val text: String,
    val undoLabel: String? = null,
    val undoOp: UndoOperation? = null
)

data class QuickAddSheetState(
    val visible: Boolean = false,
    val editingEventId: Long? = null,
    val rawText: String = "",
    val title: String = "",
    val epochDay: Long = JalaliCalendar.todayEpochDay(),
    val startMinute: Int = 10 * 60,
    val durationMinutes: Int = 60,
    val location: String = "",
    val notes: String = "",
    val category: EventCategory = EventCategory.PERSONAL,
    val priority: EventPriority = EventPriority.NORMAL,
    val recurrence: RecurrenceType = RecurrenceType.NONE,
    val reminderEnabled: Boolean = true,
    val hasExplicitDate: Boolean = false,
    val hasExplicitTime: Boolean = false,
    val conflict: ConflictResult = ConflictResult(emptyList(), emptyList())
)

enum class CalendarViewMode(val labelFa: String) {
    DAY("روز"),
    WEEK("هفته"),
    MONTH("ماه")
}

enum class FreeSlotRange(val labelFa: String) {
    TODAY("امروز"),
    TOMORROW("فردا"),
    THIS_WEEK("این هفته"),
    CUSTOM("بازه دلخواه")
}

enum class ExportRange(val labelFa: String) {
    TODAY("امروز"),
    THIS_WEEK("هفته جاری"),
    THIS_MONTH("ماه جاری"),
    CUSTOM("بازه دلخواه")
}

data class MainUiState(
    val allEvents: List<CalendarEvent> = emptyList(),
    val templates: List<EventTemplate> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val selectedDay: Long = JalaliCalendar.todayEpochDay(),
    val calendarMonthStart: Long = JalaliCalendar.today().let {
        JalaliCalendar.jalaliToEpochDay(it.year, it.month, 1)
    },
    val quickBarText: String = "",
    val quickAdd: QuickAddSheetState = QuickAddSheetState(),
    val showExportSheet: Boolean = false,
    val showTemplatesSheet: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SmartCalendarApp
    private val repository = app.repository

    private val _selectedDay = MutableStateFlow(JalaliCalendar.todayEpochDay())
    private val _calendarMonthStart = MutableStateFlow(
        JalaliCalendar.today().let { JalaliCalendar.jalaliToEpochDay(it.year, it.month, 1) }
    )
    private val _quickBarText = MutableStateFlow("")
    private val _quickAdd = MutableStateFlow(QuickAddSheetState())
    private val _showExportSheet = MutableStateFlow(false)
    private val _showTemplatesSheet = MutableStateFlow(false)

    private val _snackbarEvents = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<SnackbarMessage> = _snackbarEvents.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repository.events,
        repository.templates,
        repository.settings,
        _selectedDay,
        _calendarMonthStart,
        _quickBarText,
        _quickAdd,
        _showExportSheet,
        _showTemplatesSheet
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val events = values[0] as List<CalendarEvent>
        @Suppress("UNCHECKED_CAST")
        val templates = values[1] as List<EventTemplate>
        val settings = values[2] as AppSettings
        val selectedDay = values[3] as Long
        val monthStart = values[4] as Long
        val quickBar = values[5] as String
        val quickAdd = values[6] as QuickAddSheetState
        val showExport = values[7] as Boolean
        val showTemplates = values[8] as Boolean

        MainUiState(
            allEvents = events,
            templates = templates,
            settings = settings,
            selectedDay = selectedDay,
            calendarMonthStart = monthStart,
            quickBarText = quickBar,
            quickAdd = quickAdd,
            showExportSheet = showExport,
            showTemplatesSheet = showTemplates
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        // Keep alarms synchronized whenever events or global reminder settings change
        viewModelScope.launch {
            combine(repository.events, repository.settings) { events, settings ->
                events to settings
            }.collect { (events, settings) ->
                withContext(Dispatchers.Default) {
                    ReminderScheduler.scheduleAll(app, events, settings)
                }
            }
        }
    }

    fun selectDay(epochDay: Long) {
        _selectedDay.value = epochDay
        val j = JalaliCalendar.epochDayToJalali(epochDay)
        _calendarMonthStart.value = JalaliCalendar.jalaliToEpochDay(j.year, j.month, 1)
    }

    fun shiftCalendarMonth(delta: Int) {
        val current = JalaliCalendar.epochDayToJalali(_calendarMonthStart.value)
        val shifted = current.plusMonths(delta)
        _calendarMonthStart.value = JalaliCalendar.jalaliToEpochDay(shifted.year, shifted.month, 1)
    }

    fun updateQuickBarText(text: String) {
        _quickBarText.value = text
    }

    fun openQuickAddFromText(rawText: String, baseDay: Long = _selectedDay.value) {
        val text = rawText.trim()
        val draft = if (text.isNotEmpty()) {
            PersianNlpParser.parse(text, baseEpochDay = JalaliCalendar.todayEpochDay())
        } else null

        val state = if (draft != null) {
            QuickAddSheetState(
                visible = true,
                rawText = text,
                title = draft.title,
                epochDay = draft.epochDay,
                startMinute = draft.startMinute,
                durationMinutes = draft.durationMinutes,
                location = draft.location,
                category = draft.category,
                priority = draft.priority,
                recurrence = draft.recurrence,
                reminderEnabled = uiState.value.settings.globalReminderEnabled,
                hasExplicitDate = draft.hasExplicitDate,
                hasExplicitTime = draft.hasExplicitTime
            )
        } else {
            val defaultHour = ((JalaliCalendar.nowMinuteOfDay() + 59) / 60).coerceIn(8, 21)
            QuickAddSheetState(
                visible = true,
                rawText = "",
                title = "",
                epochDay = baseDay,
                startMinute = defaultHour * 60,
                durationMinutes = 60,
                reminderEnabled = uiState.value.settings.globalReminderEnabled
            )
        }
        _quickAdd.value = withConflictCheck(state)
        _quickBarText.value = ""
    }

    fun openQuickAddPrefilled(epochDay: Long, startMinute: Int, durationMinutes: Int) {
        val state = QuickAddSheetState(
            visible = true,
            epochDay = epochDay,
            startMinute = startMinute,
            durationMinutes = durationMinutes.coerceIn(15, 720),
            reminderEnabled = uiState.value.settings.globalReminderEnabled,
            hasExplicitDate = true,
            hasExplicitTime = true
        )
        _quickAdd.value = withConflictCheck(state)
    }

    fun openEditEvent(event: CalendarEvent) {
        val state = QuickAddSheetState(
            visible = true,
            editingEventId = event.id,
            rawText = event.title,
            title = event.title,
            epochDay = event.epochDay,
            startMinute = event.startMinute,
            durationMinutes = event.durationMinutes,
            location = event.location,
            notes = event.notes,
            category = event.category,
            priority = event.priority,
            recurrence = event.recurrence,
            reminderEnabled = event.reminderEnabled,
            hasExplicitDate = true,
            hasExplicitTime = true
        )
        _quickAdd.value = withConflictCheck(state)
    }

    fun closeQuickAdd() {
        _quickAdd.value = QuickAddSheetState(visible = false)
    }

    fun updateQuickAddRawText(text: String) {
        val current = _quickAdd.value
        if (current.editingEventId != null) {
            _quickAdd.value = current.copy(rawText = text, title = text)
            return
        }
        if (text.isBlank()) {
            _quickAdd.value = withConflictCheck(current.copy(rawText = "", title = ""))
            return
        }
        val parsed = PersianNlpParser.parse(text, baseEpochDay = JalaliCalendar.todayEpochDay())
        _quickAdd.value = withConflictCheck(
            current.copy(
                rawText = text,
                title = parsed.title,
                epochDay = if (parsed.hasExplicitDate) parsed.epochDay else current.epochDay,
                startMinute = if (parsed.hasExplicitTime) parsed.startMinute else current.startMinute,
                durationMinutes = if (parsed.hasExplicitDuration) parsed.durationMinutes else current.durationMinutes,
                location = if (parsed.hasExplicitLocation) parsed.location else current.location,
                category = parsed.category,
                priority = parsed.priority,
                recurrence = parsed.recurrence,
                hasExplicitDate = parsed.hasExplicitDate,
                hasExplicitTime = parsed.hasExplicitTime
            )
        )
    }

    fun applyTemplate(template: EventTemplate) {
        val current = _quickAdd.value
        val targetDay = _selectedDay.value
        _quickAdd.value = withConflictCheck(
            current.copy(
                rawText = template.sampleText.ifBlank { template.name },
                title = template.name,
                epochDay = targetDay,
                startMinute = template.defaultHour * 60 + template.defaultMinute,
                durationMinutes = template.durationMinutes,
                location = template.location,
                category = template.category,
                recurrence = template.recurrence
            )
        )
    }

    fun updateQuickAddFields(transform: (QuickAddSheetState) -> QuickAddSheetState) {
        _quickAdd.value = withConflictCheck(transform(_quickAdd.value))
    }

    private fun withConflictCheck(state: QuickAddSheetState): QuickAddSheetState {
        val settings = uiState.value.settings
        val conflict = ScheduleAnalyzer.detectConflicts(
            events = uiState.value.allEvents,
            epochDay = state.epochDay,
            startMinute = state.startMinute,
            durationMinutes = state.durationMinutes,
            excludeEventId = state.editingEventId ?: -1L,
            workStartMinute = settings.workStartMinute,
            workEndMinute = settings.workEndMinute
        )
        return state.copy(conflict = conflict)
    }

    fun saveQuickAdd() {
        val q = _quickAdd.value
        val cleanTitle = q.title.trim().ifBlank { q.rawText.trim() }.ifBlank { "رویداد جدید" }
        val editingId = q.editingEventId

        viewModelScope.launch {
            if (editingId == null) {
                val newEvent = CalendarEvent(
                    title = cleanTitle,
                    epochDay = q.epochDay,
                    startMinute = q.startMinute,
                    durationMinutes = q.durationMinutes,
                    location = q.location.trim(),
                    notes = q.notes.trim(),
                    category = q.category,
                    priority = q.priority,
                    recurrence = q.recurrence,
                    reminderEnabled = q.reminderEnabled
                )
                val insertedId = repository.insertEvent(newEvent)
                _selectedDay.value = q.epochDay
                closeQuickAdd()
                _snackbarEvents.emit(
                    SnackbarMessage(
                        text = "رویداد «$cleanTitle» ثبت شد",
                        undoLabel = "بازگردانی",
                        undoOp = UndoOperation.Added(insertedId)
                    )
                )
            } else {
                val previous = uiState.value.allEvents.firstOrNull { it.id == editingId }
                val updated = CalendarEvent(
                    id = editingId,
                    title = cleanTitle,
                    epochDay = q.epochDay,
                    startMinute = q.startMinute,
                    durationMinutes = q.durationMinutes,
                    location = q.location.trim(),
                    notes = q.notes.trim(),
                    category = q.category,
                    priority = q.priority,
                    recurrence = q.recurrence,
                    reminderEnabled = q.reminderEnabled,
                    createdAt = previous?.createdAt ?: System.currentTimeMillis()
                )
                repository.updateEvent(updated)
                closeQuickAdd()
                _snackbarEvents.emit(
                    SnackbarMessage(
                        text = "رویداد «$cleanTitle» ویرایش شد",
                        undoLabel = if (previous != null) "بازگردانی" else null,
                        undoOp = previous?.let { UndoOperation.Updated(it) }
                    )
                )
            }
        }
    }

    fun deleteEvent(event: CalendarEvent) {
        viewModelScope.launch {
            repository.deleteEvent(event)
            ReminderScheduler.cancel(app, event.id)
            _snackbarEvents.emit(
                SnackbarMessage(
                    text = "رویداد «${event.title}» حذف شد",
                    undoLabel = "بازگردانی",
                    undoOp = UndoOperation.Deleted(listOf(event))
                )
            )
        }
    }

    fun deleteEvents(events: List<CalendarEvent>) {
        if (events.isEmpty()) return
        viewModelScope.launch {
            repository.deleteEventsByIds(events.map { it.id })
            events.forEach { ReminderScheduler.cancel(app, it.id) }
            _snackbarEvents.emit(
                SnackbarMessage(
                    text = "${PersianFormat.digits(events.size)} رویداد حذف شد",
                    undoLabel = "بازگردانی",
                    undoOp = UndoOperation.Deleted(events)
                )
            )
        }
    }

    fun undo(op: UndoOperation) {
        viewModelScope.launch {
            when (op) {
                is UndoOperation.Added -> {
                    repository.deleteEventsByIds(listOf(op.eventId))
                    ReminderScheduler.cancel(app, op.eventId)
                }
                is UndoOperation.Updated -> {
                    repository.updateEvent(op.previous)
                }
                is UndoOperation.Deleted -> {
                    repository.insertEvents(op.deletedEvents)
                }
            }
            _snackbarEvents.emit(SnackbarMessage("آخرین تغییر بازگردانی شد"))
        }
    }

    fun duplicateEvent(event: CalendarEvent) {
        viewModelScope.launch {
            val copy = event.copy(id = 0, createdAt = System.currentTimeMillis())
            val newId = repository.insertEvent(copy)
            _snackbarEvents.emit(
                SnackbarMessage(
                    text = "یک نسخه از «${event.title}» ایجاد شد",
                    undoLabel = "بازگردانی",
                    undoOp = UndoOperation.Added(newId)
                )
            )
        }
    }

    // Templates management
    fun openTemplatesSheet(show: Boolean) {
        _showTemplatesSheet.value = show
    }

    fun saveTemplate(template: EventTemplate) {
        viewModelScope.launch {
            if (template.id == 0L) repository.insertTemplate(template)
            else repository.updateTemplate(template)
            _snackbarEvents.emit(SnackbarMessage("قالب «${template.name}» ذخیره شد"))
        }
    }

    fun deleteTemplate(template: EventTemplate) {
        viewModelScope.launch {
            repository.deleteTemplate(template)
            _snackbarEvents.emit(SnackbarMessage("قالب «${template.name}» حذف شد"))
        }
    }

    // Export sheet
    fun openExportSheet(show: Boolean) {
        _showExportSheet.value = show
    }

    fun eventsForExport(range: ExportRange, customStart: Long, customEnd: Long): Pair<String, List<EventInstance>> {
        val today = JalaliCalendar.todayEpochDay()
        val (start, end, label) = when (range) {
            ExportRange.TODAY -> Triple(today, today, "برنامه امروز (${JalaliCalendar.today().formatShort()})")
            ExportRange.THIS_WEEK -> {
                val weekStart = JalaliCalendar.startOfPersianWeek(today)
                Triple(weekStart, weekStart + 6, "برنامه هفته جاری")
            }
            ExportRange.THIS_MONTH -> {
                val j = JalaliCalendar.today()
                val mStart = JalaliCalendar.jalaliToEpochDay(j.year, j.month, 1)
                val mEnd = mStart + JalaliCalendar.monthLength(j.year, j.month) - 1
                Triple(mStart, mEnd, "برنامه ${j.monthName()} ${PersianFormat.digits(j.year)}")
            }
            ExportRange.CUSTOM -> {
                val s = minOf(customStart, customEnd)
                val e = maxOf(customStart, customEnd)
                Triple(
                    s, e,
                    "گزارش ${JalaliCalendar.epochDayToJalali(s).formatShort()} تا ${JalaliCalendar.epochDayToJalali(e).formatShort()}"
                )
            }
        }
        return label to ScheduleAnalyzer.eventsInRange(uiState.value.allEvents, start, end)
    }

    fun exportCsvToUri(uri: Uri, instances: List<EventInstance>) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val bytes = ExportBackupManager.buildCsvBytes(instances)
                    ExportBackupManager.writeBytesToUri(app, uri, bytes)
                }
            }.onSuccess {
                _snackbarEvents.emit(SnackbarMessage("فایل CSV / Excel با موفقیت ذخیره شد"))
            }.onFailure {
                _snackbarEvents.emit(SnackbarMessage("خطا در ذخیره فایل CSV"))
            }
        }
    }

    fun exportPdfToUri(uri: Uri, title: String, instances: List<EventInstance>) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { os ->
                        ExportBackupManager.writePdf(app, os, title, instances)
                    }
                }
            }.onSuccess {
                _snackbarEvents.emit(SnackbarMessage("فایل PDF با موفقیت ذخیره شد"))
            }.onFailure {
                _snackbarEvents.emit(SnackbarMessage("خطا در ساخت فایل PDF"))
            }
        }
    }

    fun notifyMessage(text: String) {
        viewModelScope.launch {
            _snackbarEvents.emit(SnackbarMessage(text))
        }
    }

    // Backup & Restore
    fun backupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val events = repository.getAllEventsSnapshot()
                    val templates = repository.getAllTemplatesSnapshot()
                    val json = ExportBackupManager.buildBackupJson(events, templates)
                    ExportBackupManager.writeBytesToUri(app, uri, json.toByteArray(Charsets.UTF_8))
                    repository.setLastBackupTimestamp(System.currentTimeMillis())
                }
            }.onSuccess {
                _snackbarEvents.emit(SnackbarMessage("فایل پشتیبان با موفقیت ذخیره شد"))
            }.onFailure {
                _snackbarEvents.emit(SnackbarMessage("خطا در ذخیره فایل پشتیبان"))
            }
        }
    }

    fun restoreFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val text = ExportBackupManager.readTextFromUri(app, uri)
                    val (events, templates) = ExportBackupManager.parseBackupJson(text)
                    repository.replaceAllData(events, templates)
                    events.size
                }
            }.onSuccess { count ->
                _snackbarEvents.emit(
                    SnackbarMessage("بازیابی انجام شد (${PersianFormat.digits(count)} رویداد)")
                )
            }.onFailure {
                _snackbarEvents.emit(SnackbarMessage("فایل پشتیبان نامعتبر است"))
            }
        }
    }

    // Settings
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun toggleQuickTheme(currentlyDark: Boolean) {
        setThemeMode(if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK)
    }

    fun setGlobalReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setGlobalReminderEnabled(enabled) }
    }

    fun setGlobalReminderOffset(minutes: Int) {
        viewModelScope.launch { repository.setGlobalReminderOffsetMinutes(minutes) }
    }

    fun setWorkHours(startMinute: Int, endMinute: Int) {
        viewModelScope.launch {
            if (endMinute > startMinute + 60) {
                repository.setWorkHours(startMinute, endMinute)
            }
        }
    }
}
