package com.n0wa.gesundme.presentation.screens.statistics

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Material 3 date pickers store calendar dates as UTC midnight millis.
 * Inclusive UI dates are converted with UTC so the displayed day matches
 * the local dates later passed to [com.n0wa.gesundme.domain.time.DateTimeRangeCalculator].
 */
object CustomRangeDates {
    const val END_BEFORE_START_MESSAGE = "End date must not be before the start date."
    const val FUTURE_END_MESSAGE = "Custom range cannot end in the future."
    const val INCOMPLETE_MESSAGE = "Select both a start date and an end date."

    fun utcMillisToLocalDate(utcTimeMillis: Long): LocalDate {
        return Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
    }

    fun localDateToUtcMillis(date: LocalDate): Long {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    fun validationMessage(
        startDate: LocalDate?,
        endDate: LocalDate?,
        today: LocalDate
    ): String? {
        if (startDate == null || endDate == null) {
            return INCOMPLETE_MESSAGE
        }
        if (endDate.isBefore(startDate)) {
            return END_BEFORE_START_MESSAGE
        }
        if (endDate.isAfter(today) || startDate.isAfter(today)) {
            return FUTURE_END_MESSAGE
        }
        return null
    }

    fun formatRange(
        startDate: LocalDate,
        endDate: LocalDate,
        locale: Locale = Locale.getDefault()
    ): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return "${startDate.format(formatter)} – ${endDate.format(formatter)}"
    }
}
