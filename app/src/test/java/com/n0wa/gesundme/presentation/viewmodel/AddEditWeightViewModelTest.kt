package com.n0wa.gesundme.presentation.viewmodel

import app.cash.turbine.test
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import com.n0wa.gesundme.domain.measurement.MeasurementInput
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import com.n0wa.gesundme.presentation.screens.add_edit_weight.AddEditWeightUiEvent
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FakeWeightRepository
import com.n0wa.gesundme.testing.MainDispatcherRule
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import androidx.lifecycle.ViewModelStore

@OptIn(ExperimentalCoroutinesApi::class)
class AddEditWeightViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var weightRepository: FakeWeightRepository
    private lateinit var viewModel: AddEditWeightViewModel
    private val viewModelStore = ViewModelStore()

    @Before
    fun setup() {
        weightRepository = FakeWeightRepository()
        viewModel = createViewModel()
        fillValidForm(viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `save does not emit Saved before persistence completes`() = runTest {
        val barrier = CompletableDeferred<Unit>()
        weightRepository.persistBarrier = barrier

        viewModel.events.test {
            viewModel.saveEntry()

            expectNoEvents()
            assertTrue(weightRepository.snapshot().isEmpty())
            assertEquals(1, weightRepository.addCalls)

            barrier.complete(Unit)

            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            assertEquals(1, weightRepository.snapshot().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `successful save emits exactly one Saved event`() = runTest {
        viewModel.events.test {
            viewModel.saveEntry()

            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            expectNoEvents()
            assertEquals(1, weightRepository.snapshot().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `failed save emits no Saved event and leaves a visible error`() = runTest {
        weightRepository.persistFailure = IllegalStateException("disk full")

        viewModel.events.test {
            viewModel.saveEntry()

            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isSaveEnabled)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("disk full"))
        assertTrue(weightRepository.snapshot().isEmpty())
        assertNull(state.successMessage)
    }

    @Test
    fun `duplicate save taps do not create duplicate entries`() = runTest {
        val barrier = CompletableDeferred<Unit>()
        weightRepository.persistBarrier = barrier

        viewModel.events.test {
            viewModel.saveEntry()
            viewModel.saveEntry()
            viewModel.saveEntry()

            assertEquals(1, weightRepository.addCalls)
            barrier.complete(Unit)

            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            expectNoEvents()
            assertEquals(1, weightRepository.snapshot().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit save preserves existing id and emits Saved after update`() = runTest {
        val existing = TestData.weightEntry(
            id = 42L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8, 30),
            weightKg = 70.0f
        )
        weightRepository = FakeWeightRepository(listOf(existing))
        viewModelStore.clear()
        viewModel = createViewModel()
        viewModel.loadEntryForEdit(existing.id)
        fillValidForm(viewModel, weight = "71.5")

        viewModel.events.test {
            viewModel.saveEntry()

            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val stored = weightRepository.snapshot().single()
        assertEquals(42L, stored.id)
        assertEquals(71.5f, stored.weightKg)
        assertEquals(1, weightRepository.updateCalls)
        assertEquals(0, weightRepository.addCalls)
    }

    @Test
    fun `metric create stores the entered kilogram value`() = runTest {
        fillValidForm(viewModel, weight = "70.5")

        viewModel.events.test {
            viewModel.saveEntry()
            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        assertEquals(70.5f, weightRepository.snapshot().single().weightKg)
    }

    @Test
    fun `imperial create stores pounds converted to kilograms once`() = runTest {
        recreateViewModel(TestData.userSettings(weightUnit = WeightUnit.LBS))
        fillValidForm(viewModel, weight = "154.3")

        viewModel.events.test {
            viewModel.saveEntry()
            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val storedKg = weightRepository.snapshot().single().weightKg
        val expectedKg = MeasurementConversions.displayWeightToKilograms(
            displayWeight = 154.3,
            system = com.n0wa.gesundme.domain.model.MeasurementSystem.IMPERIAL
        )!!.toFloat()
        assertEquals(expectedKg, storedKg, 0.0001f)
        assertTrue(storedKg < 100f)
    }

    @Test
    fun `metric edit populates kilograms and unchanged save preserves storage`() = runTest {
        val existing = TestData.weightEntry(
            id = 7L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8, 30),
            weightKg = 70.0f
        )
        weightRepository = FakeWeightRepository(listOf(existing))
        recreateViewModel()
        viewModel.loadEntryForEdit(existing.id)

        assertEquals(70.0, MeasurementInput.parsePositiveWeight(viewModel.uiState.value.weight)!!, 0.0)

        viewModel.events.test {
            viewModel.saveEntry()
            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val stored = weightRepository.snapshot().single()
        assertEquals(70.0f, stored.weightKg)
        assertEquals(7L, stored.id)
        assertEquals(0, weightRepository.addCalls)
        assertEquals(1, weightRepository.updateCalls)
    }

    @Test
    fun `imperial edit of a kilogram record populates pounds and unchanged save preserves kilograms`() = runTest {
        val existing = TestData.weightEntry(
            id = 11L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8, 30),
            weightKg = 70.0f
        )
        weightRepository = FakeWeightRepository(listOf(existing))
        recreateViewModel(TestData.userSettings(weightUnit = WeightUnit.LBS))
        viewModel.loadEntryForEdit(existing.id)

        val displayed = MeasurementInput.parsePositiveWeight(viewModel.uiState.value.weight)!!
        val expectedPounds = MeasurementInput.parsePositiveWeight(
            MeasurementInput.formatDecimal(
                MeasurementConversions.kilogramsToPounds(70.0)!!,
                fractionDigits = MeasurementConversions.DISPLAY_FRACTION_DIGITS
            )!!
        )!!
        assertEquals(expectedPounds, displayed, 0.0)
        assertEquals(70.0f, weightRepository.snapshot().single().weightKg)

        viewModel.events.test {
            viewModel.saveEntry()
            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val stored = weightRepository.snapshot().single()
        assertEquals(70.0f, stored.weightKg)
        assertEquals(11L, stored.id)
        assertEquals(1, weightRepository.updateCalls)
    }

    @Test
    fun `imperial edit can change a pre-existing kilogram record using pounds input`() = runTest {
        val existing = TestData.weightEntry(
            id = 15L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8, 30),
            weightKg = 70.0f
        )
        weightRepository = FakeWeightRepository(listOf(existing))
        recreateViewModel(TestData.userSettings(weightUnit = WeightUnit.LBS))
        viewModel.loadEntryForEdit(existing.id)
        viewModel.updateWeight("160,0")

        viewModel.events.test {
            viewModel.saveEntry()
            assertEquals(AddEditWeightUiEvent.Saved, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }

        val expectedKg = MeasurementConversions.poundsToKilograms(160.0)!!.toFloat()
        val stored = weightRepository.snapshot().single()
        assertEquals(expectedKg, stored.weightKg, 0.0001f)
        assertEquals(15L, stored.id)
    }

    private fun recreateViewModel(
        settings: UserSettings = TestData.userSettings()
    ) {
        viewModelStore.clear()
        viewModel = createViewModel(settings)
        fillValidForm(viewModel)
    }

    private fun createViewModel(
        settings: UserSettings = TestData.userSettings()
    ): AddEditWeightViewModel {
        val settingsRepository = FakeSettingsRepository(settings)
        val viewModel = AddEditWeightViewModel(
            UseCases(
                addWeightEntry = AddWeightEntryUseCase(weightRepository),
                updateWeightEntry = UpdateWeightEntryUseCase(weightRepository),
                deleteWeightEntry = DeleteWeightEntryUseCase(weightRepository),
                getWeightsForPeriod = GetWeightsForPeriodUseCase(weightRepository),
                calculateStatistics = CalculateStatisticsUseCase(),
                getUserSettings = GetUserSettingsUseCase(settingsRepository),
                updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
                validateWeightEntry = ValidateWeightEntryUseCase()
            )
        )
        viewModelStore.put(viewModel.hashCode().toString(), viewModel)
        return viewModel
    }

    private fun fillValidForm(
        viewModel: AddEditWeightViewModel,
        weight: String = "70.5"
    ) {
        viewModel.updateDate(TestTime.utcEpochMillis(2026, 6, 15))
        viewModel.updateTimeString("08:30")
        viewModel.updateWeight(weight)
    }
}
