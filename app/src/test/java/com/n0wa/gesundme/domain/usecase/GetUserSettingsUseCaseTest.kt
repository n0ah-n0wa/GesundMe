package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.repository.SettingsRepository
import app.cash.turbine.test
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class GetUserSettingsUseCaseTest {

    private lateinit var repository: SettingsRepository
    private lateinit var useCase: GetUserSettingsUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = GetUserSettingsUseCase(repository)
    }

    @Test
    fun `invoke returns flow from repository getSettings`() = runTest {
        // Given
        val settings = UserSettings(WeightUnit.KG, 170)
        whenever(repository.getSettings()).thenReturn(flowOf(settings))

        // When
        val result = useCase()

        // Then
        result.test {
            assertEquals(settings, awaitItem())
            awaitComplete()
        }
        verify(repository).getSettings()
    }

    @Test
    fun `invoke handles settings with LBS unit`() = runTest {
        // Given
        val settings = UserSettings(WeightUnit.LBS, 180)
        whenever(repository.getSettings()).thenReturn(flowOf(settings))

        // When
        val result = useCase()

        // Then
        result.test {
            val item = awaitItem()
            assertEquals(WeightUnit.LBS, item.weightUnit)
            assertEquals(180, item.heightCm)
            awaitComplete()
        }
    }

    @Test
    fun `invoke handles multiple flow emissions`() = runTest {
        // Given
        val settings1 = UserSettings(WeightUnit.KG, 170)
        val settings2 = UserSettings(WeightUnit.LBS, 170)
        whenever(repository.getSettings()).thenReturn(flowOf(settings1, settings2))

        // When
        val result = useCase()

        // Then
        result.test {
            assertEquals(settings1, awaitItem())
            assertEquals(settings2, awaitItem())
            awaitComplete()
        }
    }
}

