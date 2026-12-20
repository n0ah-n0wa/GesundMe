package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FakeWeightRepository
import com.n0wa.gesundme.testing.MainDispatcherRule
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var settingsRepository: FakeSettingsRepository
    private lateinit var reminderGateway: FakeReminderGateway
    private lateinit var viewModel: SettingsViewModel
    private val viewModelStore = ViewModelStore()

    @Before
    fun setup() {
        settingsRepository = FakeSettingsRepository(
            TestData.userSettings(
                heightCm = 170,
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 45,
                privacyEnabled = true
            )
        )
        reminderGateway = FakeReminderGateway()
        viewModel = createViewModel()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `switching to imperial and back without height edits preserves canonical height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        assertEquals(MeasurementSystem.IMPERIAL, viewModel.uiState.value.measurementSystem)
        assertEquals(170, viewModel.uiState.value.heightCm)
        assertTrue(viewModel.uiState.value.heightFeetInput.isNotBlank())
        assertTrue(viewModel.uiState.value.heightInchesInput.isNotBlank())

        viewModel.saveSettings()
        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(MeasurementSystem.IMPERIAL, settingsRepository.snapshot().measurementSystem)

        viewModel.updateMeasurementSystem(MeasurementSystem.METRIC)
        viewModel.saveSettings()
        val stored = settingsRepository.snapshot()
        assertEquals(170, stored.heightCm)
        assertEquals(MeasurementSystem.METRIC, stored.measurementSystem)
        assertEquals(WeightUnit.KG, stored.weightUnit)
    }

    @Test
    fun `saving changed metric height persists centimetres`() = runTest {
        viewModel.updateHeightInput("182")
        viewModel.saveSettings()

        assertEquals(182, settingsRepository.snapshot().heightCm)
        assertEquals("Settings successfully saved", viewModel.uiState.value.successMessage)
    }

    @Test
    fun `saving changed imperial height converts feet and inches to centimetres`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightFeetInput("5")
        viewModel.updateHeightInchesInput("10")
        viewModel.saveSettings()

        val stored = settingsRepository.snapshot()
        assertEquals(178, stored.heightCm)
        assertEquals(MeasurementSystem.IMPERIAL, stored.measurementSystem)
        assertEquals(WeightUnit.LBS, stored.weightUnit)
    }

    @Test
    fun `invalid inches block save and keep stored height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightInchesInput("nope")
        viewModel.saveSettings()

        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(HeightSettingsForm.IMPERIAL_INVALID_ERROR, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isSaveEnabled)
    }

    @Test
    fun `boundary metric heights 1 and 300 can be saved`() = runTest {
        viewModel.updateHeightInput("1")
        viewModel.saveSettings()
        assertEquals(1, settingsRepository.snapshot().heightCm)

        viewModel.updateHeightInput("300")
        viewModel.saveSettings()
        assertEquals(300, settingsRepository.snapshot().heightCm)
    }

    @Test
    fun `out of range metric height is rejected`() = runTest {
        viewModel.updateHeightInput("301")
        viewModel.saveSettings()

        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertEquals(HeightSettingsForm.METRIC_SAVE_ERROR, viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `saving measurement system keeps reminder and privacy values`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.saveSettings()

        val stored = settingsRepository.snapshot()
        assertTrue(stored.reminderEnabled)
        assertEquals(21, stored.reminderHour)
        assertEquals(45, stored.reminderMinute)
        assertTrue(stored.privacyEnabled)
        assertEquals(170, stored.heightCm)
    }

    @Test
    fun `reloading settings after save restores imperial system and canonical height`() = runTest {
        viewModel.updateMeasurementSystem(MeasurementSystem.IMPERIAL)
        viewModel.updateHeightFeetInput("5")
        viewModel.updateHeightInchesInput("10")
        viewModel.saveSettings()

        viewModelStore.clear()
        viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals(MeasurementSystem.IMPERIAL, state.measurementSystem)
        assertEquals(178, state.heightCm)
        assertEquals("5", state.heightFeetInput)
        assertTrue(state.reminderEnabled)
        assertTrue(state.privacyEnabled)
    }

    private fun createViewModel(): SettingsViewModel {
        val weightRepository = FakeWeightRepository()
        val viewModel = SettingsViewModel(
            useCases = UseCases(
                addWeightEntry = AddWeightEntryUseCase(weightRepository),
                updateWeightEntry = UpdateWeightEntryUseCase(weightRepository),
                deleteWeightEntry = DeleteWeightEntryUseCase(weightRepository),
                getWeightsForPeriod = GetWeightsForPeriodUseCase(weightRepository),
                calculateStatistics = CalculateStatisticsUseCase(),
                getUserSettings = GetUserSettingsUseCase(settingsRepository),
                updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
                validateWeightEntry = ValidateWeightEntryUseCase()
            ),
            reminderGateway = reminderGateway
        )
        viewModelStore.put(viewModel.hashCode().toString(), viewModel)
        return viewModel
    }
}
