package com.n0wa.gesundme.presentation.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.presentation.util.DateFormatter
import com.patrykandpatrick.vico.compose.axis.horizontal.bottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.startAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.chart.line.lineSpec
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.axis.AxisPosition
import com.patrykandpatrick.vico.core.axis.formatter.AxisValueFormatter
import com.patrykandpatrick.vico.core.entry.entryModelOf
import com.patrykandpatrick.vico.core.entry.entryOf
import java.util.Locale

@Composable
fun WeightChart(
    entries: List<WeightEntry>,
    statistics: WeightStatistics?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) {
        return
    }

    // Ensure we have at least one entry (already checked above, but extra safety)
    val sortedEntries = entries.sortedBy { it.timestamp }
    
    // For single entry, we can still show the chart, but skip average line
    val hasMultipleEntries = sortedEntries.size > 1
    val weightUnit = userSettings?.weightUnit ?: WeightUnit.KG
    
    // Convert entries to chart data
    val chartEntries = sortedEntries.mapIndexed { index, entry ->
        val weight = when (weightUnit) {
            WeightUnit.LBS -> entry.weightKg * 2.20462f
            WeightUnit.KG -> entry.weightKg
        }
        entryOf(index.toFloat(), weight)
    }

    val chartModel = entryModelOf(chartEntries)

    // Create average line entries
    val averageWeight = statistics?.averageWeight ?: 0f
    val averageWeightDisplay = when (weightUnit) {
        WeightUnit.LBS -> averageWeight * 2.20462f
        WeightUnit.KG -> averageWeight
    }
    val averageLineEntries = sortedEntries.indices.map { index ->
        entryOf(index.toFloat(), averageWeightDisplay)
    }

    // Weight formatter for Y-axis
    val weightFormatter = AxisValueFormatter<AxisPosition.Vertical.Start> { value, _ ->
        String.format(Locale.getDefault(), "%.1f", value)
    }

    // Date formatter for X-axis
    val dateAxisFormatter = AxisValueFormatter<AxisPosition.Horizontal.Bottom> { value, _ ->
        val index = value.toInt()
        if (index >= 0 && index < sortedEntries.size) {
            // Use DateFormatter for consistency, but format for chart (shorter format)
            DateFormatter.formatDateShort(sortedEntries[index].timestamp)
        } else {
            ""
        }
    }

    // Combine main line and average line into single chart
    // Only show average line if we have multiple entries and statistics
    val combinedChartModel = if (statistics != null && hasMultipleEntries) {
        entryModelOf(
            chartEntries, // Main weight line (series 0)
            averageLineEntries // Average line (series 1)
        )
    } else {
        chartModel
    }

    ProvideChartStyle {
        Chart(
            chart = lineChart(
                lines = listOf(
                    // Main weight line
                    lineSpec(
                        lineColor = MaterialTheme.colorScheme.primary,
                        lineThickness = 3.dp,
                        pointSize = 6.dp
                    ),
                    // Average dashed line (only if statistics available and multiple entries)
                    if (statistics != null && hasMultipleEntries) {
                        lineSpec(
                            lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            lineThickness = 2.dp,
                            pointSize = 0.dp
                        )
                    } else null
                ).filterNotNull(),
                spacing = 8.dp
            ),
            model = combinedChartModel,
            startAxis = startAxis(
                valueFormatter = weightFormatter,
                guideline = null,
                tick = null,
                axis = null
            ),
            bottomAxis = bottomAxis(
                valueFormatter = dateAxisFormatter,
                guideline = null,
                tick = null,
                axis = null
            ),
            modifier = modifier.fillMaxSize().padding(16.dp)
        )
    }
}

