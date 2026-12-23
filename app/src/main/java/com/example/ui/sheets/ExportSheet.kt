package com.example.ui.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ExportRange
import com.example.ui.components.JalaliDatePickerDialog
import com.example.util.EventInstance
import com.example.util.ExportBackupManager
import com.example.util.JalaliCalendar
import com.example.util.PersianFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    eventsForRange: (ExportRange, Long, Long) -> Pair<String, List<EventInstance>>,
    onExportCsv: (android.net.Uri, List<EventInstance>) -> Unit,
    onExportPdf: (android.net.Uri, String, List<EventInstance>) -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val today = remember { JalaliCalendar.todayEpochDay() }
    var selectedRange by remember { mutableStateOf(ExportRange.THIS_WEEK) }
    var customStart by remember { mutableLongStateOf(today) }
    var customEnd by remember { mutableLongStateOf(today + 7) }
    var showPickStart by remember { mutableStateOf(false) }
    var showPickEnd by remember { mutableStateOf(false) }
    var copiedLabel by remember { mutableStateOf(false) }

    val (reportTitle, instances) = remember(selectedRange, customStart, customEnd) {
        eventsForRange(selectedRange, customStart, customEnd)
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(uri, instances)
    }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) onExportPdf(uri, reportTitle, instances)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        Icons.Filled.TableChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "خروجی جدولی و گزارش",
                        style = MaterialTheme.typography.headlineLarge
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "بستن", modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Range selection
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "بازه گزارش",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ExportRange.entries) { range ->
                        FilterChip(
                            selected = selectedRange == range,
                            onClick = {
                                selectedRange = range
                                copiedLabel = false
                            },
                            label = { Text(range.labelFa) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
                if (selectedRange == ExportRange.CUSTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showPickStart = true }) {
                            Text("از: ${JalaliCalendar.epochDayToJalali(customStart).formatShort()}")
                        }
                        TextButton(onClick = { showPickEnd = true }) {
                            Text("تا: ${JalaliCalendar.epochDayToJalali(customEnd).formatShort()}")
                        }
                    }
                }
            }

            // Scrollable table preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
            ) {
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    LazyColumn(modifier = Modifier.width(500.dp)) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("تاریخ", Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                Text("ساعت", Modifier.width(70.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                Text("عنوان", Modifier.width(170.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                Text("دسته", Modifier.width(72.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                                Text("مکان", Modifier.width(100.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                        if (instances.isEmpty()) {
                            item {
                                Text(
                                    text = "رویدادی در این بازه ثبت نشده است.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            items(instances) { inst ->
                                val j = JalaliCalendar.epochDayToJalali(inst.epochDay)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(j.formatShort(), Modifier.width(72.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    Text(PersianFormat.time(inst.startMinute), Modifier.width(70.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    Text(inst.event.title, Modifier.width(170.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(inst.event.category.titleFa, Modifier.width(72.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    Text(inst.event.location.ifBlank { "—" }, Modifier.width(100.dp), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }

            // Action buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val text = ExportBackupManager.buildMessengerTable(reportTitle, instances)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("برنامه زمانی", text))
                            copiedLabel = true
                            onNotify("متن جدولی کپی شد")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_copy_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (copiedLabel) " کپی شد!" else " کپی متن جدولی",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        IconButton(
                            onClick = {
                                val text = ExportBackupManager.buildMessengerTable(reportTitle, instances)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "ارسال گزارش در پیام‌رسان"))
                            },
                            modifier = Modifier.testTag("export_share_button")
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "اشتراک‌گذاری در پیام‌رسان",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { csvLauncher.launch("schedule_${JalaliCalendar.todayEpochDay()}.csv") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_button")
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" خروجی CSV / Excel", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = { pdfLauncher.launch("schedule_${JalaliCalendar.todayEpochDay()}.pdf") },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" خروجی PDF چاپ", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    if (showPickStart) {
        JalaliDatePickerDialog(
            initialEpochDay = customStart,
            title = "شروع بازه گزارش",
            onSelect = { customStart = it; showPickStart = false },
            onDismiss = { showPickStart = false }
        )
    }
    if (showPickEnd) {
        JalaliDatePickerDialog(
            initialEpochDay = customEnd,
            title = "پایان بازه گزارش",
            onSelect = { customEnd = it; showPickEnd = false },
            onDismiss = { showPickEnd = false }
        )
    }
}
