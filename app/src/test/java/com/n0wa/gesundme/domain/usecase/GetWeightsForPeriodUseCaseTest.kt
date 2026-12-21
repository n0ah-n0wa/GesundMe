package com.n0wa.gesundme.domain.usecase

import app.cash.turbine.test
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class GetWeightsForPeriodUseCaseTest {

    private lateinit var repository: WeightRepository
    private lateinit var useCase: GetWeightsForPeriodUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = GetWeightsForPeriodUseCase(repository)
    }

    @Test
    fun `invoke returns flow from repository getByPeriod`() = runTest {
        // Given
        val startTime = 1000L
        val endTime = 2000L
        val entries = listOf(
            WeightEntry(1L, 1500L, 70.5f),
            WeightEntry(2L, 1800L, 71.0f),
        )
        whenever(repository.getByPeriod(startTime, endTime)).thenReturn(flowOf(entries))

        // When
        val result = useCase(startTime, endTime)

        // Then
        result.test {
            assertEquals(entries, awaitItem())
            awaitComplete()
        }
        verify(repository).getByPeriod(startTime, endTime)
    }

    @Test
    fun `invoke returns empty list when no entries in period`() = runTest {
        // Given
        val startTime = 1000L
        val endTime = 2000L
        whenever(repository.getByPeriod(startTime, endTime)).thenReturn(flowOf(emptyList()))

        // When
        val result = useCase(startTime, endTime)

        // Then
        result.test {
            assertEquals(emptyList<WeightEntry>(), awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `invoke handles multiple flow emissions`() = runTest {
        // Given
        val startTime = 1000L
        val endTime = 2000L
        val entries1 = listOf(WeightEntry(1L, 1500L, 70.5f))
        val entries2 = listOf(
            WeightEntry(1L, 1500L, 70.5f),
            WeightEntry(2L, 1800L, 71.0f),
        )
        whenever(repository.getByPeriod(startTime, endTime))
            .thenReturn(flowOf(entries1, entries2))

        // When
        val result = useCase(startTime, endTime)

        // Then
        result.test {
            assertEquals(entries1, awaitItem())
            assertEquals(entries2, awaitItem())
            awaitComplete()
        }
    }
}
