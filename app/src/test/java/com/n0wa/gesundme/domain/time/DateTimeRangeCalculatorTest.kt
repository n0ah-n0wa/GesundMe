package com.n0wa.gesundme.domain.time

import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.testing.FixedClockProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class DateTimeRangeCalculatorTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun `now at midnight starts the current day and compares with the previous local day`() {
        val calculator = calculatorAt(LocalDateTime.of(2026, 6, 15, 0, 0), berlin)
        val ranges = calculator.predefined(TimePeriod.DAY)
        val midnight = localInstant(LocalDateTime.of(2026, 6, 15, 0, 0), berlin)

        assertEquals(midnight, ranges.current.startInclusive)
        assertEquals(midnight.plusMillis(1), ranges.current.endExclusive)
        assertTrue(ranges.current.contains(midnight))
        assertEquals(TimeRange.ofLocalDate(LocalDate.of(2026, 6, 14), berlin), ranges.previous)
        assertAdjacentNonOverlapping(ranges)
    }

    @Test
    fun `month rolling range handles 29 30 and 31 day month ends`() {
        assertEquals(
            localInstant(LocalDateTime.of(2026, 2, 28, 12, 0), berlin),
            calculatorAt(LocalDateTime.of(2026, 3, 31, 12, 0), berlin)
                .predefined(TimePeriod.MONTH).current.startInclusive
        )
        assertEquals(
            localInstant(LocalDateTime.of(2026, 3, 30, 9, 15), berlin),
            calculatorAt(LocalDateTime.of(2026, 4, 30, 9, 15), berlin)
                .predefined(TimePeriod.MONTH).current.startInclusive
        )
        assertEquals(
            localInstant(LocalDateTime.of(2024, 2, 29, 8, 0), berlin),
            calculatorAt(LocalDateTime.of(2024, 3, 31, 8, 0), berlin)
                .predefined(TimePeriod.MONTH).current.startInclusive
        )
    }

    @Test
    fun `leap day and year end rolling ranges stay calendar aware`() {
        val leapDay = calculatorAt(LocalDateTime.of(2024, 2, 29, 18, 0), berlin)
        val yearEnd = calculatorAt(LocalDateTime.of(2026, 1, 1, 0, 30), berlin)

        assertEquals(
            localInstant(LocalDateTime.of(2023, 2, 28, 18, 0), berlin),
            leapDay.predefined(TimePeriod.YEAR).current.startInclusive
        )
        assertEquals(
            localInstant(LocalDateTime.of(2025, 1, 1, 0, 30), berlin),
            yearEnd.predefined(TimePeriod.YEAR).current.startInclusive
        )
        assertEquals(
            LocalDate.of(2025, 12, 31),
            TimeConversions.toLocalDate(
                yearEnd.predefined(TimePeriod.DAY).previous!!.startInclusiveEpochMillis,
                berlin
            )
        )
    }

    @Test
    fun `DST boundaries keep previous ranges adjacent and non overlapping`() {
        val spring = calculatorAt(LocalDateTime.of(2026, 3, 8, 12, 0), newYork)
        val autumn = calculatorAt(LocalDateTime.of(2026, 11, 1, 12, 0), newYork)

        val springDay = spring.predefined(TimePeriod.DAY)
        val autumnWeek = autumn.predefined(TimePeriod.WEEK)

        assertEquals(TimeRange.ofLocalDate(LocalDate.of(2026, 3, 7), newYork), springDay.previous)
        assertAdjacentNonOverlapping(springDay)
        assertAdjacentNonOverlapping(autumnWeek)
        assertEquals(springDay.current.startInclusive, springDay.previous!!.endExclusive)
        assertEquals(autumnWeek.current.startInclusive, autumnWeek.previous!!.endExclusive)
    }

    @Test
    fun `custom one day and multi day ranges use next local midnight and preceding equal date count`() {
        val calculator = calculatorAt(LocalDateTime.of(2026, 12, 20, 16, 0), berlin)

        val oneDay = calculator.custom(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 20))
            as CustomDateRangeResult.Valid
        val multiDay = calculator.custom(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 20))
            as CustomDateRangeResult.Valid

        assertEquals(TimeRange.ofLocalDate(LocalDate.of(2026, 12, 20), berlin), oneDay.current)
        assertEquals(TimeRange.ofLocalDate(LocalDate.of(2026, 12, 19), berlin), oneDay.previous)
        assertEquals(
            TimeRange.ofLocalDates(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 20), berlin),
            multiDay.current
        )
        assertEquals(
            TimeRange.ofLocalDates(LocalDate.of(2026, 11, 19), LocalDate.of(2026, 12, 4), berlin),
            multiDay.previous
        )
        assertEquals(oneDay.current.startInclusive, oneDay.previous.endExclusive)
        assertEquals(multiDay.current.startInclusive, multiDay.previous.endExclusive)
        assertFalse(oneDay.previous.contains(oneDay.current.startInclusive))
        assertFalse(multiDay.previous.contains(multiDay.current.startInclusive))
    }

    @Test
    fun `custom ranges reject inverted order and future end dates`() {
        val calculator = calculatorAt(LocalDateTime.of(2026, 12, 20, 16, 0), berlin)

        val inverted = calculator.custom(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 19))
        val future = calculator.custom(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 21))

        assertEquals(
            CustomDateRangeResult.Invalid(CustomDateRangeResult.Reason.END_BEFORE_START),
            inverted
        )
        assertEquals(
            CustomDateRangeResult.Invalid(CustomDateRangeResult.Reason.FUTURE_END_DATE),
            future
        )
    }

    @Test
    fun `max has no previous comparison and week previous matches rolling duration`() {
        val calculator = calculatorAt(LocalDateTime.of(2026, 6, 15, 12, 0), berlin)
        val max = calculator.predefined(TimePeriod.MAX)
        val week = calculator.predefined(TimePeriod.WEEK)

        assertNull(max.previous)
        assertTrue(max.current.contains(clockInstant(LocalDateTime.of(2026, 6, 15, 12, 0), berlin)))
        assertEquals(
            localInstant(LocalDateTime.of(2026, 6, 8, 12, 0), berlin),
            week.current.startInclusive
        )
        assertEquals(week.current.startInclusive, week.previous!!.endExclusive)
        assertEquals(
            localInstant(LocalDateTime.of(2026, 6, 1, 12, 0), berlin),
            week.previous!!.startInclusive
        )
        assertAdjacentNonOverlapping(week)
        assertNotNull(week.previous)
    }

    private fun calculatorAt(localDateTime: LocalDateTime, zoneId: ZoneId): DateTimeRangeCalculator {
        return DateTimeRangeCalculator(
            FixedClockProvider(
                instant = clockInstant(localDateTime, zoneId),
                zoneId = zoneId
            )
        )
    }

    private fun clockInstant(localDateTime: LocalDateTime, zoneId: ZoneId): Instant {
        return localDateTime.atZone(zoneId).toInstant()
    }

    private fun localInstant(localDateTime: LocalDateTime, zoneId: ZoneId): Instant {
        return clockInstant(localDateTime, zoneId)
    }

    private fun assertAdjacentNonOverlapping(ranges: PeriodRanges) {
        val previous = ranges.previous ?: return
        assertEquals(ranges.current.startInclusive, previous.endExclusive)
        assertFalse(previous.contains(ranges.current.startInclusive))
        assertTrue(previous.endExclusiveEpochMillis <= ranges.current.startInclusiveEpochMillis)
    }
}
