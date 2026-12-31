package ir.a52.timetracker.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.a52.timetracker.TimeTrackerApp
import ir.a52.timetracker.data.ActiveTimerEntity
import ir.a52.timetracker.data.NameSuggestion
import ir.a52.timetracker.data.PresetEntity
import ir.a52.timetracker.data.SessionRecordEntity
import ir.a52.timetracker.data.SimilarityCandidate
import ir.a52.timetracker.service.AlarmAudioPlayer
import ir.a52.timetracker.service.AlarmScheduler
import ir.a52.timetracker.service.NotificationHelper
import ir.a52.timetracker.service.TimerAlarmReceiver
import ir.a52.timetracker.service.TimerForegroundService
import ir.a52.timetracker.util.PersianUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as TimeTrackerApp
    private val repo = app.repository
    private val prefs = app.getSharedPreferences(TimerAlarmReceiver.PREFS_NAME, Context.MODE_PRIVATE)

    val activeTimers: StateFlow<List<ActiveTimerEntity>> = repo.observeActiveTimers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presets: StateFlow<List<PresetEntity>> = repo.observePresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val titleSuggestions: StateFlow<List<NameSuggestion>> = repo.observeTitleSuggestions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTitleFilter = MutableStateFlow("")
    val subCategorySuggestions: StateFlow<List<NameSuggestion>> = _selectedTitleFilter
        .flatMapLatest { repo.observeSubCategorySuggestions(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDayStartMs = MutableStateFlow(PersianUtils.dayStartMillis(System.currentTimeMillis()))
    val selectedDayStartMs: StateFlow<Long> = _selectedDayStartMs.asStateFlow()

    val daySessions: StateFlow<List<SessionRecordEntity>> = _selectedDayStartMs
        .flatMapLatest { repo.observeSessionsForDay(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _similarityCandidates = MutableStateFlow<List<SimilarityCandidate>>(emptyList())
    val similarityCandidates: StateFlow<List<SimilarityCandidate>> = _similarityCandidates.asStateFlow()

    private val _silentMode = MutableStateFlow(prefs.getBoolean(TimerAlarmReceiver.KEY_SILENT_MODE, false))
    val silentMode: StateFlow<Boolean> = _silentMode.asStateFlow()

    private val _alarmSeconds = MutableStateFlow(prefs.getInt(TimerAlarmReceiver.KEY_ALARM_SECONDS, 8))
    val alarmSeconds: StateFlow<Int> = _alarmSeconds.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun clearToast() {
        _toastMessage.value = null
    }

    fun updateTitleForSubSuggestions(title: String) {
        _selectedTitleFilter.value = title
    }

    fun shiftSelectedDay(offsetDays: Int) {
        _selectedDayStartMs.value = PersianUtils.dayStartMillis(_selectedDayStartMs.value, offsetDays)
    }

    fun resetToToday() {
        _selectedDayStartMs.value = PersianUtils.dayStartMillis(System.currentTimeMillis())
    }

    fun toggleSilentMode() {
        val next = !_silentMode.value
        _silentMode.value = next
        prefs.edit().putBoolean(TimerAlarmReceiver.KEY_SILENT_MODE, next).apply()
    }

    fun setAlarmSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(3, 25)
        _alarmSeconds.value = clamped
        prefs.edit().putInt(TimerAlarmReceiver.KEY_ALARM_SECONDS, clamped).apply()
    }

    fun startTimer(
        title: String,
        subCategory: String,
        note: String,
        isCountdown: Boolean,
        durationMinutes: Int
    ) {
        viewModelScope.launch {
            val durationMs = if (isCountdown) durationMinutes.coerceAtLeast(1) * 60_000L else 0L
            val timer = repo.startNewTimer(title, subCategory, note, isCountdown, durationMs)
            if (isCountdown) {
                AlarmScheduler.scheduleExactAlarm(app, timer)
            }
            TimerForegroundService.refresh(app)
        }
    }

    fun pauseOrResume(id: Long) {
        viewModelScope.launch {
            val updated = repo.pauseOrResume(id) ?: return@launch
            if (updated.isRunning && updated.isCountdown) {
                AlarmScheduler.scheduleExactAlarm(app, updated)
            } else {
                AlarmScheduler.cancelAlarm(app, updated.id)
            }
            TimerForegroundService.refresh(app)
        }
    }

    fun stopAndSave(id: Long) {
        viewModelScope.launch {
            AlarmAudioPlayer.stop()
            AlarmScheduler.cancelAlarm(app, id)
            NotificationHelper.cancelAlarmNotification(app, id)
            val saved = repo.stopAndSave(id)
            TimerForegroundService.refresh(app)
            if (saved != null) {
                val msg = if (saved.stoppedEarly) {
                    "مقدار واقعی ثبت شد: ${PersianUtils.formatDurationReadable(saved.actualDurationMs)}"
                } else {
                    "در تاریخچه ثبت شد: ${saved.title}"
                }
                _toastMessage.value = msg
            }
        }
    }

    fun discardTimer(id: Long) {
        viewModelScope.launch {
            AlarmAudioPlayer.stop()
            AlarmScheduler.cancelAlarm(app, id)
            NotificationHelper.cancelAlarmNotification(app, id)
            repo.discardActiveTimer(id)
            TimerForegroundService.refresh(app)
        }
    }

    fun addManualSession(title: String, subCategory: String, note: String, minutes: Int) {
        viewModelScope.launch {
            repo.addManualSession(title, subCategory, note, minutes, _selectedDayStartMs.value)
            _toastMessage.value = "رکورد دستی ثبت شد"
        }
    }

    fun updateSession(record: SessionRecordEntity) {
        viewModelScope.launch {
            repo.updateSession(record)
            _toastMessage.value = "ویرایش ذخیره شد"
        }
    }

    fun deleteSession(record: SessionRecordEntity) {
        viewModelScope.launch {
            repo.deleteSession(record)
            _toastMessage.value = "حذف شد"
        }
    }

    fun addPreset(label: String, minutes: Int, defaultTitle: String) {
        viewModelScope.launch {
            repo.addPreset(label, minutes, defaultTitle)
            _toastMessage.value = "زمان پرکاربرد اضافه شد"
        }
    }

    fun deletePreset(preset: PresetEntity) {
        viewModelScope.launch {
            repo.deletePreset(preset)
        }
    }

    fun refreshSimilarityCandidates() {
        viewModelScope.launch {
            _similarityCandidates.value = repo.findSimilarityCandidates()
        }
    }

    fun mergeSimilar(candidate: SimilarityCandidate) {
        viewModelScope.launch {
            repo.mergeSimilar(candidate)
            _similarityCandidates.value = repo.findSimilarityCandidates()
            _toastMessage.value = "«${candidate.sourceText}» با «${candidate.targetText}» ادغام شد"
        }
    }

    fun buildNightlyReportText(sessions: List<SessionRecordEntity>): String {
        return repo.buildNightlyReportText(_selectedDayStartMs.value, sessions)
    }

    suspend fun exportJson(): String = repo.exportAllAsJson()
    suspend fun exportCsv(): String = repo.exportAllAsCsv()
}
