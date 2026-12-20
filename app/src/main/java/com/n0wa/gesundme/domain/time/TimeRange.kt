package com.n0wa.gesundme.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Half-open time range: [startInclusive, endExclusive).
 *
 * Local-date ranges end at the start of the following local date, never at 23:59:59.999.
 * Query callers use [startInclusiveEpochMillis] and [endExclusiveEpochMillis]
 * with half-open repository/DAO queries.
 */
data class TimeRange(
    val startInclusive: Instant,
    val endExclusive: Instant
) {
    init {
        require(!endExclusive.isBefore(startInclusive)) {
            "endExclusive must not be before startInclusive"
        }
    }

    val startInclusiveEpochMillis: Long
        get() = startInclusive.toEpochMilli()

    val endExclusiveEpochMillis: Long
        get() = endExclusive.toEpochMilli()

    fun contains(instant: Instant): Boolean {
        return !instant.isBefore(startInclusive) && instant.isBefore(endExclusive)
    }

    fun containsEpochMillis(epochMillis: Long): Boolean {
        return contains(Instant.ofEpochMilli(epochMillis))
    }

    companion object {
        fun ofLocalDate(date: LocalDate, zoneId: ZoneId): TimeRange {
            return ofLocalDates(
                startDateInclusive = date,
                endDateInclusive = date,
                zoneId = zoneId
            )
        }

        fun ofLocalDates(
            startDateInclusive: LocalDate,
            endDateInclusive: LocalDate,
            zoneId: ZoneId
        ): TimeRange {
            require(!endDateInclusive.isBefore(startDateInclusive)) {
                "endDateInclusive must not be before startDateInclusive"
            }
            return TimeRange(
                startInclusive = TimeConversions.startOfLocalDate(startDateInclusive, zoneId),
                endExclusive = TimeConversions.startOfLocalDate(endDateInclusive.plusDays(1), zoneId)
            )
        }

        fun currentLocalDay(clock: ClockProvider): TimeRange {
            val zoneId = clock.zoneId()
            val localDate = clock.instant().atZone(zoneId).toLocalDate()
            return ofLocalDate(localDate, zoneId)
        }
    }
}
