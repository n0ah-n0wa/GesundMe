package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class AddWeightEntryUseCaseTest {

    private lateinit var repository: WeightRepository
    private lateinit var useCase: AddWeightEntryUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = AddWeightEntryUseCase(repository)
    }

    @Test
    fun `invoke calls repository add with correct entry`() = runTest {
        // Given
        val entry = WeightEntry(
            id = 1L,
            timestamp = 1234567890L,
            weightKg = 70.5f
        )

        // When
        useCase(entry)

        // Then
        verify(repository).add(entry)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `invoke handles entry with zero id`() = runTest {
        // Given
        val entry = WeightEntry(
            id = 0L,
            timestamp = System.currentTimeMillis(),
            weightKg = 65.0f
        )

        // When
        useCase(entry)

        // Then
        verify(repository).add(entry)
    }
}

