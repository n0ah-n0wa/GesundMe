package com.n0wa.gesundme.core.time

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

    fun toLocalDateTime(epochMillis: Long, zoneId: ZoneId): LocalDateTime = toInstant(epochMillis).atZone(zoneId).toLocalDateTime()

    fun toLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate = toInstant(epochMillis).atZone(zoneId).toLocalDate()

    fun toEpochMillis(localDateTime: LocalDateTime, zoneId: ZoneId): Long = localDateTime.atZone(zoneId).toInstant().toEpochMilli()

    fun startOfLocalDate(date: LocalDate, zoneId: ZoneId): Instant = date.atStartOfDay(zoneId).toInstant()
}
