package ir.a52.timetracker.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.a52.timetracker.data.ActiveTimerEntity
import ir.a52.timetracker.data.NameSuggestion
import ir.a52.timetracker.data.PresetEntity
import ir.a52.timetracker.ui.components.ActiveTimerCard
import ir.a52.timetracker.ui.components.NewTimerSheet
import ir.a52.timetracker.ui.theme.AccentAmber
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AmoledBlack
import ir.a52.timetracker.ui.theme.SurfaceCardElevated
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.util.PersianUtils
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    activeTimers: List<ActiveTimerEntity>,
    presets: List<PresetEntity>,
    titleSuggestions: List<NameSuggestion>,
    subCategorySuggestions: List<NameSuggestion>,
    silentMode: Boolean,
    onToggleSilentMode: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onStartTimer: (title: String, subCategory: String, note: String, isCountdown: Boolean, durationMinutes: Int) -> Unit,
    onPauseResume: (Long) -> Unit,
    onStopAndSave: (Long) -> Unit,
    onDiscard: (Long) -> Unit
) {
    var showSheet by remember { mutableStateOf(false) }
    var presetMinutes by remember { mutableStateOf<Int?>(null) }
    var presetTitle by remember { mutableStateOf("") }

    // تیک ۱ ثانیه‌ای فقط زمانی که صفحه تایمرها باز است (در پس‌زمینه صفر مصرف باتری دارد)
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeTimers.isNotEmpty()) {
        while (activeTimers.isNotEmpty()) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }

    val todayLabel = remember { PersianUtils.toJalali(System.currentTimeMillis()).formatted() }

    Scaffold(
        containerColor = AmoledBlack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    presetMinutes = null
                    presetTitle = ""
                    showSheet = true
                },
                containerColor = AccentBlue,
                contentColor = Color.Black,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = "شروع جدید")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("شروع جدید", fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "زمان‌سنج من",
                        color = TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = todayLabel,
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }

                IconButton(onClick = onToggleSilentMode) {
                    Icon(
                        imageVector = if (silentMode) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive,
                        contentDescription = "حالت بی‌صدا",
                        tint = if (silentMode) AccentAmber else TextSecondary
                    )
                }
            }

            if (silentMode) {
                Text(
                    text = "حالت بی‌صدا فعال است (پایان تایمر فقط با ویبره و اعلان)",
                    color = AccentAmber,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // نوار تایم‌های پرکاربرد
            if (presets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "تایم‌های پرکاربرد",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        AssistChip(
                            onClick = {
                                presetMinutes = (preset.durationMs / 60_000L).toInt().coerceAtLeast(1)
                                presetTitle = preset.defaultTitle
                                showSheet = true
                            },
                            label = {
                                val text = if (preset.defaultTitle.isNotBlank()) {
                                    "${preset.label} • ${preset.defaultTitle}"
                                } else preset.label
                                Text(text, color = TextPrimary, fontSize = 13.sp)
                            },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = SurfaceCardElevated
                            )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (activeTimers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = null,
                            tint = TextSecondary.copy(alpha = 0.45f),
                            modifier = Modifier.height(54.dp).width(54.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "هیچ تایمر یا کرنومتر فعالی ندارید",
                            color = TextSecondary,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "روی «شروع جدید» یا یکی از تایم‌های پرکاربرد بزنید",
                            color = TextSecondary.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(activeTimers, key = { it.id }) { timer ->
                        ActiveTimerCard(
                            timer = timer,
                            nowMs = nowMs,
                            onPauseResume = { onPauseResume(timer.id) },
                            onStopAndSave = { onStopAndSave(timer.id) },
                            onDiscard = { onDiscard(timer.id) }
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        NewTimerSheet(
            initialMinutes = presetMinutes,
            initialTitle = presetTitle,
            presets = presets,
            titleSuggestions = titleSuggestions,
            subCategorySuggestions = subCategorySuggestions,
            onTitleChanged = onTitleChanged,
            onDismiss = { showSheet = false },
            onStart = { title, sub, note, isCountdown, mins ->
                showSheet = false
                onStartTimer(title, sub, note, isCountdown, mins)
            }
        )
    }
}
