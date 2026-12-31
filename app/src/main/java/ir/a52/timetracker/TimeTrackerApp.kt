package ir.a52.timetracker

import android.app.Application
import ir.a52.timetracker.data.AppDatabase
import ir.a52.timetracker.data.TimerRepository
import ir.a52.timetracker.service.NotificationHelper

class TimeTrackerApp : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var repository: TimerRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = TimerRepository(database.timerDao())
        NotificationHelper.createChannels(this)
    }
}
