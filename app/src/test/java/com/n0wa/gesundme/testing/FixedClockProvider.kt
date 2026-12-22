package com.n0wa.gesundme.testing

import com.n0wa.gesundme.core.time.ClockProvider
import java.time.Instant
import java.time.ZoneId

class FixedClockProvider(private val instant: Instant, private val zoneId: ZoneId) : ClockProvider {
    override fun instant(): Instant = instant

    override fun zoneId(): ZoneId = zoneId
}
