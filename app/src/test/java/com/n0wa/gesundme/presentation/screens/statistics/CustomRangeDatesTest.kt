package com.n0wa.gesundme.presentation.screens.statistics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class CustomRangeDatesTest {

    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun `utc picker millis round trip to the same local calendar date`() {
        val date = LocalDate.of(2026, 6, 12)
        val millis = CustomRangeDates.localDateToUtcMillis(date)

        assertEquals(date, CustomRangeDates.utcMillisToLocalDate(millis))
    }

    @Test
    fun `validation rejects inverted and future ranges`() {
        assertEquals(
            CustomRangeDates.END_BEFORE_START_MESSAGE,
            CustomRangeDates.validationMessage(
                startDate = LocalDate.of(2026, 6, 15),
                endDate = LocalDate.of(2026, 6, 10),
                today = today
            )
        )
        assertEquals(
            CustomRangeDates.FUTURE_END_MESSAGE,
            CustomRangeDates.validationMessage(
                startDate = LocalDate.of(2026, 6, 15),
                endDate = LocalDate.of(2026, 6, 16),
                today = today
            )
        )
        assertNull(
            CustomRangeDates.validationMessage(
                startDate = LocalDate.of(2026, 6, 12),
                endDate = LocalDate.of(2026, 6, 15),
                today = today
            )
        )
    }

    @Test
    fun `locale aware range label uses inclusive start and end dates`() {
        assertEquals(
            "Jun 12, 2026 – Jun 15, 2026",
            CustomRangeDates.formatRange(
                startDate = LocalDate.of(2026, 6, 12),
                endDate = LocalDate.of(2026, 6, 15),
                locale = Locale.US
            )
        )
    }
}
