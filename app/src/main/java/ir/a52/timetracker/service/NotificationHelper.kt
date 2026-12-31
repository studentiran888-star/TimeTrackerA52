package ir.a52.timetracker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import ir.a52.timetracker.MainActivity
import ir.a52.timetracker.R
import ir.a52.timetracker.data.ActiveTimerEntity
import ir.a52.timetracker.util.PersianUtils

object NotificationHelper {

    const val CHANNEL_ONGOING = "ongoing_timers_channel"
    const val CHANNEL_ALARM = "timer_alarm_channel"
    const val GROUP_ACTIVE = "ir.a52.timetracker.ACTIVE_TIMERS_GROUP"
    const val SUMMARY_NOTIFICATION_ID = 1000
    const val ALARM_NOTIFICATION_BASE_ID = 50000

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ongoingChannel = NotificationChannel(
            CHANNEL_ONGOING,
            "تایمرهای در حال اجرا",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "نمایش زنده تایمر و کرنومترهای فعال در نوار اعلان با حداقل مصرف باتری"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "زنگ پایان تایمر",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "هشدار صوتی و ویبره هنگام پایان تایمر"
            setSound(null, null) // صدا توسط کنترل‌کننده ۸ ثانیه‌ای داخل سرویس پخش می‌شود
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannel(ongoingChannel)
        nm.createNotificationChannel(alarmChannel)
    }

    fun openAppPendingIntent(context: Context, requestCode: Int = 0): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun buildSummaryNotification(context: Context, activeTimers: List<ActiveTimerEntity>): Notification {
        val count = activeTimers.size
        val titleText = if (count == 1) {
            val t = activeTimers.first()
            if (t.subCategory.isNotBlank()) "${t.title} • ${t.subCategory}" else t.title
        } else {
            "${PersianUtils.toPersianDigits(count)} تایمر / کرنومتر فعال"
        }

        val contentText = if (count == 1) {
            val t = activeTimers.first()
            when {
                t.isAlarmRinging -> "زمان به پایان رسید!"
                !t.isRunning -> "متوقف‌شده (${PersianUtils.formatClock(if (t.isCountdown) t.remainingMs() else t.currentElapsedMs())})"
                t.isCountdown -> "در حال شمارش معکوس"
                else -> "کرنومتر در حال اجرا"
            }
        } else {
            activeTimers.joinToString(" | ") { it.title }.take(80)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(titleText)
            .setContentText(contentText)
            .setContentIntent(openAppPendingIntent(context, SUMMARY_NOTIFICATION_ID))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup(GROUP_ACTIVE)
            .setGroupSummary(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)

        // وقتی فقط یک تایمر فعال و در حال اجرا است، شمارنده بومی سیستم‌عامل روی همان خلاصه نمایش داده می‌شود
        if (count == 1) {
            val t = activeTimers.first()
            if (t.isRunning && !t.isAlarmRinging) {
                val now = System.currentTimeMillis()
                if (t.isCountdown) {
                    builder.setUsesChronometer(true)
                        .setChronometerCountDown(true)
                        .setWhen(now + t.remainingMs(now))
                } else {
                    builder.setUsesChronometer(true)
                        .setChronometerCountDown(false)
                        .setWhen(now - t.currentElapsedMs(now))
                }
            }
            addQuickActions(context, builder, t)
        }

        return builder.build()
    }

    fun buildChildNotification(context: Context, timer: ActiveTimerEntity): Notification {
        val now = System.currentTimeMillis()
        val displayTitle = if (timer.subCategory.isNotBlank()) {
            "${timer.title} • ${timer.subCategory}"
        } else {
            timer.title
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(displayTitle)
            .setContentIntent(openAppPendingIntent(context, timer.id.toInt()))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setGroup(GROUP_ACTIVE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)

        if (timer.isRunning && !timer.isAlarmRinging) {
            if (timer.isCountdown) {
                builder.setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(now + timer.remainingMs(now))
                    .setContentText(if (timer.note.isNotBlank()) timer.note else "تایمر معکوس")
            } else {
                builder.setUsesChronometer(true)
                    .setChronometerCountDown(false)
                    .setWhen(now - timer.currentElapsedMs(now))
                    .setContentText(if (timer.note.isNotBlank()) timer.note else "کرنومتر")
            }
        } else if (timer.isAlarmRinging) {
            builder.setUsesChronometer(false)
                .setContentText("زمان به پایان رسید!")
        } else {
            val pausedClock = PersianUtils.formatClock(
                if (timer.isCountdown) timer.remainingMs(now) else timer.currentElapsedMs(now)
            )
            builder.setUsesChronometer(false)
                .setContentText("مکث شده • $pausedClock")
        }

        addQuickActions(context, builder, timer)
        return builder.build()
    }

    private fun addQuickActions(
        context: Context,
        builder: NotificationCompat.Builder,
        timer: ActiveTimerEntity
    ) {
        if (timer.isAlarmRinging) {
            val dismissIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
                action = TimerAlarmReceiver.ACTION_DISMISS_ALARM
                putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timer.id)
            }
            val dismissPi = PendingIntent.getBroadcast(
                context,
                (timer.id * 10 + 3).toInt(),
                dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "قطع زنگ و ثبت", dismissPi)
            return
        }

        val pauseIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_PAUSE_RESUME
            putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timer.id)
        }
        val pausePi = PendingIntent.getBroadcast(
            context,
            (timer.id * 10 + 1).toInt(),
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, if (timer.isRunning) "مکث" else "ادامه", pausePi)

        val stopIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_STOP_AND_SAVE
            putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timer.id)
        }
        val stopPi = PendingIntent.getBroadcast(
            context,
            (timer.id * 10 + 2).toInt(),
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "اتمام و ثبت", stopPi)
    }

    fun buildAlarmNotification(context: Context, timer: ActiveTimerEntity): Notification {
        val displayTitle = if (timer.subCategory.isNotBlank()) {
            "${timer.title} • ${timer.subCategory}"
        } else {
            timer.title
        }

        val dismissIntent = Intent(context, TimerAlarmReceiver::class.java).apply {
            action = TimerAlarmReceiver.ACTION_DISMISS_ALARM
            putExtra(TimerAlarmReceiver.EXTRA_TIMER_ID, timer.id)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            (ALARM_NOTIFICATION_BASE_ID + timer.id).toInt(),
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openPi = openAppPendingIntent(context, (ALARM_NOTIFICATION_BASE_ID + timer.id).toInt())

        return NotificationCompat.Builder(context, CHANNEL_ALARM)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("پایان تایمر: $displayTitle")
            .setContentText("مدت: ${PersianUtils.formatDurationReadable(timer.targetDurationMs)}")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setOngoing(true)
            .setContentIntent(openPi)
            .setFullScreenIntent(openPi, true)
            .addAction(0, "قطع زنگ و ثبت", dismissPi)
            .build()
    }

    fun syncNotifications(context: Context, activeTimers: List<ActiveTimerEntity>) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (activeTimers.isEmpty()) {
            nm.cancelAll()
            return
        }

        val activeIds = activeTimers.map { it.id.toInt() + 1000 }.toSet()
        // حذف نوتیفیکیشن‌های قدیمی که دیگر فعال نیستند
        nm.activeNotifications.forEach { sbn ->
            val id = sbn.id
            if (id in 1001 until ALARM_NOTIFICATION_BASE_ID && id !in activeIds) {
                nm.cancel(id)
            }
        }

        nm.notify(SUMMARY_NOTIFICATION_ID, buildSummaryNotification(context, activeTimers))
        if (activeTimers.size > 1) {
            for (timer in activeTimers) {
                nm.notify(timer.id.toInt() + 1000, buildChildNotification(context, timer))
            }
        }
    }

    fun cancelAlarmNotification(context: Context, timerId: Long) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(ALARM_NOTIFICATION_BASE_ID + timerId.toInt())
    }
}
