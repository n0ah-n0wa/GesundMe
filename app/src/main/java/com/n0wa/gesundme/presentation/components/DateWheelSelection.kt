package com.n0wa.gesundme.presentation.components

import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * Stable day/month/year wheel selection.
 *
 * Month and year changes clamp the day to the last valid day of the new month.
 * Dates after [today] are coerced back to today so a future date cannot be confirmed.
 */
data class DateWheelSelection(
    val year: Int,
    val month: Int,
    val day: Int
) {
    fun toLocalDate(): LocalDate = LocalDate.of(year, month, day)

    fun isAfter(today: LocalDate): Boolean = toLocalDate().isAfter(today)

    fun daysInMonth(): Int = YearMonth.of(year, month).lengthOfMonth()

    fun withDay(newDay: Int, today: LocalDate): DateWheelSelection {
        return copy(day = newDay).coerced(today)
    }

    fun withMonth(newMonth: Int, today: LocalDate): DateWheelSelection {
        return copy(month = newMonth).coerced(today)
    }

    fun withYear(newYear: Int, today: LocalDate): DateWheelSelection {
        return copy(year = newYear).coerced(today)
    }

    fun coerced(today: LocalDate): DateWheelSelection {
        val maxDay = YearMonth.of(year, month.coerceIn(1, 12)).lengthOfMonth()
        val clamped = DateWheelSelection(
            year = year,
            month = month.coerceIn(1, 12),
            day = day.coerceIn(1, maxDay)
        )
        val date = clamped.toLocalDate()
        return if (date.isAfter(today)) {
            from(today, today)
        } else {
            clamped
        }
    }

    fun toStartOfDayMillis(zoneId: ZoneId): Long {
        return toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    companion object {
        fun from(date: LocalDate, today: LocalDate): DateWheelSelection {
            val safeDate = if (date.isAfter(today)) today else date
            return DateWheelSelection(
                year = safeDate.year,
                month = safeDate.monthValue,
                day = safeDate.dayOfMonth
            )
        }

        fun fromEpochMillis(
            epochMillis: Long,
            zoneId: ZoneId,
            today: LocalDate
        ): DateWheelSelection {
            val date = LocalDate.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), zoneId)
            return from(date, today)
        }

        fun monthLabel(month: Int, locale: Locale): String {
            return Month.of(month).getDisplayName(TextStyle.FULL, locale)
        }
    }
}
