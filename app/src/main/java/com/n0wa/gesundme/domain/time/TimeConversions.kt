package com.n0wa.gesundme.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Epoch-millis conversions. Persisted timestamps remain Unix epoch milliseconds.
 */
object TimeConversions {
    fun toInstant(epochMillis: Long): Instant = Instant.ofEpochMilli(epochMillis)

    fun toEpochMillis(instant: Instant): Long = instant.toEpochMilli()

    fun toLocalDateTime(epochMillis: Long, zoneId: ZoneId): LocalDateTime {
        return toInstant(epochMillis).atZone(zoneId).toLocalDateTime()
    }

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate {
        return toInstant(epochMillis).atZone(zoneId).toLocalDate()
    }

    fun toEpochMillis(localDateTime: LocalDateTime, zoneId: ZoneId): Long {
        return localDateTime.atZone(zoneId).toInstant().toEpochMilli()
    }

    fun startOfLocalDate(date: LocalDate, zoneId: ZoneId): Instant {
        return date.atStartOfDay(zoneId).toInstant()
    }
}
