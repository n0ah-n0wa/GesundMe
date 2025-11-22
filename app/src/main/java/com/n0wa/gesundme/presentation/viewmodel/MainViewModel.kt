package com.n0wa.gesundme.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.di.UseCases
import com.n0wa.gesundme.presentation.screens.main.MainUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val useCases: UseCases
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            // Load user settings
            launch {
                useCases.getUserSettings()
                    .catch { e ->
                        _uiState.update { it.copy(errorMessage = "Failed to load settings: ${e.message}") }
                    }
                    .collect { settings ->
                        _uiState.update { it.copy(userSettings = settings) }
                    }
            }

            // Load recent entries (last 7 days) for mini-chart
            launch {
                val calendar = Calendar.getInstance()
                val endTime = calendar.timeInMillis
                calendar.add(Calendar.DAY_OF_YEAR, -7)
                val startTime = calendar.timeInMillis

                useCases.getWeightsForPeriod(startTime, endTime)
                    .catch { e ->
                        _uiState.update { 
                            it.copy(
                                isLoading = false,
                                errorMessage = "Failed to load entries: ${e.message}"
                            )
                        }
                    }
                    .collect { entries ->
                        val sortedEntries = entries.sortedByDescending { it.timestamp }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                lastWeightEntry = sortedEntries.firstOrNull(),
                                recentEntries = sortedEntries
                            )
                        }
                    }
            }
        }
    }

    fun refresh() {
        loadData()
    }
}

