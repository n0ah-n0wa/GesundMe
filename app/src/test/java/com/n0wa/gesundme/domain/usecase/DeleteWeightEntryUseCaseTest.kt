package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class DeleteWeightEntryUseCaseTest {

    private lateinit var repository: WeightRepository
    private lateinit var useCase: DeleteWeightEntryUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = DeleteWeightEntryUseCase(repository)
    }

    @Test
    fun `invoke calls repository delete with correct id`() = runTest {
        // Given
        val entryId = 1L

        // When
        useCase(entryId)

        // Then
        verify(repository).delete(entryId)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `invoke handles different entry ids`() = runTest {
        // Given
        val entryId1 = 1L
        val entryId2 = 999L

        // When
        useCase(entryId1)
        useCase(entryId2)

        // Then
        verify(repository).delete(entryId1)
        verify(repository).delete(entryId2)
    }
}

