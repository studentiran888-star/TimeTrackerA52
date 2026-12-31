package ir.a52.timetracker.service

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import ir.a52.timetracker.TimeTrackerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * مدیریت پایان تایمر، پخش زنگ کوتاه (~۸ ثانیه) و دکمه‌های سریع نوتیفیکیشن
 */
class TimerAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TimeTrackerApp
        val repo = app.repository
        val timerId = intent.getLongExtra(EXTRA_TIMER_ID, -1L)
        if (timerId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_TIMER_DONE -> {
                        val timer = repo.markAlarmRinging(timerId, true) ?: return@launch
                        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        nm.notify(
                            NotificationHelper.ALARM_NOTIFICATION_BASE_ID + timerId.toInt(),
                            NotificationHelper.buildAlarmNotification(context, timer)
                        )
                        AlarmAudioPlayer.playShortAlarm(context, prefsLibraryMode(context))
                        TimerForegroundService.refresh(context)
                    }

                    ACTION_DISMISS_ALARM -> {
                        AlarmAudioPlayer.stop()
                        NotificationHelper.cancelAlarmNotification(context, timerId)
                        repo.stopAndSave(timerId)
                        TimerForegroundService.refresh(context)
                    }

                    ACTION_PAUSE_RESUME -> {
                        val updated = repo.pauseOrResume(timerId)
                        if (updated != null) {
                            if (updated.isRunning && updated.isCountdown) {
                                AlarmScheduler.scheduleExactAlarm(context, updated)
                            } else {
                                AlarmScheduler.cancelAlarm(context, updated.id)
                            }
                        }
                        TimerForegroundService.refresh(context)
                    }

                    ACTION_STOP_AND_SAVE -> {
                        AlarmAudioPlayer.stop()
                        AlarmScheduler.cancelAlarm(context, timerId)
                        NotificationHelper.cancelAlarmNotification(context, timerId)
                        repo.stopAndSave(timerId)
                        TimerForegroundService.refresh(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun prefsLibraryMode(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SILENT_MODE, false)
    }

    companion object {
        const val ACTION_TIMER_DONE = "ir.a52.timetracker.ACTION_TIMER_DONE"
        const val ACTION_DISMISS_ALARM = "ir.a52.timetracker.ACTION_DISMISS_ALARM"
        const val ACTION_PAUSE_RESUME = "ir.a52.timetracker.ACTION_PAUSE_RESUME"
        const val ACTION_STOP_AND_SAVE = "ir.a52.timetracker.ACTION_STOP_AND_SAVE"
        const val EXTRA_TIMER_ID = "extra_timer_id"

        const val PREFS_NAME = "timetracker_prefs"
        const val KEY_SILENT_MODE = "silent_library_mode"
        const val KEY_ALARM_SECONDS = "alarm_duration_seconds"
    }
}

/**
 * بازگردانی خودکار تایمرها و زنگ‌های دقیق پس از ری‌استارت گوشی
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val app = context.applicationContext as TimeTrackerApp
        val repo = app.repository
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val active = repo.getAllActiveTimers()
                val now = System.currentTimeMillis()
                for (timer in active) {
                    if (timer.isCountdown && timer.isRunning) {
                        if (timer.expectedEndEpochMs > now) {
                            AlarmScheduler.scheduleExactAlarm(context, timer)
                        } else {
                            // اگر زمان تایمر در مدت خاموش بودن گوشی تمام شده بود، هشدار بده
                            repo.markAlarmRinging(timer.id, true)
                        }
                    }
                }
                if (active.isNotEmpty()) {
                    TimerForegroundService.refresh(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object AlarmAudioPlayer {
    private var currentRingtone: Ringtone? = null
    private var currentVibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())
    private val autoStopRunnable = Runnable { stop() }

    /**
     * پخش زنگ کوتاه و متعادل (پیش‌فرض ۸ ثانیه) همراه با ویبره و قطع خودکار
     */
    fun playShortAlarm(context: Context, silentMode: Boolean) {
        stop()
        val prefs = context.getSharedPreferences(TimerAlarmReceiver.PREFS_NAME, Context.MODE_PRIVATE)
        val durationSec = prefs.getInt(TimerAlarmReceiver.KEY_ALARM_SECONDS, 8).coerceIn(3, 25)
        val durationMs = durationSec * 1000L

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "TimeTrackerA52:AlarmWakeLock"
        )
        wakeLock.acquire(durationMs + 2000L)

        // ویبره کوتاه منظم
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        currentVibrator = vibrator
        val pattern = longArrayOf(0, 450, 250, 450, 350, 600, 400)
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))

        // پخش زنگ اگر حالت بی‌صدا / کتابخانه روشن نباشد
        if (!silentMode) {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val ringtone = RingtoneManager.getRingtone(context, uri)
            if (ringtone != null) {
                ringtone.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                ringtone.isLooping = true
                ringtone.play()
                currentRingtone = ringtone
            }
        }

        handler.postDelayed(autoStopRunnable, durationMs)
    }

    fun stop() {
        handler.removeCallbacks(autoStopRunnable)
        try {
            currentRingtone?.stop()
        } catch (_: Exception) {
        }
        currentRingtone = null
        try {
            currentVibrator?.cancel()
        } catch (_: Exception) {
        }
        currentVibrator = null
    }
}
