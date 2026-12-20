package com.n0wa.gesundme.presentation.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.presentation.util.WeightFormatter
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
import kotlin.math.roundToInt

@Composable
fun WeightChart(
    entries: List<WeightEntry>,
    statistics: WeightStatistics?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    modifier: Modifier = Modifier,
    selectionResetKey: Any? = null
) {
    if (entries.isEmpty()) {
        return
    }

    // Ensure we have at least one entry (already checked above, but extra safety)
    val sortedEntries = entries.sortedBy { it.timestamp }
    
    // For single entry, we can still show the chart, but skip average line
    val hasMultipleEntries = sortedEntries.size > 1
    val measurementSystem = userSettings?.measurementSystem ?: MeasurementSystem.METRIC
    
    // State for touch interaction
    var selectedIndex by remember(selectionResetKey) { mutableStateOf<Int?>(null) }
    var touchPosition by remember(selectionResetKey) { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    
    val density = LocalDensity.current
    
    // Convert entries to chart data
    val chartEntries = remember(sortedEntries, measurementSystem) {
        sortedEntries.mapIndexed { index, entry ->
            val weight = WeightFormatter.displayWeightValue(entry.weightKg, measurementSystem)
            entryOf(index.toFloat(), weight)
        }
    }

    val chartModel = remember(chartEntries) {
        entryModelOf(chartEntries)
    }

    // Create average line entries from canonical average, converted only for display
    val averageWeight = statistics?.averageWeight
    val averageWeightDisplay = averageWeight?.let {
        WeightFormatter.displayWeightValue(it, measurementSystem)
    }
    val averageLineEntries = remember(sortedEntries.size, averageWeightDisplay) {
        if (averageWeightDisplay == null) {
            emptyList()
        } else {
            sortedEntries.indices.map { index ->
                entryOf(index.toFloat(), averageWeightDisplay)
            }
        }
    }

    // Weight formatter for Y-axis
    val weightFormatter = AxisValueFormatter<AxisPosition.Vertical.Start> { value, _ ->
        WeightFormatter.formatNumber(value.toDouble())
    }

    // Date formatter for X-axis (dd.mm format)
    val dateAxisFormatter = AxisValueFormatter<AxisPosition.Horizontal.Bottom> { value, _ ->
        val index = value.toInt()
        if (index >= 0 && index < sortedEntries.size) {
            // Format as dd.mm (e.g., 26.12)
            val calendar = java.util.Calendar.getInstance().apply {
                timeInMillis = sortedEntries[index].timestamp
            }
            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
            val month = calendar.get(java.util.Calendar.MONTH) + 1 // Calendar months are 0-based
            String.format(Locale.getDefault(), "%02d.%02d", day, month)
        } else {
            ""
        }
    }

    // Combine main line and average line into single chart
    // Only show average line if we have multiple entries and statistics
    val combinedChartModel = if (statistics?.averageWeight != null && hasMultipleEntries) {
        entryModelOf(
            chartEntries, // Main weight line (series 0)
            averageLineEntries // Average line (series 1)
        )
    } else {
        chartModel
    }

    // Function to calculate index from touch position
    fun calculateIndexFromPosition(x: Float, width: Float): Int? {
        if (sortedEntries.isEmpty() || width <= 0) return null
        
        // Account for chart padding (16.dp on each side = 32.dp total)
        val paddingPx = with(density) { 32.dp.toPx() }
        val chartWidth = width - paddingPx
        val relativeX = (x - paddingPx / 2).coerceIn(0f, chartWidth)
        
        // Calculate index based on position
        val fraction = relativeX / chartWidth
        val index = (fraction * (sortedEntries.size - 1)).roundToInt()
            .coerceIn(0, sortedEntries.size - 1)
        
        return index
    }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                containerSize = Size(
                    coordinates.size.width.toFloat(),
                    coordinates.size.height.toFloat()
                )
            }
    ) {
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
                        if (statistics?.averageWeight != null && hasMultipleEntries) {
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .pointerInput(Unit) {
                        val paddingPx = with(density) { 16.dp.toPx() }
                        detectTapGestures { offset ->
                            selectedIndex = calculateIndexFromPosition(offset.x, size.width.toFloat())
                            // Convert to container coordinates (add padding)
                            touchPosition = Offset(offset.x + paddingPx, offset.y + paddingPx)
                        }
                    }
                    .pointerInput(Unit) {
                        val paddingPx = with(density) { 16.dp.toPx() }
                        detectDragGestures(
                            onDrag = { change, _ ->
                                val offset = change.position
                                selectedIndex = calculateIndexFromPosition(offset.x, size.width.toFloat())
                                // Convert to container coordinates (add padding)
                                touchPosition = Offset(offset.x + paddingPx, offset.y + paddingPx)
                            },
                            onDragEnd = {
                                // Keep showing the last selected point
                            }
                        )
                    }
            )
        }
        
        // Tooltip overlay
        selectedIndex?.let { index ->
            touchPosition?.let { position ->
                if (index >= 0 && index < sortedEntries.size) {
                    val entry = sortedEntries[index]
                    val weightText = WeightFormatter.formatWeight(entry.weightKg, measurementSystem)
                    
                    // Format date as dd.mm
                    val calendar = java.util.Calendar.getInstance().apply {
                        timeInMillis = entry.timestamp
                    }
                    val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
                    val month = calendar.get(java.util.Calendar.MONTH) + 1
                    val dateText = String.format(Locale.getDefault(), "%02d.%02d", day, month)
                    
                    // Calculate tooltip position (above touch point, but keep within bounds)
                    val tooltipWidth = 150 // Approximate tooltip width in pixels
                    val tooltipHeight = 80 // Approximate tooltip height in pixels
                    val tooltipOffsetX = position.x.coerceIn(
                        tooltipWidth / 2f,
                        containerSize.width - tooltipWidth / 2f
                    ) - tooltipWidth / 2f
                    val tooltipOffsetY = (position.y - tooltipHeight - 8f).coerceAtLeast(8f)
                    
                    Card(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    tooltipOffsetX.roundToInt(),
                                    tooltipOffsetY.roundToInt()
                                )
                            },
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = weightText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}