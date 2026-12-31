package ir.a52.timetracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.a52.timetracker.data.ActiveTimerEntity
import ir.a52.timetracker.ui.theme.AccentAmber
import ir.a52.timetracker.ui.theme.AccentBlue
import ir.a52.timetracker.ui.theme.AccentGreen
import ir.a52.timetracker.ui.theme.AccentRed
import ir.a52.timetracker.ui.theme.DividerDark
import ir.a52.timetracker.ui.theme.SurfaceCard
import ir.a52.timetracker.ui.theme.TextPrimary
import ir.a52.timetracker.ui.theme.TextSecondary
import ir.a52.timetracker.util.PersianUtils

@Composable
fun ActiveTimerCard(
    timer: ActiveTimerEntity,
    nowMs: Long,
    onPauseResume: () -> Unit,
    onStopAndSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val accent = when {
        timer.isAlarmRinging -> AccentRed
        !timer.isRunning -> AccentAmber
        timer.isCountdown -> AccentBlue
        else -> AccentGreen
    }

    val elapsed = timer.currentElapsedMs(nowMs)
    val displayTime = if (timer.isCountdown) {
        PersianUtils.formatClock(timer.remainingMs(nowMs))
    } else {
        PersianUtils.formatClock(elapsed)
    }

    val progress = if (timer.isCountdown && timer.targetDurationMs > 0L) {
        (elapsed.toFloat() / timer.targetDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(
            width = if (timer.isAlarmRinging) 1.5.dp else 1.dp,
            color = if (timer.isAlarmRinging) AccentRed else DividerDark
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = timer.title,
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (timer.subCategory.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• ${timer.subCategory}",
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (timer.note.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = timer.note,
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = when {
                            timer.isAlarmRinging -> "زمان تمام شد!"
                            !timer.isRunning -> "مکث شده"
                            timer.isCountdown -> "تایمر معکوس (هدف: ${PersianUtils.formatDurationReadable(timer.targetDurationMs)})"
                            else -> "کرنومتر"
                        },
                        color = if (timer.isAlarmRinging) AccentRed else TextSecondary,
                        fontSize = 11.sp
                    )
                }

                IconButton(onClick = onDiscard) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "حذف بدون ثبت",
                        tint = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayTime,
                    color = accent,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                )
                if (timer.isAlarmRinging) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = AccentRed
                    )
                }
            }

            if (progress != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp),
                    color = accent,
                    trackColor = DividerDark
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (timer.isAlarmRinging) {
                    Button(
                        onClick = onStopAndSave,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentRed, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("قطع زنگ و ثبت در گزارش", fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onPauseResume,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = if (timer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = accent
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (timer.isRunning) "مکث" else "ادامه", color = accent)
                    }

                    Button(
                        onClick = onStopAndSave,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("اتمام و ثبت", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
