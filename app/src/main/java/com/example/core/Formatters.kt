package com.example.core

import com.google.firebase.Timestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

object Formatters {
    private val dhakaTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = bengaliDigits.indexOf(ch)
            if (idx >= 0) {
                sb.append(('0' + idx))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseAmount(input: String): Double? {
        val cleaned = toEnglishDigits(input)
            .replace("৳", "")
            .replace(",", "")
            .trim()
        return cleaned.toDoubleOrNull()
    }

    fun parseIntInput(input: String): Int? {
        val cleaned = toEnglishDigits(input).replace(",", "").trim()
        return cleaned.toIntOrNull()
    }

    fun formatTaka(amount: Double): String {
        val isNegative = amount < -0.005
        val absVal = abs(amount)
        val roundedTwoDecimals = (absVal * 100.0).roundToLong() / 100.0
        val symbols = DecimalFormatSymbols(Locale.US)
        val hasFraction = abs(roundedTwoDecimals - roundedTwoDecimals.toLong()) > 0.004
        val pattern = if (hasFraction) "#,##0.00" else "#,##0"
        val formatted = DecimalFormat(pattern, symbols).format(roundedTwoDecimals)
        val bengali = toBengaliDigits(formatted)
        return if (isNegative) "-৳ $bengali" else "৳ $bengali"
    }

    fun formatTakaPlain(amount: Double): String {
        val rounded = (abs(amount) * 100.0).roundToLong() / 100.0
        val symbols = DecimalFormatSymbols(Locale.US)
        val hasFraction = abs(rounded - rounded.toLong()) > 0.004
        val pattern = if (hasFraction) "#,##0.00" else "#,##0"
        val formatted = DecimalFormat(pattern, symbols).format(rounded)
        return "৳ ${toBengaliDigits(formatted)}"
    }

    fun todayDateStr(): String = formatDateDhaka(Date())

    fun nowMonthKey(): String = monthKeyDhaka(Date())

    fun nowYearKey(): String = yearKeyDhaka(Date())

    fun formatDateDhaka(date: Date): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
        sdf.timeZone = dhakaTimeZone
        return sdf.format(date)
    }

    fun formatDateTimeDhaka(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        val sdf = SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.US)
        sdf.timeZone = dhakaTimeZone
        val raw = sdf.format(date)
            .replace("AM", "পূর্বাহ্ণ")
            .replace("PM", "অপরাহ্ণ")
        return toBengaliDigits(raw)
    }

    fun formatDisplayDate(dateStr: String): String = toBengaliDigits(dateStr)

    fun monthKeyDhaka(date: Date): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        sdf.timeZone = dhakaTimeZone
        return sdf.format(date)
    }

    fun yearKeyDhaka(date: Date): String {
        val sdf = SimpleDateFormat("yyyy", Locale.US)
        sdf.timeZone = dhakaTimeZone
        return sdf.format(date)
    }

    fun monthKeyFromDateStr(dateStr: String): String {
        // Expects DD-MM-YYYY
        val eng = toEnglishDigits(dateStr).trim()
        val parts = eng.split("-")
        return if (parts.size == 3) "${parts[2]}-${parts[1]}" else nowMonthKey()
    }

    fun yearKeyFromDateStr(dateStr: String): String {
        val eng = toEnglishDigits(dateStr).trim()
        val parts = eng.split("-")
        return if (parts.size == 3) parts[2] else nowYearKey()
    }

    fun addMonthsDhaka(startDateStr: String, monthsToAdd: Int): Pair<String, Long> {
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
            timeZone = dhakaTimeZone
            isLenient = false
        }
        val baseDate = try {
            sdf.parse(toEnglishDigits(startDateStr)) ?: Date()
        } catch (_: Exception) {
            Date()
        }
        val cal = Calendar.getInstance(dhakaTimeZone).apply {
            time = baseDate
            add(Calendar.MONTH, monthsToAdd)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val formatted = sdf.format(cal.time)
        val epochDays = (cal.timeInMillis + dhakaTimeZone.getOffset(cal.timeInMillis)) / 86_400_000L
        return formatted to epochDays
    }

    fun todayEpochDaysDhaka(): Long {
        val cal = Calendar.getInstance(dhakaTimeZone).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (cal.timeInMillis + dhakaTimeZone.getOffset(cal.timeInMillis)) / 86_400_000L
    }

    fun epochDaysFromDateStr(dateStr: String): Long? {
        val eng = toEnglishDigits(dateStr).trim()
        val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US).apply {
            timeZone = dhakaTimeZone
            isLenient = false
        }
        return try {
            val d = sdf.parse(eng) ?: return null
            val cal = Calendar.getInstance(dhakaTimeZone).apply {
                time = d
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            (cal.timeInMillis + dhakaTimeZone.getOffset(cal.timeInMillis)) / 86_400_000L
        } catch (_: Exception) {
            null
        }
    }

    fun isValidDateStr(dateStr: String): Boolean {
        val eng = toEnglishDigits(dateStr).trim()
        if (!Regex("^\\d{2}-\\d{2}-\\d{4}$").matches(eng)) return false
        return epochDaysFromDateStr(eng) != null
    }

    fun bengaliMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return toBengaliDigits(monthKey)
        val monthName = when (parts[1]) {
            "01" -> "জানু"
            "02" -> "ফেব্রু"
            "03" -> "মার্চ"
            "04" -> "এপ্রিল"
            "05" -> "মে"
            "06" -> "জুন"
            "07" -> "জুলাই"
            "08" -> "আগস্ট"
            "09" -> "সেপ্টে"
            "10" -> "অক্টো"
            "11" -> "নভে"
            "12" -> "ডিসে"
            else -> parts[1]
        }
        return "$monthName ${toBengaliDigits(parts[0].takeLast(2))}"
    }
}
