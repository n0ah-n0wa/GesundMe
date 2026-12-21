package com.n0wa.gesundme.presentation.screens.statistics

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.n0wa.gesundme.ui.theme.GesundMeElevation
import com.n0wa.gesundme.ui.theme.GesundMeSpacing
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
            .padding(GesundMeSpacing.Medium)
            .verticalScroll(rememberScrollState())
            .testTag("statistics_screen"),
        verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Medium)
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
                selectionResetKey = uiState.selectedRange,
                selectedRange = uiState.selectedRange
            )

            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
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
            modifier = Modifier.padding(bottom = GesundMeSpacing.Small)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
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
                    modifier = Modifier
                        .heightIn(min = GesundMeSpacing.MinTouchTarget)
                        .testTag(period.testTag)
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
                modifier = Modifier
                    .heightIn(min = GesundMeSpacing.MinTouchTarget)
                    .testTag("statistics_period_custom")
            )
        }
    }
}

@Composable
private fun StatisticsCards(
    statistics: com.n0wa.gesundme.domain.model.WeightStatistics,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 400.dp
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
        ) {
            StatisticPair(
                stacked = stacked,
                firstTitle = "Min",
                firstValue = formatOptionalWeight(statistics.minWeight, userSettings),
                firstTag = "statistics_card_min",
                secondTitle = "Max",
                secondValue = formatOptionalWeight(statistics.maxWeight, userSettings),
                secondTag = "statistics_card_max"
            )
            StatisticPair(
                stacked = stacked,
                firstTitle = "Average",
                firstValue = formatOptionalWeight(statistics.averageWeight, userSettings),
                firstTag = "statistics_card_average",
                secondTitle = "BMI",
                secondValue = statistics.bmi?.let {
                    String.format(java.util.Locale.getDefault(), "%.1f", it)
                } ?: "N/A",
                secondTag = "statistics_card_bmi"
            )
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
}

@Composable
private fun StatisticPair(
    stacked: Boolean,
    firstTitle: String,
    firstValue: String,
    firstTag: String,
    secondTitle: String,
    secondValue: String,
    secondTag: String
) {
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)) {
            StatisticCard(
                title = firstTitle,
                value = firstValue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(firstTag)
            )
            StatisticCard(
                title = secondTitle,
                value = secondValue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(secondTag)
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GesundMeSpacing.Small)
        ) {
            StatisticCard(
                title = firstTitle,
                value = firstValue,
                modifier = Modifier
                    .weight(1f)
                    .testTag(firstTag)
            )
            StatisticCard(
                title = secondTitle,
                value = secondValue,
                modifier = Modifier
                    .weight(1f)
                    .testTag(secondTag)
            )
        }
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
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(GesundMeSpacing.ExtraSmall))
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
    selectionResetKey: Any?,
    selectedRange: StatisticsRangeSelection
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(GesundMeSpacing.Medium),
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
                selectionResetKey = selectionResetKey,
                selectedPeriod = (selectedRange as? StatisticsRangeSelection.Predefined)?.period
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
