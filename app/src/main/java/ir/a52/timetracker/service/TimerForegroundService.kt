package ir.a52.timetracker.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import ir.a52.timetracker.TimeTrackerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * سرویس پس‌زمینه بسیار سبک برای نمایش نوتیفیکیشن زنده تایمرها در اندروید ۱۴.
 * هیچ حلقه شمارش ۱ ثانیه‌ای ندارد و کل شمارش به Chronometer سیستم‌عامل واگذار می‌شود.
 */
class TimerForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = (application as TimeTrackerApp).repository
        scope.launch {
            val activeTimers = repo.getAllActiveTimers()
            if (activeTimers.isEmpty()) {
                NotificationHelper.syncNotifications(applicationContext, emptyList())
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            val summary = NotificationHelper.buildSummaryNotification(applicationContext, activeTimers)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NotificationHelper.SUMMARY_NOTIFICATION_ID,
                    summary,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NotificationHelper.SUMMARY_NOTIFICATION_ID, summary)
            }
            NotificationHelper.syncNotifications(applicationContext, activeTimers)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        fun refresh(context: Context) {
            val intent = Intent(context, TimerForegroundService::class.java)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (_: Exception) {
                // fallback ایمن
                CoroutineScope(Dispatchers.IO).launch {
                    val repo = (context.applicationContext as TimeTrackerApp).repository
                    NotificationHelper.syncNotifications(context, repo.getAllActiveTimers())
                }
            }
        }
    }
}
