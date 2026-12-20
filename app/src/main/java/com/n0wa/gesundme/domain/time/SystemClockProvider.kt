package com.n0wa.gesundme.domain.time

import java.time.Instant
import java.time.ZoneId

class SystemClockProvider : ClockProvider {
    override fun instant(): Instant = Instant.now()

    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}
