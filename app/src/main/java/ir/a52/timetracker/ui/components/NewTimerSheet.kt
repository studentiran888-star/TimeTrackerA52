package ir.a52.timetracker.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.a52.timetracker.data.NameSuggestion
import ir.a52.timetracker.data.PresetEntity
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AccentGreen
import ir.a52.timetracker.ui.theme.SurfaceCard
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.util.PersianUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewTimerSheet(
    initialMinutes: Int? = null,
    initialTitle: String = "",
    presets: List<PresetEntity>,
    titleSuggestions: List<NameSuggestion>,
    subCategorySuggestions: List<NameSuggestion>,
    onTitleChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onStart: (title: String, subCategory: String, note: String, isCountdown: Boolean, durationMinutes: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isCountdown by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf(initialTitle) }
    var subCategory by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var minutesText by remember { mutableStateOf((initialMinutes ?: 45).toString()) }

    LaunchedEffect(title) {
        onTitleChanged(title)
    }

    val filteredTitles = remember(title, titleSuggestions) {
        val norm = PersianUtils.normalizeForKey(title)
        if (norm.isBlank()) titleSuggestions.take(6)
        else titleSuggestions.filter { it.key.contains(norm) || PersianUtils.similarity(it.displayText, title) >= 0.55 }.take(6)
    }

    val filteredSubs = remember(subCategory, subCategorySuggestions) {
        val norm = PersianUtils.normalizeForKey(subCategory)
        if (norm.isBlank()) subCategorySuggestions.take(6)
        else subCategorySuggestions.filter { it.key.contains(norm) || PersianUtils.similarity(it.displayText, subCategory) >= 0.55 }.take(6)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = "شروع جدید",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = isCountdown,
                    onClick = { isCountdown = true },
                    label = { Text("تایمر معکوس") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentBlue,
                        selectedLabelColor = Color.Black
                    )
                )
                FilterChip(
                    selected = !isCountdown,
                    onClick = { isCountdown = false },
                    label = { Text("کرنومتر") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentGreen,
                        selectedLabelColor = Color.Black
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("عنوان (مثلاً درس، استراحت، ورزش)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (filteredTitles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredTitles.forEach { s ->
                        SuggestionChip(
                            onClick = { title = s.displayText },
                            label = { Text(s.displayText, fontSize = 12.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = subCategory,
                onValueChange = { subCategory = it },
                label = { Text("زیرمجموعه (اختیاری - مثلاً ریاضی)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (filteredSubs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredSubs.forEach { s ->
                        SuggestionChip(
                            onClick = { subCategory = s.displayText },
                            label = { Text(s.displayText, fontSize = 12.sp) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("توضیحات کوتاه (اختیاری)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            if (isCountdown) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { v -> minutesText = v.filter { it.isDigit() }.take(4) },
                    label = { Text("مدت (دقیقه)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                if (presets.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    minutesText = (preset.durationMs / 60_000L).toInt().toString()
                                    if (title.isBlank() && preset.defaultTitle.isNotBlank()) {
                                        title = preset.defaultTitle
                                    }
                                },
                                label = { Text(preset.label, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    val mins = minutesText.toIntOrNull()?.coerceAtLeast(1) ?: 25
                    onStart(title, subCategory, note, isCountdown, mins)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCountdown) AccentBlue else AccentGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (isCountdown) "شروع تایمر" else "شروع کرنومتر",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "می‌توانید چند تایمر و کرنومتر را هم‌زمان روشن نگه دارید.",
                color = TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
