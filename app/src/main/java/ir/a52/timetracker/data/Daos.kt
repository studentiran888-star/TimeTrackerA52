package ir.a52.timetracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimerDao {

    // Active Timers
    @Query("SELECT * FROM active_timers ORDER BY id DESC")
    fun observeActiveTimers(): Flow<List<ActiveTimerEntity>>

    @Query("SELECT * FROM active_timers")
    suspend fun getAllActiveTimers(): List<ActiveTimerEntity>

    @Query("SELECT * FROM active_timers WHERE id = :id LIMIT 1")
    suspend fun getActiveTimerById(id: Long): ActiveTimerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActiveTimer(timer: ActiveTimerEntity): Long

    @Update
    suspend fun updateActiveTimer(timer: ActiveTimerEntity)

    @Delete
    suspend fun deleteActiveTimer(timer: ActiveTimerEntity)

    // Session Records
    @Query("SELECT * FROM session_records WHERE startEpochMs >= :fromMs AND startEpochMs < :toMs ORDER BY startEpochMs DESC")
    fun observeSessionsBetween(fromMs: Long, toMs: Long): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records WHERE endEpochMs > :startMs AND startEpochMs < :endMs")
    suspend fun getOverlappingSessions(startMs: Long, endMs: Long): List<SessionRecordEntity>

    @Query("SELECT * FROM session_records ORDER BY startEpochMs DESC")
    suspend fun getAllSessions(): List<SessionRecordEntity>

    @Query("SELECT * FROM session_records ORDER BY startEpochMs DESC")
    fun observeAllSessions(): Flow<List<SessionRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(record: SessionRecordEntity): Long

    @Update
    suspend fun updateSession(record: SessionRecordEntity)

    @Delete
    suspend fun deleteSession(record: SessionRecordEntity)

    @Query("UPDATE session_records SET title = :targetTitle, titleKey = :targetKey WHERE titleKey = :sourceKey")
    suspend fun mergeTitle(sourceKey: String, targetTitle: String, targetKey: String)

    @Query("UPDATE session_records SET subCategory = :targetSub, subCategoryKey = :targetSubKey WHERE titleKey = :titleKey AND subCategoryKey = :sourceSubKey")
    suspend fun mergeSubCategory(titleKey: String, sourceSubKey: String, targetSub: String, targetSubKey: String)

    // Presets
    @Query("SELECT * FROM presets ORDER BY durationMs ASC")
    fun observePresets(): Flow<List<PresetEntity>>

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun countPresets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: PresetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<PresetEntity>)

    @Delete
    suspend fun deletePreset(preset: PresetEntity)
}
