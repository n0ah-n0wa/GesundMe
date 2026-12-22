package com.n0wa.gesundme.feature.weightentry.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DateWheelSelectionTest {

    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun `changing month clamps day to the last valid day`() {
        val january31 = DateWheelSelection(year = 2026, month = 1, day = 31)

        val february = january31.withMonth(2, today)

        assertEquals(2, february.month)
        assertEquals(28, february.day)
    }

    @Test
    fun `leap year keeps 29 February`() {
        val leapDay = DateWheelSelection(year = 2024, month = 2, day = 29)

        assertEquals(29, leapDay.coerced(today).day)
        assertEquals(28, leapDay.withYear(2025, today).day)
    }

    @Test
    fun `future dates are coerced back to today`() {
        val future = DateWheelSelection(year = 2026, month = 6, day = 16).coerced(today)

        assertEquals(today, future.toLocalDate())
        assertFalse(DateWheelSelection.from(today, today).isAfter(today))
        assertTrue(DateWheelSelection(2026, 6, 16).isAfter(today))
    }

    @Test
    fun `confirm millis are local start of day`() {
        val selection = DateWheelSelection(year = 2026, month = 6, day = 10)

        assertEquals(
            LocalDate.of(2026, 6, 10).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selection.toStartOfDayMillis(ZoneOffset.UTC),
        )
    }

    @Test
    fun `epoch millis convert through the local zone without ofInstant`() {
        val epochMillis = LocalDate.of(2026, 6, 10)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val selection = DateWheelSelection.fromEpochMillis(epochMillis, ZoneOffset.UTC, today)

        assertEquals(DateWheelSelection(year = 2026, month = 6, day = 10), selection)
    }
}
