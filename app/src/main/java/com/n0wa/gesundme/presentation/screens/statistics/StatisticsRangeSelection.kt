package com.n0wa.gesundme.presentation.screens.statistics

import com.n0wa.gesundme.domain.model.TimePeriod
import java.time.LocalDate

/**
 * Single selected statistics range. Predefined periods and custom inclusive
 * local dates share one state value so only one query stream is active.
 */
sealed class StatisticsRangeSelection {
    data class Predefined(
        val period: TimePeriod
    ) : StatisticsRangeSelection()

    data class Custom(
        val startDateInclusive: LocalDate,
        val endDateInclusive: LocalDate
    ) : StatisticsRangeSelection()
}
