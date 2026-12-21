package com.n0wa.gesundme.testing

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeWeightRepositoryTest {

    @Test
    fun `add preserves canonical kilograms and epoch millis`() = runTest {
        val repository = FakeWeightRepository()
        val entry = TestData.weightEntry(
            id = 0L,
            timestamp = TestTime.FIXED_EPOCH_MILLIS,
            weightKg = 81.4f,
        )

        repository.add(entry)

        repository.getAll().test {
            val stored = awaitItem().single()
            assertEquals(81.4f, stored.weightKg)
            assertEquals(TestTime.FIXED_EPOCH_MILLIS, stored.timestamp)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
