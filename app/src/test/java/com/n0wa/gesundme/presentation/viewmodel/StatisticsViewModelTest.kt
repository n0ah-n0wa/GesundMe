package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModelStore
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
import com.n0wa.gesundme.domain.time.DateTimeRangeCalculator
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import com.n0wa.gesundme.testing.DelayedWeightRepository
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FakeWeightRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.MainDispatcherRule
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsRangeSelection
import com.n0wa.gesundme.testing.TestTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(dispatcher)

    private val viewModelStore = ViewModelStore()
    private val clock = FixedClockProvider(TestTime.FIXED_INSTANT, ZoneOffset.UTC)
    private val rangeCalculator = DateTimeRangeCalculator(clock)

    private val todayEntry = TestData.weightEntry(
        id = 1L,
        timestamp = TestTime.utcEpochMillis(2026, 6, 15, 10),
        weightKg = 71.0f
    )
    private val weekEntry = TestData.weightEntry(
        id = 2L,
        timestamp = TestTime.utcEpochMillis(2026, 6, 12, 10),
        weightKg = 72.0f
    )
    private val monthEntry = TestData.weightEntry(
        id = 3L,
        timestamp = TestTime.utcEpochMillis(2026, 5, 26, 10),
        weightKg = 80.0f
    )
    private val yearEntry = TestData.weightEntry(
        id = 4L,
        timestamp = TestTime.utcEpochMillis(2025, 11, 27, 10),
        weightKg = 90.0f
    )

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `initial month load publishes data state`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            entries = listOf(todayEntry, weekEntry, monthEntry, yearEntry)
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals(TimePeriod.MONTH, state.selectedPeriod)
        assertEquals(listOf(monthEntry, weekEntry, todayEntry), state.entries)
        assertEquals(80.0f, state.statistics?.maxWeight)
        assertNotNull(state.userSettings)
    }

    @Test
    fun `empty period keeps unavailable metrics and empty entries`() = runTest(dispatcher) {
        val viewModel = createViewModel(entries = emptyList())

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.entries.isEmpty())
        assertNull(state.statistics?.minWeight)
        assertNull(state.statistics?.bmi)
        assertNull(state.errorMessage)
    }

    @Test
    fun `repository failure publishes error state`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            weightRepository = FailingWeightRepository()
        )

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNotNull(state.errorMessage)
        assertTrue(state.errorMessage!!.contains("Failed to load statistics"))
    }

    @Test
    fun `switching period cancels the previous delayed range query`() = runTest(dispatcher) {
        val monthRange = rangeCalculator.predefined(TimePeriod.MONTH)
        val weekRange = rangeCalculator.predefined(TimePeriod.WEEK)
        val delayedRepository = DelayedWeightRepository(
            delegate = FakeWeightRepository(listOf(todayEntry, weekEntry, monthEntry, yearEntry)),
            delayMillisForRange = { start, _ ->
                if (start == monthRange.current.startInclusiveEpochMillis ||
                    start == monthRange.previous?.startInclusiveEpochMillis
                ) {
                    5_000L
                } else {
                    500L
                }
            }
        )
        val viewModel = createViewModel(weightRepository = delayedRepository)

        runCurrent()
        assertEquals(TimePeriod.MONTH, viewModel.uiState.value.selectedPeriod)
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.selectPeriod(TimePeriod.WEEK)
        runCurrent()

        assertEquals(TimePeriod.WEEK, viewModel.uiState.value.selectedPeriod)
        assertTrue(
            delayedRepository.cancelledCount(
                monthRange.current.startInclusiveEpochMillis,
                monthRange.current.endExclusiveEpochMillis
            ) >= 1
        )

        advanceTimeBy(500L)
        runCurrent()

        val weekState = viewModel.uiState.value
        assertEquals(TimePeriod.WEEK, weekState.selectedPeriod)
        assertFalse(weekState.isLoading)
        assertEquals(listOf(weekEntry, todayEntry), weekState.entries)
        assertEquals(72.0f, weekState.statistics?.maxWeight)

        advanceTimeBy(5_000L)
        advanceUntilIdle()

        val afterMonthDelay = viewModel.uiState.value
        assertEquals(TimePeriod.WEEK, afterMonthDelay.selectedPeriod)
        assertEquals(listOf(weekEntry, todayEntry), afterMonthDelay.entries)
        assertEquals(72.0f, afterMonthDelay.statistics?.maxWeight)
        assertEquals(
            0,
            delayedRepository.activeCount(
                monthRange.current.startInclusiveEpochMillis,
                monthRange.current.endExclusiveEpochMillis
            )
        )
        assertTrue(
            delayedRepository.activeCount(
                weekRange.current.startInclusiveEpochMillis,
                weekRange.current.endExclusiveEpochMillis
            ) >= 1
        )
    }

    @Test
    fun `rapid period selections never publish a stale range`() = runTest(dispatcher) {
        val delayedRepository = DelayedWeightRepository(
            delegate = FakeWeightRepository(listOf(todayEntry, weekEntry, monthEntry, yearEntry)),
            delayMillisForRange = { _, _ -> 1_000L }
        )
        val viewModel = createViewModel(weightRepository = delayedRepository)

        runCurrent()
        viewModel.selectPeriod(TimePeriod.DAY)
        viewModel.selectPeriod(TimePeriod.WEEK)
        viewModel.selectPeriod(TimePeriod.YEAR)
        runCurrent()

        assertEquals(TimePeriod.YEAR, viewModel.uiState.value.selectedPeriod)

        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(TimePeriod.YEAR, state.selectedPeriod)
        assertFalse(state.isLoading)
        assertEquals(listOf(yearEntry, monthEntry, weekEntry, todayEntry), state.entries)
        assertEquals(90.0f, state.statistics?.maxWeight)
        assertEquals(2, delayedRepository.activeQueryCount)
    }

    @Test
    fun `custom range selection replaces the predefined stream`() = runTest(dispatcher) {
        val viewModel = createViewModel(
            entries = listOf(todayEntry, weekEntry, monthEntry, yearEntry)
        )
        advanceUntilIdle()

        viewModel.selectCustomRange(
            startDateInclusive = LocalDate.of(2026, 6, 12),
            endDateInclusive = LocalDate.of(2026, 6, 15)
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(
            StatisticsRangeSelection.Custom(
                startDateInclusive = LocalDate.of(2026, 6, 12),
                endDateInclusive = LocalDate.of(2026, 6, 15)
            ),
            state.selectedRange
        )
        assertEquals(listOf(weekEntry, todayEntry), state.entries)
        assertEquals(72.0f, state.statistics?.maxWeight)
    }

    private fun createViewModel(
        entries: List<WeightEntry> = emptyList(),
        weightRepository: WeightRepository = FakeWeightRepository(entries),
        settingsRepository: SettingsRepository = FakeSettingsRepository(TestData.userSettings())
    ): StatisticsViewModel {
        val viewModel = StatisticsViewModel(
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
            rangeCalculator = rangeCalculator
        )
        viewModelStore.put(viewModel.hashCode().toString(), viewModel)
        return viewModel
    }

    private class FailingWeightRepository : WeightRepository {
        override suspend fun add(entry: WeightEntry) = Unit
        override suspend fun update(entry: WeightEntry) = Unit
        override suspend fun delete(id: Long) = Unit
        override fun getAll(): Flow<List<WeightEntry>> = flow { emit(emptyList()) }
        override fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntry>> = flow {
            throw IllegalStateException("repository unavailable")
        }
        override suspend fun getById(id: Long): WeightEntry? = null
        override suspend fun existsInRange(startInclusive: Long, endExclusive: Long): Boolean = false
    }
}
