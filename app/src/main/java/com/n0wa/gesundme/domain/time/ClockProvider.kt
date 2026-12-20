package com.n0wa.gesundme.domain.time

import java.time.Instant
import java.time.ZoneId

/**
 * Injectable clock for deterministic time calculations.
 *
 * Production implementations must resolve [zoneId] with [ZoneId.systemDefault]
 * at evaluation time rather than caching a zone from construction.
 */
interface ClockProvider {
    fun instant(): Instant

    fun zoneId(): ZoneId

    fun epochMillis(): Long = instant().toEpochMilli()
}
