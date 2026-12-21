package com.n0wa.gesundme.feature.statistics.component

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.core.design.format.DateFormatter
import com.n0wa.gesundme.core.design.format.WeightFormatter
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.feature.statistics.component.chart.ChartSelection
import com.n0wa.gesundme.feature.statistics.component.chart.ChartTimeCoordinates
import com.n0wa.gesundme.feature.statistics.component.chart.ChartXAxisItemPlacer
import com.n0wa.gesundme.feature.statistics.component.chart.ChartXAxisLabels
import com.n0wa.gesundme.feature.statistics.component.chart.ChartYAxisItemPlacer
import com.n0wa.gesundme.feature.statistics.component.chart.ChartYAxisScale
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.compose.chart.line.lineSpec
import com.patrykandpatrick.vico.compose.style.ProvideChartStyle
import com.patrykandpatrick.vico.core.axis.AxisPosition
import com.patrykandpatrick.vico.core.axis.formatter.AxisValueFormatter
import com.patrykandpatrick.vico.core.chart.values.AxisValuesOverrider
import com.patrykandpatrick.vico.core.entry.entryModelOf
import com.patrykandpatrick.vico.core.entry.entryOf
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeightChart(
    entries: List<WeightEntry>,
    statistics: WeightStatistics?,
    userSettings: com.n0wa.gesundme.domain.model.UserSettings?,
    modifier: Modifier = Modifier,
    selectionResetKey: Any? = null,
    selectedPeriod: TimePeriod? = null,
) {
    if (entries.isEmpty()) {
        return
    }

    val measurementSystem = userSettings?.measurementSystem ?: MeasurementSystem.METRIC
    val chartModelData = remember(entries, measurementSystem) {
        ChartTimeCoordinates.fromEntries(entries, measurementSystem)
    }
    val points = chartModelData.points
    val hasMultipleEntries = points.size > 1
    val datasetResetKey = remember(entries, selectionResetKey) {
        listOf(selectionResetKey, entries.map { Triple(it.id, it.timestamp, it.weightKg) })
    }

    var selectedEntryId by remember(datasetResetKey) { mutableStateOf<Long?>(null) }
    var tooltipAnchor by remember(datasetResetKey) { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    var tooltipSize by remember { mutableStateOf(IntSize.Zero) }

    DisposableEffect(datasetResetKey) {
        onDispose {
            selectedEntryId = null
            tooltipAnchor = null
        }
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall

    val chartEntries = remember(points) {
        points.map { point ->
            entryOf(point.x, point.y)
        }
    }

    val chartModel = remember(chartEntries) {
        entryModelOf(chartEntries)
    }

    val averageWeight = statistics?.averageWeight
    val averageWeightDisplay = averageWeight?.let {
        WeightFormatter.displayWeightValue(it, measurementSystem)
    }
    val averageLineEntries = remember(chartModelData.minX, chartModelData.maxX, averageWeightDisplay) {
        if (averageWeightDisplay == null) {
            emptyList()
        } else {
            listOf(
                entryOf(chartModelData.minX, averageWeightDisplay),
                entryOf(chartModelData.maxX, averageWeightDisplay),
            )
        }
    }

    val yAxisScale = remember(points, averageWeightDisplay) {
        val displayValues = buildList {
            addAll(points.map { it.y })
            averageWeightDisplay?.let(::add)
        }
        ChartYAxisScale.fromDisplayValues(displayValues)
    }
    val axisValuesOverrider = remember(yAxisScale) {
        AxisValuesOverrider.fixed(
            minY = yAxisScale.minY,
            maxY = yAxisScale.maxY,
        )
    }
    val yAxisItemPlacer = remember(yAxisScale) {
        ChartYAxisItemPlacer(yAxisScale.ticks)
    }
    val locale = Locale.getDefault()
    val zoneId = remember { ZoneId.systemDefault() }
    val xAxisSpec = remember(chartModelData, selectedPeriod, zoneId) {
        ChartXAxisLabels.specFor(
            model = chartModelData,
            period = selectedPeriod,
            zoneId = zoneId,
        )
    }
    val xAxisItemPlacer = remember(xAxisSpec) {
        ChartXAxisItemPlacer(xAxisSpec.tickXs)
    }

    val weightFormatter = AxisValueFormatter<AxisPosition.Vertical.Start> { value, _ ->
        ChartYAxisScale.formatTick(value, locale)
    }

    val dateAxisFormatter = AxisValueFormatter<AxisPosition.Horizontal.Bottom> { value, _ ->
        ChartXAxisLabels.formatTick(
            x = value,
            model = chartModelData,
            spec = xAxisSpec,
            locale = locale,
            zoneId = zoneId,
        )
    }

    val combinedChartModel = if (statistics?.averageWeight != null && hasMultipleEntries) {
        entryModelOf(
            chartEntries,
            averageLineEntries,
        )
    } else {
        chartModel
    }

    val chartPaddingPx = with(density) { 16.dp.toPx() }
    val hitSlopPx = with(density) { 32.dp.toPx() }
    val tooltipMarginPx = with(density) { 8.dp.toPx() }
    val startAxisWidthPx = remember(yAxisScale, locale, labelStyle, density) {
        val widestLabel = yAxisScale.ticks.maxOfOrNull { tick ->
            textMeasurer.measure(
                text = ChartYAxisScale.formatTick(tick, locale),
                style = labelStyle,
            ).size.width
        } ?: 0
        widestLabel + with(density) { 12.dp.toPx() }
    }
    val bottomAxisHeightPx = remember(xAxisSpec, locale, zoneId, labelStyle, density) {
        val sampleLabel = xAxisSpec.tickXs.firstOrNull()?.let { x ->
            ChartXAxisLabels.formatTick(x, chartModelData, xAxisSpec, locale, zoneId)
        } ?: "00"
        textMeasurer.measure(text = sampleLabel, style = labelStyle).size.height +
            with(density) { 12.dp.toPx() }
    }

    fun clearSelection() {
        selectedEntryId = null
        tooltipAnchor = null
    }

    fun handleChartTouch(touch: Offset) {
        if (points.isEmpty() || containerSize.width <= 0f || containerSize.height <= 0f) {
            return
        }
        val plot = ChartSelection.plotArea(
            chartWidth = containerSize.width,
            chartHeight = containerSize.height,
            startInset = chartPaddingPx + startAxisWidthPx,
            bottomInset = chartPaddingPx + bottomAxisHeightPx,
            endInset = chartPaddingPx,
            topInset = chartPaddingPx,
        )
        val selected = ChartSelection.select(
            touchX = touch.x,
            touchY = touch.y,
            plot = plot,
            points = points,
            minX = chartModelData.minX,
            maxX = chartModelData.maxX,
            minY = yAxisScale.minY,
            maxY = yAxisScale.maxY,
            hitSlopPx = hitSlopPx,
        )
        if (selected == null) {
            clearSelection()
        } else {
            selectedEntryId = selected.entryId
            tooltipAnchor = ChartSelection.pointPixel(
                point = selected,
                plot = plot,
                minX = chartModelData.minX,
                maxX = chartModelData.maxX,
                minY = yAxisScale.minY,
                maxY = yAxisScale.maxY,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                testTag = "weight_chart"
                contentDescription = "Weight chart"
            }
            .onGloballyPositioned { coordinates ->
                containerSize = Size(
                    coordinates.size.width.toFloat(),
                    coordinates.size.height.toFloat(),
                )
            }
            .pointerInput(chartModelData, yAxisScale, containerSize, startAxisWidthPx, bottomAxisHeightPx) {
                detectTapGestures { offset ->
                    handleChartTouch(offset)
                }
            }
            .pointerInput(chartModelData, yAxisScale, containerSize, startAxisWidthPx, bottomAxisHeightPx) {
                detectDragGestures(
                    onDrag = { change, _ ->
                        handleChartTouch(change.position)
                    },
                )
            },
    ) {
        ProvideChartStyle {
            Chart(
                chart = lineChart(
                    lines = listOf(
                        lineSpec(
                            lineColor = MaterialTheme.colorScheme.primary,
                            lineThickness = 3.dp,
                            pointSize = 6.dp,
                        ),
                        if (statistics?.averageWeight != null && hasMultipleEntries) {
                            lineSpec(
                                lineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                lineThickness = 2.dp,
                                pointSize = 0.dp,
                            )
                        } else {
                            null
                        },
                    ).filterNotNull(),
                    spacing = 8.dp,
                    axisValuesOverrider = axisValuesOverrider,
                ),
                model = combinedChartModel,
                startAxis = rememberStartAxis(
                    valueFormatter = weightFormatter,
                    itemPlacer = yAxisItemPlacer,
                ),
                bottomAxis = rememberBottomAxis(
                    valueFormatter = dateAxisFormatter,
                    itemPlacer = xAxisItemPlacer,
                    guideline = null,
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            )
        }

        selectedEntryId?.let { entryId ->
            tooltipAnchor?.let { anchor ->
                val point = chartModelData.pointForEntryId(entryId) ?: return@let
                val entry = chartModelData.entryForPoint(point) ?: return@let
                val weightText = WeightFormatter.formatWeight(entry.weightKg, measurementSystem)
                val dateText = DateFormatter.formatDateShort(entry.timestamp)
                val tooltipDescription = "$dateText, $weightText"
                val origin = ChartSelection.tooltipOrigin(
                    anchorX = anchor.x,
                    anchorY = anchor.y,
                    tooltipWidth = tooltipSize.width.toFloat().takeIf { it > 0f }
                        ?: with(density) { 120.dp.toPx() },
                    tooltipHeight = tooltipSize.height.toFloat().takeIf { it > 0f }
                        ?: with(density) { 56.dp.toPx() },
                    containerWidth = containerSize.width,
                    containerHeight = containerSize.height,
                    margin = tooltipMarginPx,
                )

                Card(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                origin.x.roundToInt(),
                                origin.y.roundToInt(),
                            )
                        }
                        .wrapContentSize(unbounded = true)
                        .onSizeChanged { tooltipSize = it }
                        .semantics {
                            testTag = "chart_tooltip"
                            contentDescription = tooltipDescription
                        }
                        .pointerInput(entryId) {
                            detectTapGestures {
                                clearSelection()
                            }
                        },
                    elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .padding(12.dp)
                            .width(IntrinsicSize.Max),
                    ) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = weightText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
