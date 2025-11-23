package com.n0wa.gesundme.presentation.screens.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.presentation.components.WeightChart
import com.n0wa.gesundme.presentation.util.DateFormatter
import com.n0wa.gesundme.presentation.util.WeightFormatter
import com.n0wa.gesundme.presentation.viewmodel.StatisticsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    onBackClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text("Statistics") },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
                        Text("Back")
                    }
                },
                actions = {
                    TextButton(onClick = onSettingsClick) {
                        Text("Settings")
                    }
                }
            )
        }
    ) { paddingValues ->
        StatisticsScreenContent(
            uiState = uiState,
            onPeriodSelected = viewModel::selectPeriod,
            modifier = Modifier.padding(paddingValues)
        )
    }
}

@Composable
private fun StatisticsScreenContent(
    uiState: StatisticsUiState,
    onPeriodSelected: (TimePeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.isLoading && uiState.statistics == null) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            // Period Selector
            PeriodSelector(
                selectedPeriod = uiState.selectedPeriod,
                onPeriodSelected = onPeriodSelected
            )

            // Statistics Cards
            uiState.statistics?.let { statistics ->
                StatisticsCards(
                    statistics = statistics,
                    userSettings = uiState.userSettings
                )
            }

            // Chart
            ChartCard(
                entries = uiState.entries,
                statistics = uiState.statistics,
                userSettings = uiState.userSettings
            )

            // Error Message
            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun PeriodSelector(
    selectedPeriod: TimePeriod,
    onPeriodSelected: (TimePeriod) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Period",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimePeriod.values().forEach { period ->
                FilterChip(
                    selected = selectedPeriod == period,
                    onClick = { onPeriodSelected(period) },
                    label = { 
                        Text(
                            text = period.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatisticsCards(
    statistics: com.n0wa.gesundme.domain.model.WeightStatistics,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatisticCard(
                title = "Min",
                value = WeightFormatter.formatWeight(statistics.minWeight, userSettings?.weightUnit),
                modifier = Modifier.weight(1f)
            )
            StatisticCard(
                title = "Max",
                value = WeightFormatter.formatWeight(statistics.maxWeight, userSettings?.weightUnit),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatisticCard(
                title = "Average",
                value = WeightFormatter.formatWeight(statistics.averageWeight, userSettings?.weightUnit),
                modifier = Modifier.weight(1f)
            )
            StatisticCard(
                title = "BMI",
                value = String.format(java.util.Locale.getDefault(), "%.1f", statistics.bmi),
                modifier = Modifier.weight(1f)
            )
        }
        StatisticCard(
            title = "Change vs Previous Period",
            value = statistics.weightChange?.let { 
                WeightFormatter.formatWeightChange(it, userSettings?.weightUnit) 
            } ?: "N/A",
            modifier = Modifier.fillMaxWidth()
        )
        StatisticCard(
            title = "Total Change",
            value = statistics.averageWeightChange?.let { 
                WeightFormatter.formatWeightChange(it, userSettings?.weightUnit) 
            } ?: "N/A",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StatisticCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ChartCard(
    entries: List<com.n0wa.gesundme.domain.model.WeightEntry>,
    statistics: com.n0wa.gesundme.domain.model.WeightStatistics?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No data for chart",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            WeightChart(
                entries = entries,
                statistics = statistics,
                userSettings = userSettings,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private val TimePeriod.displayName: String
    get() = when (this) {
        TimePeriod.DAY -> "Day"
        TimePeriod.WEEK -> "Week"
        TimePeriod.MONTH -> "Month"
        TimePeriod.SIX_MONTHS -> "6 Months"
        TimePeriod.YEAR -> "Year"
    }

