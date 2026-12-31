package ir.a52.timetracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.a52.timetracker.data.PresetEntity
import ir.a52.timetracker.data.SimilarityCandidate
import ir.a52.timetracker.ui.theme.AccentAmber
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AccentGreen
import ir.a52.timetracker.ui.theme.DividerDark
import ir.a52.timetracker.ui.theme.SurfaceCard
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.util.PersianUtils

@Composable
fun SettingsScreen(
    silentMode: Boolean,
    alarmSeconds: Int,
    presets: List<PresetEntity>,
    similarityCandidates: List<SimilarityCandidate>,
    onToggleSilentMode: () -> Unit,
    onAlarmSecondsChange: (Int) -> Unit,
    onAddPreset: (label: String, minutes: Int, defaultTitle: String) -> Unit,
    onDeletePreset: (PresetEntity) -> Unit,
    onRefreshSimilarity: () -> Unit,
    onMergeSimilar: (SimilarityCandidate) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    val context = LocalContext.current
    val pm = remember { context.getSystemService(PowerManager::class.java) }
    val isBatteryUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true

    var showPresetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshSimilarity()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "تنظیمات",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // راهنمای ویژه Power Saving در سامسونگ A52 (One UI 6.1)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, if (isBatteryUnrestricted) AccentGreen.copy(alpha = 0.5f) else AccentAmber)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isBatteryUnrestricted) Icons.Default.CheckCircle else Icons.Default.BatteryAlert,
                            contentDescription = null,
                            tint = if (isBatteryUnrestricted) AccentGreen else AccentAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isBatteryUnrestricted) "پشتیبانی Power Saving فعال است" else "تنظیم ضروری برای سامسونگ A52",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "برای زنگ دقیق سر ثانیه در حالت Power Saving:\n۱) باتری این اپ را روی Unrestricted بگذارید.\n۲) در مسیر Settings > Battery > Background usage limits این برنامه را به Never sleeping apps اضافه کنید.",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = Color.Black),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("باز کردن تنظیم باتری", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // تنظیم زنگ کوتاه و حالت بی‌صدا
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("حالت بی‌صدا (ویبره تنها)", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text("مناسب محیط‌های ساکت مثل کتابخانه", color = TextSecondary, fontSize = 12.sp)
                        }
                        Switch(checked = silentMode, onCheckedChange = { onToggleSilentMode() })
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "مدت زنگ پایان تایمر: ${PersianUtils.toPersianDigits(alarmSeconds)} ثانیه",
                        color = TextPrimary,
                        fontSize = 14.sp
                    )
                    Slider(
                        value = alarmSeconds.toFloat(),
                        onValueChange = { onAlarmSecondsChange(it.toInt()) },
                        valueRange = 3f..20f
                    )
                }
            }
        }

        // مدیریت تایم‌های پرکاربرد
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تایم‌های پرکاربرد", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { showPresetDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, DividerDark)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = AccentBlue)
                            Text("افزودن", color = AccentBlue, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    presets.forEach { preset ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${preset.label}${if (preset.defaultTitle.isNotBlank()) " • ${preset.defaultTitle}" else ""}",
                                color = TextPrimary,
                                fontSize = 14.sp
                            )
                            IconButton(onClick = { onDeletePreset(preset) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // ادغام هوشمند نام‌های مشابه
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MergeType, contentDescription = null, tint = AccentBlue)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("یکدست‌سازی نام‌های مشابه", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (similarityCandidates.isEmpty()) {
                        Text(
                            text = "فعلاً عنوان یا زیرمجموعه مشابهی برای ادغام پیدا نشد.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    } else {
                        similarityCandidates.forEach { cand ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "«${cand.sourceText}» ← «${cand.targetText}»",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onMergeSimilar(cand) }) {
                                    Text("ادغام", color = AccentGreen, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // پشتیبان‌گیری آفلاین
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("پشتیبان‌گیری آفلاین", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = AccentBlue)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("فایل JSON", color = AccentBlue)
                        }
                        OutlinedButton(
                            onClick = onExportCsv,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = AccentGreen)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("فایل CSV", color = AccentGreen)
                        }
                    }
                }
            }
        }
    }

    if (showPresetDialog) {
        var minsText by remember { mutableStateOf("30") }
        var labelText by remember { mutableStateOf("") }
        var defTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            containerColor = SurfaceCard,
            title = { Text("زمان پرکاربرد جدید", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minsText,
                        onValueChange = { v -> minsText = v.filter { it.isDigit() }.take(4) },
                        label = { Text("مدت (دقیقه)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("نام نمایشی (اختیاری)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = defTitle,
                        onValueChange = { defTitle = it },
                        label = { Text("عنوان پیش‌فرض (اختیاری)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val m = minsText.toIntOrNull()?.coerceAtLeast(1) ?: 30
                    onAddPreset(labelText, m, defTitle)
                    showPresetDialog = false
                }) {
                    Text("ذخیره", color = AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPresetDialog = false }) {
                    Text("انصراف", color = TextSecondary)
                }
            }
        )
    }
}
