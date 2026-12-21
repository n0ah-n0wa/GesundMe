package com.n0wa.gesundme.core.time

import com.n0wa.gesundme.testing.FixedClockProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class TimeRangeTest {

    @Test
    fun `timezone conversion preserves local wall time and epoch millis`() {
        val zone = ZoneId.of("America/New_York")
        val local = LocalDateTime.of(2026, 6, 15, 8, 30)
        val epochMillis = TimeConversions.toEpochMillis(local, zone)

        assertEquals(local, TimeConversions.toLocalDateTime(epochMillis, zone))
        assertEquals(epochMillis, TimeConversions.toEpochMillis(TimeConversions.toInstant(epochMillis)))
        assertEquals(
            LocalDateTime.of(2026, 6, 15, 12, 30),
            TimeConversions.toLocalDateTime(epochMillis, ZoneOffset.UTC),
        )
    }

    @Test
    fun `local midnight belongs to the new local date and previous millis do not`() {
        val zone = ZoneId.of("Europe/Berlin")
        val date = LocalDate.of(2026, 6, 15)
        val range = TimeRange.ofLocalDate(date, zone)
        val midnight = TimeConversions.startOfLocalDate(date, zone)
        val previousMillis = midnight.toEpochMilli() - 1L

        assertEquals(date, TimeConversions.toLocalDate(midnight.toEpochMilli(), zone))
        assertEquals(LocalDate.of(2026, 6, 14), TimeConversions.toLocalDate(previousMillis, zone))
        assertTrue(range.contains(midnight))
        assertFalse(range.containsEpochMillis(previousMillis))
        assertFalse(range.contains(range.endExclusive))
        assertEquals(
            TimeConversions.startOfLocalDate(date.plusDays(1), zone),
            range.endExclusive,
        )
    }

    @Test
    fun `spring DST transition uses a 23 hour local day ending at next midnight`() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 8)
        val range = TimeRange.ofLocalDate(date, zone)

        assertEquals(Duration.ofHours(23), Duration.between(range.startInclusive, range.endExclusive))
        assertEquals(
            LocalDateTime.of(2026, 3, 9, 0, 0),
            range.endExclusive.atZone(zone).toLocalDateTime(),
        )
        assertTrue(range.contains(Instant.parse("2026-03-08T06:30:00Z")))
        assertFalse(range.contains(range.endExclusive))
    }

    @Test
    fun `autumn DST transition uses a 25 hour local day ending at next midnight`() {
        val zone = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 11, 1)
        val range = TimeRange.ofLocalDate(date, zone)

        assertEquals(Duration.ofHours(25), Duration.between(range.startInclusive, range.endExclusive))
        assertEquals(
            LocalDateTime.of(2026, 11, 2, 0, 0),
            range.endExclusive.atZone(zone).toLocalDateTime(),
        )
        assertTrue(range.containsEpochMillis(range.endExclusiveEpochMillis - 1L))
        assertFalse(range.containsEpochMillis(range.endExclusiveEpochMillis))
    }

    @Test
    fun `leap day local range ends at the start of 1 March`() {
        val zone = ZoneId.of("UTC")
        val leapDay = LocalDate.of(2024, 2, 29)
        val range = TimeRange.ofLocalDate(leapDay, zone)

        assertEquals(Instant.parse("2024-02-29T00:00:00Z"), range.startInclusive)
        assertEquals(Instant.parse("2024-03-01T00:00:00Z"), range.endExclusive)
        assertTrue(range.contains(Instant.parse("2024-02-29T23:59:59.999Z")))
        assertFalse(range.contains(Instant.parse("2024-03-01T00:00:00Z")))
    }

    @Test
    fun `epoch millis round trip through instant and local date time`() {
        val zone = ZoneId.of("Pacific/Auckland")
        val original = Instant.parse("2024-02-29T12:34:56.789Z").toEpochMilli()
        val restoredInstant = TimeConversions.toInstant(original)
        val local = TimeConversions.toLocalDateTime(original, zone)
        val roundTrip = TimeConversions.toEpochMillis(local, zone)

        assertEquals(original, restoredInstant.toEpochMilli())
        assertEquals(original, roundTrip)
        assertEquals(LocalDate.of(2024, 3, 1), TimeConversions.toLocalDate(original, zone))
    }

    @Test
    fun `fixed clock makes current local day deterministic`() {
        val zone = ZoneId.of("America/New_York")
        val clock = FixedClockProvider(
            instant = Instant.parse("2026-06-15T03:15:00Z"),
            zoneId = zone,
        )

        val range = TimeRange.currentLocalDay(clock)

        assertEquals(LocalDate.of(2026, 6, 14), clock.instant().atZone(zone).toLocalDate())
        assertEquals(TimeRange.ofLocalDate(LocalDate.of(2026, 6, 14), zone), range)
        assertTrue(range.contains(clock.instant()))
    }

    @Test
    fun `inclusive local date span ends at the following local midnight`() {
        val zone = ZoneId.of("Europe/Berlin")
        val range = TimeRange.ofLocalDates(
            startDateInclusive = LocalDate.of(2026, 12, 5),
            endDateInclusive = LocalDate.of(2026, 12, 20),
            zoneId = zone,
        )

        assertEquals(
            TimeConversions.startOfLocalDate(LocalDate.of(2026, 12, 5), zone),
            range.startInclusive,
        )
        assertEquals(
            TimeConversions.startOfLocalDate(LocalDate.of(2026, 12, 21), zone),
            range.endExclusive,
        )
        assertTrue(
            range.contains(
                TimeConversions.toInstant(
                    TimeConversions.toEpochMillis(LocalDateTime.of(2026, 12, 20, 23, 59, 59), zone),
                ),
            ),
        )
        assertFalse(range.contains(range.endExclusive))
    }
}
