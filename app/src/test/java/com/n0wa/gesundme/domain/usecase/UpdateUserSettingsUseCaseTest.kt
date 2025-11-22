package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class UpdateUserSettingsUseCaseTest {

    private lateinit var repository: SettingsRepository
    private lateinit var useCase: UpdateUserSettingsUseCase

    @Before
    fun setup() {
        repository = mock()
        useCase = UpdateUserSettingsUseCase(repository)
    }

    @Test
    fun `invoke calls repository updateSettings with correct settings`() = runTest {
        // Given
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        useCase(settings)

        // Then
        verify(repository).updateSettings(settings)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun `invoke handles settings with LBS unit`() = runTest {
        // Given
        val settings = UserSettings(WeightUnit.LBS, 180)

        // When
        useCase(settings)

        // Then
        verify(repository).updateSettings(settings)
    }

    @Test
    fun `invoke handles different height values`() = runTest {
        // Given
        val settings1 = UserSettings(WeightUnit.KG, 150)
        val settings2 = UserSettings(WeightUnit.KG, 200)

        // When
        useCase(settings1)
        useCase(settings2)

        // Then
        verify(repository).updateSettings(settings1)
        verify(repository).updateSettings(settings2)
    }
}

