package com.n0wa.gesundme.domain.time

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderOccurrenceCalculatorTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun `selects today's local time when it is still ahead`() {
        val now = localInstant(LocalDateTime.of(2026, 6, 15, 8, 30), berlin)

        val next = ReminderOccurrenceCalculator.nextOccurrence(
            now = now,
            zoneId = berlin,
            hour = 9,
            minute = 0
        )

        assertEquals(localInstant(LocalDateTime.of(2026, 6, 15, 9, 0), berlin), next)
    }

    @Test
    fun `selects the next local date when today's time has already passed`() {
        val now = localInstant(LocalDateTime.of(2026, 6, 15, 9, 0), berlin)

        val next = ReminderOccurrenceCalculator.nextOccurrence(
            now = now,
            zoneId = berlin,
            hour = 9,
            minute = 0
        )

        assertEquals(localInstant(LocalDateTime.of(2026, 6, 16, 9, 0), berlin), next)
    }

    @Test
    fun `interprets hour and minute in the supplied zone rather than UTC`() {
        val now = localInstant(LocalDateTime.of(2026, 6, 15, 8, 0), newYork)

        val next = ReminderOccurrenceCalculator.nextOccurrence(
            now = now,
            zoneId = newYork,
            hour = 9,
            minute = 15
        )

        assertEquals(localInstant(LocalDateTime.of(2026, 6, 15, 9, 15), newYork), next)
    }

    @Test
    fun `next occurrence after a handled alarm uses the local calendar across spring DST`() {
        val handledAt = localInstant(LocalDateTime.of(2026, 3, 7, 9, 0), newYork)

        val next = ReminderOccurrenceCalculator.nextOccurrence(
            now = handledAt,
            zoneId = newYork,
            hour = 9,
            minute = 0
        )

        assertEquals(localInstant(LocalDateTime.of(2026, 3, 8, 9, 0), newYork), next)
        assertEquals(Duration.ofHours(23), Duration.between(handledAt, next))
    }

    @Test
    fun `next occurrence after a handled alarm uses the local calendar across fall DST`() {
        val handledAt = localInstant(LocalDateTime.of(2026, 10, 31, 9, 0), newYork)

        val next = ReminderOccurrenceCalculator.nextOccurrence(
            now = handledAt,
            zoneId = newYork,
            hour = 9,
            minute = 0
        )

        assertEquals(localInstant(LocalDateTime.of(2026, 11, 1, 9, 0), newYork), next)
        assertEquals(Duration.ofHours(25), Duration.between(handledAt, next))
    }

    private fun localInstant(dateTime: LocalDateTime, zoneId: ZoneId): Instant {
        return dateTime.atZone(zoneId).toInstant()
    }
}
