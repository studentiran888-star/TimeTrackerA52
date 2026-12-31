package ir.a52.timetracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.a52.timetracker.data.SessionRecordEntity
import ir.a52.timetracker.ui.components.DonutPieChart
import ir.a52.timetracker.ui.components.buildSlicesFromPairs
import ir.a52.timetracker.ui.theme.AccentAmber
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AccentGreen
import ir.a52.timetracker.ui.theme.DividerDark
import ir.a52.timetracker.ui.theme.SurfaceCard
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.util.PersianUtils

@Composable
fun ReportScreen(
    dayStartMs: Long,
    sessions: List<SessionRecordEntity>,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onBuildReportText: () -> String,
    onAddManualSession: (title: String, subCategory: String, note: String, minutes: Int) -> Unit,
    onDeleteSession: (SessionRecordEntity) -> Unit,
    onCopiedToast: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val jalaliDate = remember(dayStartMs) { PersianUtils.toJalali(dayStartMs) }
    val totalMs = remember(sessions) { sessions.sumOf { it.actualDurationMs } }

    // گروه‌بندی عناوین اصلی
    val titleGroups = remember(sessions) {
        sessions.groupBy { it.titleKey }
            .values
            .map { list ->
                Triple(
                    list.first().titleKey,
                    list.first().title,
                    list.sumOf { it.actualDurationMs }
                )
            }
            .sortedByDescending { it.third }
    }

    // null = نمایش همه عناوین روی نمودار، مقدار غیر تهی = نمایش زیرمجموعه‌های همان عنوان
    var selectedChartTitleKey by remember(sessions) { mutableStateOf<String?>(null) }

    val chartPairs = remember(sessions, selectedChartTitleKey) {
        val key = selectedChartTitleKey
        if (key == null) {
            titleGroups.map { it.second to it.third }
        } else {
            sessions.filter { it.titleKey == key }
                .groupBy { it.subCategoryKey.ifBlank { "__none__" } }
                .values
                .map { list ->
                    val label = list.first().subCategory.ifBlank { "بدون زیرمجموعه" }
                    label to list.sumOf { it.actualDurationMs }
                }
                .sortedByDescending { it.second }
        }
    }

    val chartCenterTotal = remember(chartPairs) { chartPairs.sumOf { it.second } }
    val chartSlices = remember(chartPairs) { buildSlicesFromPairs(chartPairs) }

    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        // هدر و انتخاب روز شمسی
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "گزارش شب",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DividerDark)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = AccentBlue)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ثبت دستی", color = AccentBlue, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrevDay) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "روز قبل", tint = TextPrimary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = jalaliDate.formatted(),
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "جمع کل: ${PersianUtils.formatDurationReadable(totalMs)} (${PersianUtils.toPersianDigits(sessions.size)} جلسه)",
                            color = AccentGreen,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onNextDay) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "روز بعد", tint = TextPrimary)
                    }
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "در این روز گزارشی ثبت نشده است.",
                            color = TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        } else {
            // کارت نمودار دایره‌ای
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    border = BorderStroke(1.dp, DividerDark)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "نمودار دایره‌ای تفکیک زمان",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // سوییچ بین کل عناوین و زیرمجموعه‌های هر عنوان
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedChartTitleKey == null,
                                onClick = { selectedChartTitleKey = null },
                                label = { Text("همه عناوین", fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentBlue,
                                    selectedLabelColor = Color.Black
                                )
                            )
                            titleGroups.forEach { (key, titleName, _) ->
                                FilterChip(
                                    selected = selectedChartTitleKey == key,
                                    onClick = { selectedChartTitleKey = key },
                                    label = { Text(titleName, fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AccentBlue,
                                        selectedLabelColor = Color.Black
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val selectedTitleLabel = titleGroups.firstOrNull { it.first == selectedChartTitleKey }?.second ?: "کل روز"
                        DonutPieChart(
                            slices = chartSlices,
                            centerTitle = PersianUtils.formatDurationReadable(chartCenterTotal),
                            centerSubtitle = selectedTitleLabel
                        )
                    }
                }
            }

            // دکمه کپی متن گزارش شب (شبیه گزارش دانش‌آموز به مشاور)
            item {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(onBuildReportText()))
                        onCopiedToast()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.Black)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("کپی متن گزارش شب", fontWeight = FontWeight.Bold)
                }
            }

            item {
                Text(
                    text = "جزئیات جلسات امروز",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(sessions, key = { it.id }) { session ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = session.title,
                                    color = TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (session.subCategory.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "• ${session.subCategory}",
                                        color = AccentBlue,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${PersianUtils.formatTimeOfDay(session.startEpochMs)} تا ${PersianUtils.formatTimeOfDay(session.endEpochMs)}  •  ${PersianUtils.formatDurationReadable(session.actualDurationMs)}",
                                color = AccentGreen,
                                fontSize = 12.sp
                            )
                            if (session.stoppedEarly) {
                                Text(
                                    text = "توقف زودتر از هدف (${PersianUtils.formatDurationReadable(session.plannedDurationMs)})",
                                    color = AccentAmber,
                                    fontSize = 11.sp
                                )
                            }
                            if (session.note.isNotBlank()) {
                                Text(
                                    text = session.note,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (session.overlapNote.isNotBlank()) {
                                Text(
                                    text = session.overlapNote,
                                    color = TextSecondary.copy(alpha = 0.72f),
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                        }

                        IconButton(onClick = { onDeleteSession(session) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف",
                                tint = TextSecondary.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        ManualSessionDialog(
            onDismiss = { showAddDialog = false },
            onSave = { t, s, n, m ->
                showAddDialog = false
                onAddManualSession(t, s, n, m)
            }
        )
    }
}

@Composable
private fun ManualSessionDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, subCategory: String, note: String, minutes: Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var sub by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("30") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        title = { Text("ثبت دستی جلسه", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = sub,
                    onValueChange = { sub = it },
                    label = { Text("زیرمجموعه (اختیاری)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { v -> minutes = v.filter { it.isDigit() }.take(4) },
                    label = { Text("مدت (دقیقه)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("توضیحات (اختیاری)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(title, sub, note, minutes.toIntOrNull()?.coerceAtLeast(1) ?: 30) }) {
                Text("ثبت", color = AccentBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف", color = TextSecondary)
            }
        }
    )
}
