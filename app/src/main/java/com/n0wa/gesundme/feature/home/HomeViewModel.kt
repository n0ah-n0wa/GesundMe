package com.n0wa.gesundme.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.feature.home.HomeUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val getUserSettings: GetUserSettingsUseCase,
    private val getWeightsForPeriod: GetWeightsForPeriodUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            // Load user settings
            launch {
                getUserSettings()
                    .catch { e ->
                        _uiState.update { it.copy(errorMessage = "Failed to load settings: ${e.message}") }
                    }
                    .collect { settings ->
                        _uiState.update { it.copy(userSettings = settings) }
                    }
            }

            // Load all entries for recent entries list
            launch {
                getWeightsForPeriod(0L, Long.MAX_VALUE)
                    .catch { e ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Failed to load entries: ${e.message}",
                            )
                        }
                    }
                    .collect { entries ->
                        val sortedEntries = entries.sortedByDescending { it.timestamp }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                lastWeightEntry = sortedEntries.firstOrNull(),
                                recentEntries = sortedEntries,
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
