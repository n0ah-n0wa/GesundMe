package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class UpdateWeightEntryUseCaseTest {

    private lateinit var repository: WeightRepository
    private lateinit var useCase: UpdateWeightEntryUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = UpdateWeightEntryUseCase(repository)
    }

    @Test
    fun `invoke calls repository update with correct entry`() = runTest {
        // Given
        val entry = WeightEntry(
            id = 1L,
            timestamp = 1234567890L,
            weightKg = 75.0f,
        )

        // When
        useCase(entry)

        // Then
        verify(repository).update(entry)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `invoke handles updated weight value`() = runTest {
        // Given
        val originalEntry = WeightEntry(
            id = 1L,
            timestamp = 1234567890L,
            weightKg = 70.0f,
        )
        val updatedEntry = originalEntry.copy(weightKg = 72.5f)

        // When
        useCase(updatedEntry)

        // Then
        verify(repository).update(updatedEntry)
    }
}
