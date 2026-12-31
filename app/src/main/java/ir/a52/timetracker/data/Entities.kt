package ir.a52.timetracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * تایمر یا کرنومتر فعال / مکث‌شده.
 * شمارش بر اساس Timestamp است تا حتی در Power Saving و بستن اپ، دقیق بماند.
 */
@Entity(tableName = "active_timers")
data class ActiveTimerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val titleKey: String,
    val subCategory: String = "",
    val subCategoryKey: String = "",
    val note: String = "",
    /** true = تایمر معکوس، false = کرنومتر */
    val isCountdown: Boolean,
    /** مدت برنامه‌ریزی‌شده (فقط برای تایمر معکوس) */
    val targetDurationMs: Long = 0L,
    /** زمان شروع اولیه جلسه (برای ثبت در سابقه و تشخیص هم‌زمانی) */
    val sessionStartEpochMs: Long,
    /** آخرین لحظه‌ای که شمارشگر در حالت اجرا قرار گرفته */
    val lastStartedEpochMs: Long,
    /** مجموع زمان سپری‌شده قبلی قبل از آخرین مکث */
    val accumulatedElapsedMs: Long = 0L,
    val isRunning: Boolean = true,
    /** زمان دقیق پایان مورد انتظار برای زنگ زدن (UTC epoch ms) */
    val expectedEndEpochMs: Long = 0L,
    val isAlarmRinging: Boolean = false
) {
    fun currentElapsedMs(nowMs: Long = System.currentTimeMillis()): Long {
        val raw = if (isRunning) {
            accumulatedElapsedMs + (nowMs - lastStartedEpochMs).coerceAtLeast(0L)
        } else {
            accumulatedElapsedMs
        }
        return if (isCountdown && targetDurationMs > 0L) raw.coerceAtMost(targetDurationMs) else raw
    }

    fun remainingMs(nowMs: Long = System.currentTimeMillis()): Long {
        if (!isCountdown) return 0L
        return (targetDurationMs - currentElapsedMs(nowMs)).coerceAtLeast(0L)
    }
}

/**
 * رکورد ثبت‌شده در تاریخچه روزانه
 */
@Entity(
    tableName = "session_records",
    indices = [
        Index("startEpochMs"),
        Index("titleKey"),
        Index("subCategoryKey")
    ]
)
data class SessionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val titleKey: String,
    val subCategory: String = "",
    val subCategoryKey: String = "",
    val note: String = "",
    val isCountdown: Boolean,
    /** مدت برنامه‌ریزی‌شده (اگر تایمر زودتر متوقف شده، از actualDurationMs بیشتر است) */
    val plannedDurationMs: Long = 0L,
    /** مدت واقعی ثبت‌شده تا لحظه توقف یا اتمام */
    val actualDurationMs: Long,
    val startEpochMs: Long,
    val endEpochMs: Long,
    /** برچسب کوتاه و غیرمزاحم هم‌زمانی (مثلاً: «هم‌زمان با ورزش: ۲۵ دقیقه») */
    val overlapNote: String = "",
    val stoppedEarly: Boolean = false
)

/**
 * تایم‌های پرکاربرد (Presets)
 */
@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationMs: Long,
    val defaultTitle: String = ""
)
