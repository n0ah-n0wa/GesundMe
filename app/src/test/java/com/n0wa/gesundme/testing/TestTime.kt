package com.n0wa.gesundme.testing

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * Deterministic epoch-millis fixtures for unit tests.
 * Production code does not yet inject a Clock; these values keep tests independent of wall time.
 */
object TestTime {
    val FIXED_INSTANT: Instant = Instant.parse("2026-06-15T12:00:00Z")
    val FIXED_EPOCH_MILLIS: Long = FIXED_INSTANT.toEpochMilli()

    fun utcEpochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 0,
        minute: Int = 0,
        second: Int = 0
    ): Long {
        return LocalDateTime.of(year, month, day, hour, minute, second)
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()
    }
}
