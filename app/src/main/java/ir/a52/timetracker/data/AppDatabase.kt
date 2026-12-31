package ir.a52.timetracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [ActiveTimerEntity::class, SessionRecordEntity::class, PresetEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun timerDao(): TimerDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "timetracker_a52.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getInstance(context).timerDao().insertPresets(defaultPresets())
                            }
                        }
                    })
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        private fun defaultPresets(): List<PresetEntity> = listOf(
            PresetEntity(label = "۱۵ دقیقه", durationMs = 15 * 60_000L),
            PresetEntity(label = "۲۵ دقیقه", durationMs = 25 * 60_000L),
            PresetEntity(label = "۴۵ دقیقه", durationMs = 45 * 60_000L),
            PresetEntity(label = "۶۰ دقیقه", durationMs = 60 * 60_000L),
            PresetEntity(label = "۹۰ دقیقه", durationMs = 90 * 60_000L)
        )
    }
}
