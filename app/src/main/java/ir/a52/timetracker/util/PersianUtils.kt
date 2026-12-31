package ir.a52.timetracker.util

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object PersianUtils {

    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    private val jalaliMonthNames = arrayOf(
        "",
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val jalaliDayNames = mapOf(
        Calendar.SATURDAY to "شنبه",
        Calendar.SUNDAY to "یکشنبه",
        Calendar.MONDAY to "دوشنبه",
        Calendar.TUESDAY to "سه‌شنبه",
        Calendar.WEDNESDAY to "چهارشنبه",
        Calendar.THURSDAY to "پنج‌شنبه",
        Calendar.FRIDAY to "جمعه"
    )

    /**
     * یکسان‌سازی کامل متن فارسی برای تشابه اسمی و جلوگیری از تکرار
     * مثل: ي->ی، ك->ک، حذف نیم‌فاصله/فاصله اضافی، تبدیل ارقام عربی/فارسی
     */
    fun normalizeForKey(input: String): String {
        val sb = StringBuilder()
        var lastWasSpace = true
        for (rawCh in input.trim().lowercase(Locale.ROOT)) {
            val ch = when (rawCh) {
                'ي', 'ى', 'ئ' -> 'ی'
                'ك' -> 'ک'
                'ة' -> 'ه'
                'أ', 'إ', 'آ' -> 'ا'
                '\u200c', '\u200f', '\u200e', '\t', '\n' -> ' '
                else -> {
                    val pIdx = persianDigits.indexOf(rawCh)
                    val aIdx = arabicDigits.indexOf(rawCh)
                    when {
                        pIdx >= 0 -> ('0' + pIdx)
                        aIdx >= 0 -> ('0' + aIdx)
                        else -> rawCh
                    }
                }
            }
            if (ch == ' ') {
                if (!lastWasSpace) {
                    sb.append(' ')
                    lastWasSpace = true
                }
            } else {
                sb.append(ch)
                lastWasSpace = false
            }
        }
        return sb.toString().trim()
    }

    /** پاک‌سازی نمایشی (بدون حذف آ/ئ) */
    fun cleanDisplayText(input: String): String {
        return input
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /** محاسبه شباهت دو رشته (۰ تا ۱) بر اساس فاصله لونشتاین */
    fun similarity(a: String, b: String): Double {
        val na = normalizeForKey(a)
        val nb = normalizeForKey(b)
        if (na == nb) return 1.0
        if (na.isEmpty() || nb.isEmpty()) return 0.0
        val dist = levenshtein(na, nb)
        return 1.0 - (dist.toDouble() / max(na.length, nb.length).toDouble())
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }

    fun toPersianDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '0'..'9') sb.append(persianDigits[ch - '0'])
            else sb.append(ch)
        }
        return sb.toString()
    }

    fun toPersianDigits(number: Int): String = toPersianDigits(number.toString())

    /** فرمت ساعت دقیق مثل 01:25:09 یا 25:09 */
    fun formatClock(durationMs: Long): String {
        val totalSeconds = max(0L, durationMs / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val raw = if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
        return toPersianDigits(raw)
    }

    /** فرمت خوانا برای گزارش مثل «۱ ساعت و ۳۰ دقیقه» یا «۴۵ دقیقه» */
    fun formatDurationReadable(durationMs: Long): String {
        val totalMinutes = max(0L, durationMs / 60_000L)
        val totalSeconds = max(0L, durationMs / 1000L)
        if (totalMinutes == 0L) {
            return if (totalSeconds == 0L) "۰ ثانیه" else "${toPersianDigits(totalSeconds.toString())} ثانیه"
        }
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0 && minutes > 0 -> "${toPersianDigits(hours.toString())} ساعت و ${toPersianDigits(minutes.toString())} دقیقه"
            hours > 0 -> "${toPersianDigits(hours.toString())} ساعت"
            else -> "${toPersianDigits(minutes.toString())} دقیقه"
        }
    }

    /** فرمت ساعت و دقیقه (24 ساعته) مثل ۰۹:۴۵ */
    fun formatTimeOfDay(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val raw = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
        return toPersianDigits(raw)
    }

    /** کلید روز میلادی با شروع قابل تنظیم (مثلاً ساعت ۰۰:۰۰ یا ۰۴:۰۰ بامداد) */
    fun dayStartMillis(epochMs: Long, dayOffsetDays: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffsetDays)
        }
        return cal.timeInMillis
    }

    fun dayEndMillis(dayStartMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dayStartMs
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    data class JalaliDate(val year: Int, val month: Int, val day: Int, val dayOfWeekName: String) {
        fun formatted(): String =
            "$dayOfWeekName ${toPersianDigits(day)} ${jalaliMonthNames.getOrElse(month) { "" }} ${toPersianDigits(year)}"

        fun shortFormatted(): String =
            "${toPersianDigits(day)} ${jalaliMonthNames.getOrElse(month) { "" }}"
    }

    /** تبدیل تاریخ میلادی به شمسی (الگوریتم استاندارد) */
    fun toJalali(epochMs: Long): JalaliDate {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val gy = cal.get(Calendar.YEAR)
        val gm = cal.get(Calendar.MONTH) + 1
        val gd = cal.get(Calendar.DAY_OF_MONTH)
        val dowName = jalaliDayNames[cal.get(Calendar.DAY_OF_WEEK)] ?: ""

        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        var gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return JalaliDate(jy, jm, jd, dowName)
    }

    fun isSameLocalDay(aMs: Long, bMs: Long): Boolean {
        return abs(dayStartMillis(aMs) - dayStartMillis(bMs)) < 1000L
    }
}
