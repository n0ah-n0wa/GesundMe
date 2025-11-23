package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val useCases: UseCases
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        loadUserSettings()
        loadStatisticsForPeriod(TimePeriod.MONTH)
    }

    private fun loadUserSettings() {
        viewModelScope.launch {
            useCases.getUserSettings()
                .catch { e ->
                    _uiState.update { it.copy(errorMessage = "Failed to load settings: ${e.message}") }
                }
                .collect { settings ->
                    _uiState.update { it.copy(userSettings = settings) }
                }
        }
    }

    fun selectPeriod(period: TimePeriod) {
        _uiState.update { it.copy(selectedPeriod = period) }
        loadStatisticsForPeriod(period)
    }

    private fun loadStatisticsForPeriod(period: TimePeriod) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val (startTime, endTime) = getPeriodTimeRange(period)
            val (previousStartTime, previousEndTime) = getPreviousPeriodTimeRange(period)

            combine(
                useCases.getWeightsForPeriod(startTime, endTime),
                useCases.getWeightsForPeriod(previousStartTime, previousEndTime)
            ) { entries, previousEntries ->
                val settings = _uiState.value.userSettings
                if (settings != null) {
                    try {
                        val statistics = useCases.calculateStatistics(
                            entries = entries,
                            settings = settings,
                            previousPeriodEntries = previousEntries
                        )
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                entries = entries.sortedBy { it.timestamp },
                                previousPeriodEntries = previousEntries,
                                statistics = statistics
                            )
                        }
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Failed to calculate statistics: ${e.message}",
                                entries = entries.sortedBy { it.timestamp },
                                previousPeriodEntries = previousEntries
                            )
                        }
                    }
                } else {
                    // If settings are not loaded yet, show entries but no statistics
                    _uiState.update { 
                        it.copy(
                            isLoading = false,
                            entries = entries.sortedBy { it.timestamp },
                            previousPeriodEntries = previousEntries,
                            statistics = null
                        )
                    }
                }
            }
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Failed to load statistics: ${e.message}"
                        )
                    }
                }
                .collect {}
        }
    }

    private fun getPeriodTimeRange(period: TimePeriod): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis
        
        when (period) {
            TimePeriod.DAY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimePeriod.WEEK -> {
                calendar.add(Calendar.DAY_OF_YEAR, -7)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimePeriod.MONTH -> {
                calendar.add(Calendar.MONTH, -1)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimePeriod.SIX_MONTHS -> {
                calendar.add(Calendar.MONTH, -6)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimePeriod.YEAR -> {
                calendar.add(Calendar.YEAR, -1)
                calendar.set(Calendar.DAY_OF_YEAR, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
        }
        
        val startTime = calendar.timeInMillis
        return Pair(startTime, endTime)
    }

    private fun getPreviousPeriodTimeRange(period: TimePeriod): Pair<Long, Long> {
        val calendar = Calendar.getInstance()
        val endTime = calendar.timeInMillis
        
        when (period) {
            TimePeriod.DAY -> {
                calendar.add(Calendar.DAY_OF_YEAR, -1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val startTime = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_YEAR, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 23)
                calendar.set(Calendar.MINUTE, 59)
                calendar.set(Calendar.SECOND, 59)
                calendar.set(Calendar.MILLISECOND, 999)
                return Pair(startTime, calendar.timeInMillis)
            }
            TimePeriod.WEEK -> {
                calendar.add(Calendar.DAY_OF_YEAR, -14)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val startTime = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_YEAR, 7)
                return Pair(startTime, calendar.timeInMillis)
            }
            TimePeriod.MONTH -> {
                calendar.add(Calendar.MONTH, -2)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val startTime = calendar.timeInMillis
                calendar.add(Calendar.MONTH, 1)
                return Pair(startTime, calendar.timeInMillis)
            }
            TimePeriod.SIX_MONTHS -> {
                calendar.add(Calendar.MONTH, -12)
                calendar.set(Calendar.DAY_OF_MONTH, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val startTime = calendar.timeInMillis
                calendar.add(Calendar.MONTH, 6)
                return Pair(startTime, calendar.timeInMillis)
            }
            TimePeriod.YEAR -> {
                calendar.add(Calendar.YEAR, -2)
                calendar.set(Calendar.DAY_OF_YEAR, 1)
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
                val startTime = calendar.timeInMillis
                calendar.add(Calendar.YEAR, 1)
                return Pair(startTime, calendar.timeInMillis)
            }
        }
    }

    fun refresh() {
        loadStatisticsForPeriod(_uiState.value.selectedPeriod)
    }
}

