package com.n0wa.gesundme.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Next local wall-clock occurrence of a daily reminder.
 *
 * The result is always strictly after [now]. If today's configured time has
 * already arrived or passed, the next local calendar date is used. Callers
 * must not add a fixed 24 hours, because DST can make a local day 23 or 25
 * hours long.
 */
object ReminderOccurrenceCalculator {
    fun nextOccurrence(
        now: Instant,
        zoneId: ZoneId,
        hour: Int,
        minute: Int
    ): Instant {
        require(hour in 0..23) { "hour must be in 0..23" }
        require(minute in 0..59) { "minute must be in 0..59" }

        val localNow = now.atZone(zoneId)
        val reminderTime = LocalTime.of(hour, minute)
        val todayCandidate = localNow.toLocalDate()
            .atTime(reminderTime)
            .atZone(zoneId)
            .toInstant()

        if (todayCandidate.isAfter(now)) {
            return todayCandidate
        }

        val nextDate: LocalDate = localNow.toLocalDate().plusDays(1)
        return nextDate
            .atTime(reminderTime)
            .atZone(zoneId)
            .toInstant()
    }
}
