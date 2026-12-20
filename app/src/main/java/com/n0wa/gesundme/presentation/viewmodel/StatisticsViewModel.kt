package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.time.CustomDateRangeResult
import com.n0wa.gesundme.domain.time.DateTimeRangeCalculator
import com.n0wa.gesundme.domain.time.TimeRange
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsRangeSelection
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val useCases: UseCases,
    private val rangeCalculator: DateTimeRangeCalculator
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        StatisticsUiState(
            isLoading = true,
            today = rangeCalculator.today()
        )
    )
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    private val streamRequest = MutableStateFlow(
        StreamRequest(
            selection = StatisticsRangeSelection.Predefined(TimePeriod.MONTH)
        )
    )

    init {
        viewModelScope.launch {
            streamRequest
                .flatMapLatest { request -> observeRange(request.selection) }
                .collect { state ->
                    _uiState.value = state
                }
        }
    }

    fun selectPeriod(period: TimePeriod) {
        streamRequest.update { current ->
            current.copy(
                selection = StatisticsRangeSelection.Predefined(period),
                refreshId = current.refreshId + 1
            )
        }
    }

    fun selectCustomRange(startDateInclusive: LocalDate, endDateInclusive: LocalDate) {
        streamRequest.update { current ->
            current.copy(
                selection = StatisticsRangeSelection.Custom(
                    startDateInclusive = startDateInclusive,
                    endDateInclusive = endDateInclusive
                ),
                refreshId = current.refreshId + 1
            )
        }
    }

    fun refresh() {
        streamRequest.update { current ->
            current.copy(refreshId = current.refreshId + 1)
        }
    }

    private fun observeRange(selection: StatisticsRangeSelection): Flow<StatisticsUiState> {
        return flow {
            emit(loadingState(selection))
            emitAll(queryRange(selection))
        }
    }

    private fun queryRange(selection: StatisticsRangeSelection): Flow<StatisticsUiState> {
        return when (val resolved = resolve(selection)) {
            is ResolvedRange.Invalid -> flowOf(
                loadingState(selection).copy(
                    isLoading = false,
                    errorMessage = resolved.message
                )
            )
            is ResolvedRange.Valid -> {
                val previousFlow = resolved.previous?.let { previous ->
                    useCases.getWeightsForPeriod(
                        previous.startInclusiveEpochMillis,
                        previous.endExclusiveEpochMillis
                    )
                } ?: flowOf(emptyList())

                combine(
                    useCases.getWeightsForPeriod(
                        resolved.current.startInclusiveEpochMillis,
                        resolved.current.endExclusiveEpochMillis
                    ),
                    previousFlow,
                    useCases.getUserSettings()
                ) { entries, previousEntries, settings ->
                    try {
                        val statistics = useCases.calculateStatistics(
                            entries = entries,
                            settings = settings,
                            previousPeriodEntries = if (resolved.previous == null) {
                                null
                            } else {
                                previousEntries
                            }
                        )
                        StatisticsUiState(
                            isLoading = false,
                            selectedRange = selection,
                            selectedPeriod = selectedPeriodFor(selection),
                            entries = entries.sortedWith(
                                compareBy({ it.timestamp }, { it.id })
                            ),
                            previousPeriodEntries = previousEntries,
                            statistics = statistics,
                            userSettings = settings,
                            errorMessage = null,
                            today = rangeCalculator.today()
                        )
                    } catch (e: Exception) {
                        StatisticsUiState(
                            isLoading = false,
                            selectedRange = selection,
                            selectedPeriod = selectedPeriodFor(selection),
                            entries = entries.sortedWith(
                                compareBy({ it.timestamp }, { it.id })
                            ),
                            previousPeriodEntries = previousEntries,
                            statistics = null,
                            userSettings = settings,
                            errorMessage = "Failed to calculate statistics: ${e.message}",
                            today = rangeCalculator.today()
                        )
                    }
                }.catch { e ->
                    emit(
                        loadingState(selection).copy(
                            isLoading = false,
                            errorMessage = "Failed to load statistics: ${e.message}"
                        )
                    )
                }
            }
        }
    }

    private fun resolve(selection: StatisticsRangeSelection): ResolvedRange {
        return when (selection) {
            is StatisticsRangeSelection.Predefined -> {
                val ranges = rangeCalculator.predefined(selection.period)
                ResolvedRange.Valid(current = ranges.current, previous = ranges.previous)
            }
            is StatisticsRangeSelection.Custom -> {
                when (
                    val result = rangeCalculator.custom(
                        selection.startDateInclusive,
                        selection.endDateInclusive
                    )
                ) {
                    is CustomDateRangeResult.Valid -> ResolvedRange.Valid(
                        current = result.current,
                        previous = result.previous
                    )
                    is CustomDateRangeResult.Invalid -> ResolvedRange.Invalid(
                        message = when (result.reason) {
                            CustomDateRangeResult.Reason.END_BEFORE_START ->
                                "Custom range end date must not be before the start date"
                            CustomDateRangeResult.Reason.FUTURE_END_DATE ->
                                "Custom range cannot end in the future"
                        }
                    )
                }
            }
        }
    }

    private fun loadingState(selection: StatisticsRangeSelection): StatisticsUiState {
        return StatisticsUiState(
            isLoading = true,
            selectedRange = selection,
            selectedPeriod = selectedPeriodFor(selection),
            entries = emptyList(),
            previousPeriodEntries = emptyList(),
            statistics = null,
            userSettings = _uiState.value.userSettings,
            errorMessage = null,
            today = rangeCalculator.today()
        )
    }

    private fun selectedPeriodFor(selection: StatisticsRangeSelection): TimePeriod {
        return when (selection) {
            is StatisticsRangeSelection.Predefined -> selection.period
            is StatisticsRangeSelection.Custom -> _uiState.value.selectedPeriod
        }
    }

    private data class StreamRequest(
        val selection: StatisticsRangeSelection,
        val refreshId: Int = 0
    )

    private sealed class ResolvedRange {
        data class Valid(
            val current: TimeRange,
            val previous: TimeRange?
        ) : ResolvedRange()

        data class Invalid(
            val message: String
        ) : ResolvedRange()
    }
}
