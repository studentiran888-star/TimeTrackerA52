package ir.a52.timetracker.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import ir.a52.timetracker.data.ActiveTimerEntity

object AlarmScheduler {

    /**
     * استفاده از setAlarmClock تنها روشی است که اندروید ۱۴ (و One UI 6.1 در حالت Power Saving)
     * آن را در خواب عمیق هم سرِ ثانیه بیدار و اجرا می‌کند.
     */
    fun scheduleExactAlarm(context: Context, timer: ActiveTimerEntity) {
        if (!timer.isCountdown || !timer.isRunning || timer.expectedEndEpochMs <= System.currentTimeMillis()) {
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        val triggerIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_TIMER_DONE
            putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timer.id)
        }
        val triggerPi = PendingIntent.getBroadcast(
            context,
            timer.id.toInt(),
            triggerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showPi = NotificationHelper.openAppPendingIntent(context, timer.id.toInt())
        val clockInfo = AlarmManager.AlarmClockInfo(timer.expectedEndEpochMs, showPi)
        try {
            alarmManager.setAlarmClock(clockInfo, triggerPi)
        } catch (_: SecurityException) {
            // اگر کاربر مجوز آلارم دقیق را غیرفعال کرده باشد، از fallback ایمن استفاده می‌کنیم
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timer.expectedEndEpochMs,
                triggerPi
            )
        }
    }

    fun cancelAlarm(context: Context, timerId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_TIMER_DONE
            putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timerId)
        }
        val triggerPi = PendingIntent.getBroadcast(
            context,
            timerId.toInt(),
            triggerIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (triggerPi != null) {
            alarmManager.cancel(triggerPi)
            triggerPi.cancel()
        }
    }
}
