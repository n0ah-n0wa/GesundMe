package com.n0wa.gesundme.presentation.screens.statistics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.presentation.components.WeightChart
import com.n0wa.gesundme.presentation.util.WeightFormatter
import com.n0wa.gesundme.presentation.viewmodel.StatisticsViewModel
import java.time.LocalDate

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    StatisticsScreenContent(
        uiState = uiState,
        onPeriodSelected = viewModel::selectPeriod,
        onCustomRangeConfirmed = viewModel::selectCustomRange
    )
}

@Composable
fun StatisticsScreenContent(
    uiState: StatisticsUiState,
    onPeriodSelected: (TimePeriod) -> Unit,
    onCustomRangeConfirmed: (LocalDate, LocalDate) -> Unit
) {
    var showCustomRangePicker by rememberSaveable { mutableStateOf(false) }
    val customRange = uiState.selectedRange as? StatisticsRangeSelection.Custom

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        PeriodSelector(
            selectedRange = uiState.selectedRange,
            onPeriodSelected = onPeriodSelected,
            onCustomSelected = { showCustomRangePicker = true }
        )

        customRange?.let { range ->
            Text(
                text = CustomRangeDates.formatRange(
                    range.startDateInclusive,
                    range.endDateInclusive
                ),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("statistics_custom_range_label")
            )
        }

        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            uiState.statistics?.let { statistics ->
                StatisticsCards(
                    statistics = statistics,
                    userSettings = uiState.userSettings
                )
            }

            if (uiState.isEmpty) {
                Text(
                    text = "No measurements in this period",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ChartCard(
                entries = uiState.entries,
                statistics = uiState.statistics,
                userSettings = uiState.userSettings,
                selectionResetKey = uiState.selectedRange
            )

            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }

    if (showCustomRangePicker) {
        CustomDateRangeDialog(
            today = uiState.today,
            initialStartDate = customRange?.startDateInclusive,
            initialEndDate = customRange?.endDateInclusive,
            onConfirm = { start, end ->
                showCustomRangePicker = false
                onCustomRangeConfirmed(start, end)
            },
            onCancel = { showCustomRangePicker = false }
        )
    }
}

@Composable
private fun PeriodSelector(
    selectedRange: StatisticsRangeSelection,
    onPeriodSelected: (TimePeriod) -> Unit,
    onCustomSelected: () -> Unit
) {
    val selectedPeriod = (selectedRange as? StatisticsRangeSelection.Predefined)?.period
    val customSelected = selectedRange is StatisticsRangeSelection.Custom

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Period",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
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
                    modifier = Modifier.testTag(period.testTag)
                )
            }
            FilterChip(
                selected = customSelected,
                onClick = onCustomSelected,
                label = {
                    Text(
                        text = "Custom",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("statistics_period_custom")
            )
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
                value = formatOptionalWeight(statistics.minWeight, userSettings),
                modifier = Modifier.weight(1f)
            )
            StatisticCard(
                title = "Max",
                value = formatOptionalWeight(statistics.maxWeight, userSettings),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatisticCard(
                title = "Average",
                value = formatOptionalWeight(statistics.averageWeight, userSettings),
                modifier = Modifier.weight(1f)
            )
            StatisticCard(
                title = "BMI",
                value = statistics.bmi?.let {
                    String.format(java.util.Locale.getDefault(), "%.1f", it)
                } ?: "N/A",
                modifier = Modifier.weight(1f)
            )
        }
        StatisticCard(
            title = "Change vs Previous Period",
            value = statistics.weightChange?.let {
                WeightFormatter.formatWeightChange(it, userSettings)
            } ?: "N/A",
            modifier = Modifier.fillMaxWidth()
        )
        StatisticCard(
            title = "Total Change",
            value = statistics.totalChange?.let {
                WeightFormatter.formatWeightChange(it, userSettings)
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
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    selectionResetKey: Any?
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
                modifier = Modifier.fillMaxSize(),
                selectionResetKey = selectionResetKey
            )
        }
    }
}

private fun formatOptionalWeight(
    weightKg: Float?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
): String {
    return weightKg?.let { WeightFormatter.formatWeight(it, userSettings) } ?: "N/A"
}

private val TimePeriod.displayName: String
    get() = when (this) {
        TimePeriod.DAY -> "Day"
        TimePeriod.WEEK -> "Week"
        TimePeriod.MONTH -> "Month"
        TimePeriod.SIX_MONTHS -> "6 Months"
        TimePeriod.YEAR -> "Year"
        TimePeriod.MAX -> "Max"
    }

private val TimePeriod.testTag: String
    get() = when (this) {
        TimePeriod.DAY -> "statistics_period_day"
        TimePeriod.WEEK -> "statistics_period_week"
        TimePeriod.MONTH -> "statistics_period_month"
        TimePeriod.SIX_MONTHS -> "statistics_period_six_months"
        TimePeriod.YEAR -> "statistics_period_year"
        TimePeriod.MAX -> "statistics_period_max"
    }
