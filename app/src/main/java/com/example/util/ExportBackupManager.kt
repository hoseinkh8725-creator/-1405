package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CalendarEvent
import com.example.data.model.EventCategory
import com.example.data.model.EventPriority
import com.example.data.model.EventTemplate
import com.example.data.model.RecurrenceType
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

object ExportBackupManager {

    /** Clean RTL tabular text suitable for Eitaa, Bale, Telegram, WhatsApp */
    fun buildMessengerTable(title: String, instances: List<EventInstance>): String {
        if (instances.isEmpty()) {
            return "📅 $title\nهیچ رویدادی در این بازه ثبت نشده است."
        }
        return buildString {
            appendLine("📅 $title")
            appendLine("━━━━━━━━━━━━━━━━━━━━")
            appendLine("تاریخ | ساعت | عنوان | دسته | مکان")
            appendLine("────────────────────")
            for (inst in instances) {
                val date = JalaliCalendar.epochDayToJalali(inst.epochDay).formatShort()
                val time = PersianFormat.timeRange(inst.startMinute, inst.durationMinutes)
                val loc = inst.event.location.ifBlank { "—" }
                appendLine("$date | $time | ${inst.event.title} | ${inst.event.category.titleFa} | $loc")
            }
            appendLine("━━━━━━━━━━━━━━━━━━━━")
            append("تعداد کل: ${PersianFormat.digits(instances.size)} رویداد")
        }
    }

    /** Generates UTF-8 with BOM CSV so Microsoft Excel displays Persian correctly */
    fun buildCsvBytes(instances: List<EventInstance>): ByteArray {
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for Excel Persian compatibility
        sb.appendLine("تاریخ شمسی,روز هفته,ساعت شروع,ساعت پایان,مدت (دقیقه),عنوان,دسته‌بندی,اولویت,تکرار,مکان,یادداشت")
        for (inst in instances) {
            val j = JalaliCalendar.epochDayToJalali(inst.epochDay)
            val cols = listOf(
                j.formatNumeric(),
                j.weekdayName(),
                PersianFormat.time(inst.startMinute),
                PersianFormat.time(inst.endMinute),
                PersianFormat.digits(inst.durationMinutes),
                inst.event.title,
                inst.event.category.titleFa,
                inst.event.priority.titleFa,
                inst.event.recurrence.titleFa,
                inst.event.location,
                inst.event.notes
            )
            sb.appendLine(cols.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ")
        return if (cleaned.contains(',') || cleaned.contains('"')) {
            "\"${cleaned.replace("\"", "\"\"")}\""
        } else {
            cleaned
        }
    }

    /** Generates a clean printable A4 RTL PDF document with Vazirmatn Persian font */
    fun writePdf(
        context: Context,
        outputStream: OutputStream,
        reportTitle: String,
        instances: List<EventInstance>
    ) {
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 32f
        val contentWidth = (pageWidth - margin * 2).toInt()
        val typeface = ResourcesCompat.getFont(context, R.font.vazirmatn)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 18f
            isFakeBoldText = true
            color = Color.parseColor("#0E6BA8")
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 11f
            color = Color.parseColor("#5E6772")
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 10f
            isFakeBoldText = true
            color = Color.parseColor("#1A1D21")
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 9.5f
            color = Color.parseColor("#1A1D21")
        }
        val headerBgPaint = Paint().apply { color = Color.parseColor("#E8F1FF") }
        val altRowPaint = Paint().apply { color = Color.parseColor("#F8F9FB") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E4E8EE")
            strokeWidth = 0.8f
        }

        // Columns right-to-left: تاریخ | ساعت | عنوان | دسته | مکان
        val colWidths = intArrayOf(75, 85, 191, 70, 110) // sum = 531
        val headers = arrayOf("تاریخ", "ساعت", "عنوان رویداد", "دسته", "مکان")

        fun startNewPage(pageNum: Int): Pair<PdfDocument.Page, Float> {
            val info = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdf.startPage(info)
            val canvas = page.canvas
            var y = margin

            drawRtlText(canvas, reportTitle, titlePaint, margin, y, contentWidth)
            y += 28f
            val generatedAt = "تاریخ تولید گزارش: ${JalaliCalendar.today().formatFull()} • تعداد رویدادها: ${PersianFormat.digits(instances.size)}"
            drawRtlText(canvas, generatedAt, subtitlePaint, margin, y, contentWidth)
            y += 24f

            // Table Header
            val headerRect = RectF(margin, y, margin + contentWidth, y + 26f)
            canvas.drawRect(headerRect, headerBgPaint)
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            var xRight = pageWidth - margin
            for (i in headers.indices) {
                val w = colWidths[i]
                val xLeft = xRight - w
                drawRtlText(canvas, headers[i], headerTextPaint, xLeft + 4f, y + 6f, w - 8)
                xRight = xLeft
            }
            y += 26f
            canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            return page to y
        }

        var pageNum = 1
        var (page, y) = startNewPage(pageNum)

        if (instances.isEmpty()) {
            drawRtlText(page.canvas, "هیچ رویدادی در این بازه زمانی یافت نشد.", cellTextPaint, margin, y + 18f, contentWidth)
        } else {
            instances.forEachIndexed { idx, inst ->
                val rowHeight = 28f
                if (y + rowHeight > pageHeight - margin - 20f) {
                    pdf.finishPage(page)
                    pageNum++
                    val next = startNewPage(pageNum)
                    page = next.first
                    y = next.second
                }
                val canvas = page.canvas
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentWidth, y + rowHeight, altRowPaint)
                }
                val j = JalaliCalendar.epochDayToJalali(inst.epochDay)
                val rowValues = arrayOf(
                    j.formatShort(),
                    PersianFormat.timeRange(inst.startMinute, inst.durationMinutes),
                    inst.event.title,
                    inst.event.category.titleFa,
                    inst.event.location.ifBlank { "—" }
                )
                var xRight = pageWidth - margin
                for (i in rowValues.indices) {
                    val w = colWidths[i]
                    val xLeft = xRight - w
                    drawRtlText(canvas, rowValues[i], cellTextPaint, xLeft + 4f, y + 7f, w - 8)
                    xRight = xLeft
                }
                y += rowHeight
                canvas.drawLine(margin, y, margin + contentWidth, y, linePaint)
            }
        }

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    private fun drawRtlText(
        canvas: android.graphics.Canvas,
        text: String,
        paint: TextPaint,
        xLeft: Float,
        yTop: Float,
        width: Int
    ) {
        if (width <= 0) return
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(1)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(xLeft, yTop)
        layout.draw(canvas)
        canvas.restore()
    }

    /** Full JSON backup of events and templates */
    fun buildBackupJson(events: List<CalendarEvent>, templates: List<EventTemplate>): String {
        val root = JSONObject()
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val eventsArr = JSONArray()
        for (e in events) {
            eventsArr.put(
                JSONObject().apply {
                    put("title", e.title)
                    put("epochDay", e.epochDay)
                    put("startMinute", e.startMinute)
                    put("durationMinutes", e.durationMinutes)
                    put("location", e.location)
                    put("notes", e.notes)
                    put("category", e.category.name)
                    put("priority", e.priority.name)
                    put("recurrence", e.recurrence.name)
                    put("reminderEnabled", e.reminderEnabled)
                    put("createdAt", e.createdAt)
                }
            )
        }
        root.put("events", eventsArr)

        val templatesArr = JSONArray()
        for (t in templates) {
            templatesArr.put(
                JSONObject().apply {
                    put("name", t.name)
                    put("sampleText", t.sampleText)
                    put("defaultHour", t.defaultHour)
                    put("defaultMinute", t.defaultMinute)
                    put("durationMinutes", t.durationMinutes)
                    put("location", t.location)
                    put("category", t.category.name)
                    put("recurrence", t.recurrence.name)
                }
            )
        }
        root.put("templates", templatesArr)
        return root.toString(2)
    }

    fun parseBackupJson(json: String): Pair<List<CalendarEvent>, List<EventTemplate>> {
        val root = JSONObject(json)
        val eventsArr = root.optJSONArray("events") ?: JSONArray()
        val events = mutableListOf<CalendarEvent>()
        for (i in 0 until eventsArr.length()) {
            val o = eventsArr.getJSONObject(i)
            events.add(
                CalendarEvent(
                    title = o.optString("title", "رویداد"),
                    epochDay = o.getLong("epochDay"),
                    startMinute = o.optInt("startMinute", 600),
                    durationMinutes = o.optInt("durationMinutes", 60),
                    location = o.optString("location", ""),
                    notes = o.optString("notes", ""),
                    category = runCatching {
                        EventCategory.valueOf(o.optString("category"))
                    }.getOrDefault(EventCategory.PERSONAL),
                    priority = runCatching {
                        EventPriority.valueOf(o.optString("priority"))
                    }.getOrDefault(EventPriority.NORMAL),
                    recurrence = runCatching {
                        RecurrenceType.valueOf(o.optString("recurrence"))
                    }.getOrDefault(RecurrenceType.NONE),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        val templatesArr = root.optJSONArray("templates") ?: JSONArray()
        val templates = mutableListOf<EventTemplate>()
        for (i in 0 until templatesArr.length()) {
            val o = templatesArr.getJSONObject(i)
            templates.add(
                EventTemplate(
                    name = o.optString("name", "قالب"),
                    sampleText = o.optString("sampleText", ""),
                    defaultHour = o.optInt("defaultHour", 10),
                    defaultMinute = o.optInt("defaultMinute", 0),
                    durationMinutes = o.optInt("durationMinutes", 60),
                    location = o.optString("location", ""),
                    category = runCatching {
                        EventCategory.valueOf(o.optString("category"))
                    }.getOrDefault(EventCategory.PERSONAL),
                    recurrence = runCatching {
                        RecurrenceType.valueOf(o.optString("recurrence"))
                    }.getOrDefault(RecurrenceType.NONE)
                )
            )
        }
        return events to templates
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray) {
        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
    }

    fun readTextFromUri(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: ""
    }
}
