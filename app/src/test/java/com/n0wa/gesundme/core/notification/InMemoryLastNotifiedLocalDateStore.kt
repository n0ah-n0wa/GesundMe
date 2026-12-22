package com.n0wa.gesundme.core.notification

import java.time.LocalDate

class InMemoryLastNotifiedLocalDateStore : LastNotifiedLocalDateStore {
    private var stored: LocalDate? = null

    override suspend fun lastNotified(): LocalDate? = stored

    override suspend fun markNotified(date: LocalDate) {
        stored = date
    }

    fun clear() {
        stored = null
    }
}
