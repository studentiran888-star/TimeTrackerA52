package ir.a52.timetracker.data

import ir.a52.timetracker.util.PersianUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

data class NameSuggestion(
    val displayText: String,
    val key: String,
    val count: Int,
    val lastUsedMs: Long
)

data class SimilarityCandidate(
    val isSubCategory: Boolean,
    val parentTitle: String,
    val parentTitleKey: String,
    val sourceText: String,
    val sourceKey: String,
    val targetText: String,
    val targetKey: String,
    val score: Double
)

class TimerRepository(private val dao: TimerDao) {

    fun observeActiveTimers(): Flow<List<ActiveTimerEntity>> = dao.observeActiveTimers()
    fun observePresets(): Flow<List<PresetEntity>> = dao.observePresets()
    fun observeAllSessions(): Flow<List<SessionRecordEntity>> = dao.observeAllSessions()

    fun observeSessionsForDay(dayStartMs: Long): Flow<List<SessionRecordEntity>> {
        val dayEndMs = PersianUtils.dayEndMillis(dayStartMs)
        return dao.observeSessionsBetween(dayStartMs, dayEndMs)
    }

    /** پیشنهاد عنوان‌های قبلی بر اساس بیشترین تکرار و آخرین استفاده */
    fun observeTitleSuggestions(): Flow<List<NameSuggestion>> =
        dao.observeAllSessions().map { list ->
            list.groupBy { it.titleKey }
                .filterKeys { it.isNotBlank() }
                .map { (key, sessions) ->
                    val mostRecent = sessions.maxByOrNull { it.endEpochMs }
                    NameSuggestion(
                        displayText = mostRecent?.title ?: key,
                        key = key,
                        count = sessions.size,
                        lastUsedMs = mostRecent?.endEpochMs ?: 0L
                    )
                }
                .sortedWith(compareByDescending<NameSuggestion> { it.count }.thenByDescending { it.lastUsedMs })
        }

    /** پیشنهاد زیرمجموعه‌های قبلی برای یک عنوان خاص (یا همه زیرمجموعه‌ها) */
    fun observeSubCategorySuggestions(titleInput: String): Flow<List<NameSuggestion>> =
        dao.observeAllSessions().map { list ->
            val tKey = PersianUtils.normalizeForKey(titleInput)
            val filtered = list.filter {
                it.subCategoryKey.isNotBlank() && (tKey.isBlank() || it.titleKey == tKey)
            }
            filtered.groupBy { it.subCategoryKey }
                .map { (key, sessions) ->
                    val mostRecent = sessions.maxByOrNull { it.endEpochMs }
                    NameSuggestion(
                        displayText = mostRecent?.subCategory ?: key,
                        key = key,
                        count = sessions.size,
                        lastUsedMs = mostRecent?.endEpochMs ?: 0L
                    )
                }
                .sortedWith(compareByDescending<NameSuggestion> { it.count }.thenByDescending { it.lastUsedMs })
        }

    /** تشخیص عنوان‌ها یا زیرمجموعه‌های مشابه برای ادغام تک‌لمسی */
    suspend fun findSimilarityCandidates(): List<SimilarityCandidate> {
        val all = dao.getAllSessions()
        val result = mutableListOf<SimilarityCandidate>()

        val titles = all.groupBy { it.titleKey }
            .filterKeys { it.isNotBlank() }
            .map { (k, v) -> Triple(k, v.first().title, v.size) }
            .sortedByDescending { it.third }

        for (i in titles.indices) {
            for (j in i + 1 until titles.size) {
                val score = PersianUtils.similarity(titles[i].second, titles[j].second)
                if (score in 0.72..0.999) {
                    result.add(
                        SimilarityCandidate(
                            isSubCategory = false,
                            parentTitle = "",
                            parentTitleKey = "",
                            sourceText = titles[j].second,
                            sourceKey = titles[j].first,
                            targetText = titles[i].second,
                            targetKey = titles[i].first,
                            score = score
                        )
                    )
                }
            }
        }

        val byTitle = all.groupBy { it.titleKey }.filterKeys { it.isNotBlank() }
        byTitle.forEach { (titleKey, sessions) ->
            val parentName = sessions.first().title
            val subs = sessions.groupBy { it.subCategoryKey }
                .filterKeys { it.isNotBlank() }
                .map { (k, v) -> Triple(k, v.first().subCategory, v.size) }
                .sortedByDescending { it.third }
            for (i in subs.indices) {
                for (j in i + 1 until subs.size) {
                    val score = PersianUtils.similarity(subs[i].second, subs[j].second)
                    if (score in 0.72..0.999) {
                        result.add(
                            SimilarityCandidate(
                                isSubCategory = true,
                                parentTitle = parentName,
                                parentTitleKey = titleKey,
                                sourceText = subs[j].second,
                                sourceKey = subs[j].first,
                                targetText = subs[i].second,
                                targetKey = subs[i].first,
                                score = score
                            )
                        )
                    }
                }
            }
        }

        return result.take(15)
    }

    suspend fun mergeSimilar(candidate: SimilarityCandidate) {
        if (candidate.isSubCategory) {
            dao.mergeSubCategory(
                titleKey = candidate.parentTitleKey,
                sourceSubKey = candidate.sourceKey,
                targetSub = candidate.targetText,
                targetSubKey = candidate.targetKey
            )
        } else {
            dao.mergeTitle(
                sourceKey = candidate.sourceKey,
                targetTitle = candidate.targetText,
                targetKey = candidate.targetKey
            )
        }
    }

    suspend fun getAllActiveTimers(): List<ActiveTimerEntity> = dao.getAllActiveTimers()
    suspend fun getActiveTimerById(id: Long): ActiveTimerEntity? = dao.getActiveTimerById(id)

    suspend fun startNewTimer(
        title: String,
        subCategory: String,
        note: String,
        isCountdown: Boolean,
        durationMs: Long
    ): ActiveTimerEntity {
        val now = System.currentTimeMillis()
        val cleanTitle = PersianUtils.cleanDisplayText(title).ifBlank { if (isCountdown) "تایمر" else "کرنومتر" }
        val cleanSub = PersianUtils.cleanDisplayText(subCategory)
        val cleanNote = PersianUtils.cleanDisplayText(note)
        val entity = ActiveTimerEntity(
            title = cleanTitle,
            titleKey = PersianUtils.normalizeForKey(cleanTitle),
            subCategory = cleanSub,
            subCategoryKey = PersianUtils.normalizeForKey(cleanSub),
            note = cleanNote,
            isCountdown = isCountdown,
            targetDurationMs = if (isCountdown) durationMs else 0L,
            sessionStartEpochMs = now,
            lastStartedEpochMs = now,
            accumulatedElapsedMs = 0L,
            isRunning = true,
            expectedEndEpochMs = if (isCountdown) now + durationMs else 0L,
            isAlarmRinging = false
        )
        val id = dao.insertActiveTimer(entity)
        return entity.copy(id = id)
    }

    suspend fun pauseOrResume(id: Long): ActiveTimerEntity? {
        val timer = dao.getActiveTimerById(id) ?: return null
        val now = System.currentTimeMillis()
        val updated = if (timer.isRunning) {
            val elapsed = timer.currentElapsedMs(now)
            timer.copy(
                isRunning = false,
                accumulatedElapsedMs = elapsed,
                expectedEndEpochMs = 0L,
                isAlarmRinging = false
            )
        } else {
            val remaining = if (timer.isCountdown) (timer.targetDurationMs - timer.accumulatedElapsedMs).coerceAtLeast(0L) else 0L
            timer.copy(
                isRunning = true,
                lastStartedEpochMs = now,
                expectedEndEpochMs = if (timer.isCountdown && remaining > 0L) now + remaining else 0L,
                isAlarmRinging = false
            )
        }
        dao.updateActiveTimer(updated)
        return updated
    }

    suspend fun markAlarmRinging(id: Long, ringing: Boolean): ActiveTimerEntity? {
        val timer = dao.getActiveTimerById(id) ?: return null
        val updated = if (ringing && timer.isCountdown) {
            timer.copy(
                isRunning = false,
                accumulatedElapsedMs = timer.targetDurationMs,
                isAlarmRinging = true
            )
        } else {
            timer.copy(isAlarmRinging = ringing)
        }
        dao.updateActiveTimer(updated)
        return updated
    }

    /**
     * توقف و ثبت دقیق در سابقه:
     * - اگر زودتر متوقف شود، دقیقاً همان زمان سپری‌شده واقعی ثبت می‌شود.
     * - هم‌زمانی با سایر جلسات ثبت‌شده یا فعال محاسبه شده و به‌صورت یک برچسب غیرمزاحم اضافه می‌شود.
     */
    suspend fun stopAndSave(id: Long): SessionRecordEntity? {
        val timer = dao.getActiveTimerById(id) ?: return null
        val now = System.currentTimeMillis()
        val actualElapsed = timer.currentElapsedMs(now)
        val endMs = now.coerceAtLeast(timer.sessionStartEpochMs)

        dao.deleteActiveTimer(timer)

        if (actualElapsed < 1000L) return null

        val stoppedEarly = timer.isCountdown && actualElapsed < (timer.targetDurationMs - 2000L)
        val overlapText = computeOverlapNote(timer.id, timer.sessionStartEpochMs, endMs)

        val record = SessionRecordEntity(
            title = timer.title,
            titleKey = timer.titleKey,
            subCategory = timer.subCategory,
            subCategoryKey = timer.subCategoryKey,
            note = timer.note,
            isCountdown = timer.isCountdown,
            plannedDurationMs = if (timer.isCountdown) timer.targetDurationMs else 0L,
            actualDurationMs = actualElapsed,
            startEpochMs = timer.sessionStartEpochMs,
            endEpochMs = endMs,
            overlapNote = overlapText,
            stoppedEarly = stoppedEarly
        )
        val newId = dao.insertSession(record)
        return record.copy(id = newId)
    }

    suspend fun discardActiveTimer(id: Long) {
        val timer = dao.getActiveTimerById(id) ?: return
        dao.deleteActiveTimer(timer)
    }

    private suspend fun computeOverlapNote(selfActiveId: Long, startMs: Long, endMs: Long): String {
        val parts = mutableListOf<String>()

        // هم‌زمانی با سایر تایمرهای هنوز فعال
        val otherActive = dao.getAllActiveTimers().filter { it.id != selfActiveId }
        for (other in otherActive) {
            val overlap = min(endMs, System.currentTimeMillis()) - max(startMs, other.sessionStartEpochMs)
            if (overlap >= 60_000L) {
                val label = if (other.subCategory.isNotBlank()) "${other.title} (${other.subCategory})" else other.title
                parts.add("هم‌زمان با $label: ${PersianUtils.formatDurationReadable(overlap)}")
            }
        }

        // هم‌زمانی با جلسات ثبت‌شده قبلی
        val overlappingSaved = dao.getOverlappingSessions(startMs, endMs)
        for (other in overlappingSaved) {
            val overlap = min(endMs, other.endEpochMs) - max(startMs, other.startEpochMs)
            if (overlap >= 60_000L) {
                val label = if (other.subCategory.isNotBlank()) "${other.title} (${other.subCategory})" else other.title
                parts.add("هم‌زمان با $label: ${PersianUtils.formatDurationReadable(overlap)}")
            }
        }

        return parts.distinct().take(3).joinToString(" | ")
    }

    suspend fun addManualSession(
        title: String,
        subCategory: String,
        note: String,
        durationMinutes: Int,
        dayStartMs: Long
    ) {
        val cleanTitle = PersianUtils.cleanDisplayText(title).ifBlank { "بدون عنوان" }
        val cleanSub = PersianUtils.cleanDisplayText(subCategory)
        val cleanNote = PersianUtils.cleanDisplayText(note)
        val durMs = durationMinutes.coerceAtLeast(1) * 60_000L
        val now = System.currentTimeMillis()
        val endMs = if (PersianUtils.isSameLocalDay(dayStartMs, now)) now else dayStartMs + 12 * 3600_000L
        val startMs = (endMs - durMs).coerceAtLeast(dayStartMs)

        dao.insertSession(
            SessionRecordEntity(
                title = cleanTitle,
                titleKey = PersianUtils.normalizeForKey(cleanTitle),
                subCategory = cleanSub,
                subCategoryKey = PersianUtils.normalizeForKey(cleanSub),
                note = cleanNote,
                isCountdown = true,
                plannedDurationMs = durMs,
                actualDurationMs = durMs,
                startEpochMs = startMs,
                endEpochMs = endMs
            )
        )
    }

    suspend fun updateSession(record: SessionRecordEntity) {
        val cleanTitle = PersianUtils.cleanDisplayText(record.title).ifBlank { "بدون عنوان" }
        val cleanSub = PersianUtils.cleanDisplayText(record.subCategory)
        val cleanNote = PersianUtils.cleanDisplayText(record.note)
        dao.updateSession(
            record.copy(
                title = cleanTitle,
                titleKey = PersianUtils.normalizeForKey(cleanTitle),
                subCategory = cleanSub,
                subCategoryKey = PersianUtils.normalizeForKey(cleanSub),
                note = cleanNote
            )
        )
    }

    suspend fun deleteSession(record: SessionRecordEntity) = dao.deleteSession(record)

    suspend fun addPreset(label: String, minutes: Int, defaultTitle: String = "") {
        val cleanLabel = PersianUtils.cleanDisplayText(label).ifBlank { "${PersianUtils.toPersianDigits(minutes)} دقیقه" }
        dao.insertPreset(
            PresetEntity(
                label = cleanLabel,
                durationMs = minutes.coerceAtLeast(1) * 60_000L,
                defaultTitle = PersianUtils.cleanDisplayText(defaultTitle)
            )
        )
    }

    suspend fun deletePreset(preset: PresetEntity) = dao.deletePreset(preset)

    /** ساخت متن تمیز گزارش شبانه (سبک گزارش دانش‌آموز به مشاور) */
    fun buildNightlyReportText(dayStartMs: Long, sessions: List<SessionRecordEntity>): String {
        val jalali = PersianUtils.toJalali(dayStartMs)
        if (sessions.isEmpty()) {
            return "گزارش روز ${jalali.formatted()}\nهیچ جلسه‌ای ثبت نشده است."
        }
        val totalMs = sessions.sumOf { it.actualDurationMs }
        val sb = StringBuilder()
        sb.append("گزارش روز ${jalali.formatted()}\n")
        sb.append("مجموع کل: ${PersianUtils.formatDurationReadable(totalMs)}\n\n")

        val byTitle = sessions.groupBy { it.titleKey }
            .values
            .sortedByDescending { list -> list.sumOf { it.actualDurationMs } }

        for (group in byTitle) {
            val titleName = group.first().title
            val titleTotal = group.sumOf { it.actualDurationMs }
            sb.append("• $titleName: ${PersianUtils.formatDurationReadable(titleTotal)}")
            val subs = group.filter { it.subCategoryKey.isNotBlank() }
                .groupBy { it.subCategoryKey }
                .values
                .sortedByDescending { list -> list.sumOf { it.actualDurationMs } }
            if (subs.isNotEmpty()) {
                val subText = subs.joinToString(" | ") { sList ->
                    "${sList.first().subCategory}: ${PersianUtils.formatDurationReadable(sList.sumOf { it.actualDurationMs })}"
                }
                sb.append(" ($subText)")
            }
            sb.append("\n")
        }
        return sb.toString().trim()
    }

    /** خروجی JSON آفلاین برای پشتیبان‌گیری */
    suspend fun exportAllAsJson(): String {
        val sessions = dao.getAllSessions()
        val arr = JSONArray()
        for (s in sessions) {
            arr.put(JSONObject().apply {
                put("title", s.title)
                put("subCategory", s.subCategory)
                put("note", s.note)
                put("isCountdown", s.isCountdown)
                put("plannedDurationMs", s.plannedDurationMs)
                put("actualDurationMs", s.actualDurationMs)
                put("startEpochMs", s.startEpochMs)
                put("endEpochMs", s.endEpochMs)
                put("overlapNote", s.overlapNote)
                put("stoppedEarly", s.stoppedEarly)
            })
        }
        return JSONObject().apply {
            put("app", "TimeTrackerA52")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("sessions", arr)
        }.toString(2)
    }

    suspend fun exportAllAsCsv(): String {
        val sessions = dao.getAllSessions()
        val sb = StringBuilder()
        sb.append("تاریخ شمسی,عنوان,زیرمجموعه,مدت (دقیقه),شروع,پایان,توقف زودتر,توضیحات,هم‌زمانی\n")
        for (s in sessions) {
            val d = PersianUtils.toJalali(s.startEpochMs).shortFormatted()
            val mins = String.format(java.util.Locale.US, "%.1f", s.actualDurationMs / 60_000.0)
            val start = PersianUtils.formatTimeOfDay(s.startEpochMs)
            val end = PersianUtils.formatTimeOfDay(s.endEpochMs)
            val early = if (s.stoppedEarly) "بله" else "خیر"
            fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
            sb.append("${esc(d)},${esc(s.title)},${esc(s.subCategory)},$mins,$start,$end,$early,${esc(s.note)},${esc(s.overlapNote)}\n")
        }
        return sb.toString()
    }
}
