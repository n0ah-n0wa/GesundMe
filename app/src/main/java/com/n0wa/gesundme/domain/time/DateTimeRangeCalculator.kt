package com.n0wa.gesundme.domain.time

import com.n0wa.gesundme.domain.model.TimePeriod
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/**
 * Period-boundary calculator using [ClockProvider] and half-open [TimeRange]s.
 *
 * Documented semantics:
 * - DAY: `[local start of today, now]`, queried as `[start, now + 1 ms)`.
 * - WEEK: rolling 7 local calendar days ending now.
 * - MONTH: rolling 1 calendar month ending now.
 * - SIX_MONTHS: rolling 6 calendar months ending now.
 * - YEAR: rolling 1 calendar year ending now.
 * - MAX: all stored entries; no previous comparison.
 * - Custom ranges use inclusive local dates converted to
 *   `[start of start date, start of day after end date)`.
 *
 * Previous ranges are immediately adjacent and non-overlapping:
 * - DAY compares against the previous full local calendar day.
 * - WEEK/MONTH/SIX_MONTHS/YEAR use the same rolling calendar duration immediately before the current start.
 * - Custom ranges compare against the immediately preceding local dates of equal date count.
 *
 * Persisted timestamps are epoch milliseconds, so a range that ends at `now` uses
 * `endExclusive = now + 1 ms` to include an entry stored at `now` without a 23:59:59.999 hack.
 */
class DateTimeRangeCalculator @Inject constructor(
    private val clock: ClockProvider
) {
    fun today(): LocalDate {
        return clock.instant().atZone(clock.zoneId()).toLocalDate()
    }

    fun predefined(period: TimePeriod): PeriodRanges {
        val zoneId = clock.zoneId()
        val now = clock.instant()
        val nowZoned = now.atZone(zoneId)
        val today = nowZoned.toLocalDate()

        return when (period) {
            TimePeriod.DAY -> {
                val currentStart = TimeConversions.startOfLocalDate(today, zoneId)
                PeriodRanges(
                    current = endingAtNow(currentStart, now),
                    previous = TimeRange.ofLocalDate(today.minusDays(1), zoneId)
                )
            }
            TimePeriod.WEEK -> rolling(nowZoned.minusDays(7).toInstant(), now, ChronoUnit.DAYS, 7)
            TimePeriod.MONTH -> rolling(nowZoned.minusMonths(1).toInstant(), now, ChronoUnit.MONTHS, 1)
            TimePeriod.SIX_MONTHS -> rolling(nowZoned.minusMonths(6).toInstant(), now, ChronoUnit.MONTHS, 6)
            TimePeriod.YEAR -> rolling(nowZoned.minusYears(1).toInstant(), now, ChronoUnit.YEARS, 1)
            TimePeriod.MAX -> PeriodRanges(
                current = TimeRange(
                    startInclusive = Instant.EPOCH,
                    endExclusive = Instant.ofEpochMilli(Long.MAX_VALUE)
                ),
                previous = null
            )
        }
    }

    fun custom(startDate: LocalDate, endDate: LocalDate): CustomDateRangeResult {
        if (endDate.isBefore(startDate)) {
            return CustomDateRangeResult.Invalid(CustomDateRangeResult.Reason.END_BEFORE_START)
        }
        val today = clock.instant().atZone(clock.zoneId()).toLocalDate()
        if (endDate.isAfter(today)) {
            return CustomDateRangeResult.Invalid(CustomDateRangeResult.Reason.FUTURE_END_DATE)
        }

        val zoneId = clock.zoneId()
        val current = TimeRange.ofLocalDates(startDate, endDate, zoneId)
        val dayCount = ChronoUnit.DAYS.between(startDate, endDate) + 1
        val previousEnd = startDate.minusDays(1)
        val previousStart = previousEnd.minusDays(dayCount - 1)
        return CustomDateRangeResult.Valid(
            current = current,
            previous = TimeRange.ofLocalDates(previousStart, previousEnd, zoneId)
        )
    }

    private fun rolling(
        currentStart: Instant,
        now: Instant,
        unit: ChronoUnit,
        amount: Long
    ): PeriodRanges {
        val zoneId = clock.zoneId()
        val previousStart = currentStart.atZone(zoneId).minus(amount, unit).toInstant()
        return PeriodRanges(
            current = endingAtNow(currentStart, now),
            previous = TimeRange(
                startInclusive = previousStart,
                endExclusive = currentStart
            )
        )
    }

    private fun endingAtNow(startInclusive: Instant, now: Instant): TimeRange {
        return TimeRange(
            startInclusive = startInclusive,
            endExclusive = now.plusMillis(1)
        )
    }
}

data class PeriodRanges(
    val current: TimeRange,
    val previous: TimeRange?
)

sealed class CustomDateRangeResult {
    data class Valid(
        val current: TimeRange,
        val previous: TimeRange
    ) : CustomDateRangeResult()

    data class Invalid(
        val reason: Reason
    ) : CustomDateRangeResult()

    enum class Reason {
        END_BEFORE_START,
        FUTURE_END_DATE
    }
}
