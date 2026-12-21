package com.n0wa.gesundme.presentation.chart

import com.patrykandpatrick.vico.core.axis.AxisItemPlacer
import com.patrykandpatrick.vico.core.chart.dimensions.HorizontalDimensions
import com.patrykandpatrick.vico.core.chart.draw.ChartDrawContext
import com.patrykandpatrick.vico.core.context.MeasureContext

/**
 * Places a bounded set of X-axis labels on precomputed time coordinates.
 */
class ChartXAxisItemPlacer(
    ticks: List<Float>
) : AxisItemPlacer.Horizontal {
    private val tickValues: List<Float> = ticks.ifEmpty { listOf(0f) }
    private val fallback = AxisItemPlacer.Horizontal.default(
        spacing = 1,
        offset = 0,
        shiftExtremeTicks = false,
        addExtremeLabelPadding = true
    )

    override fun getShiftExtremeTicks(chartDrawContext: ChartDrawContext): Boolean = false

    override fun getAddFirstLabelPadding(context: MeasureContext): Boolean = true

    override fun getAddLastLabelPadding(context: MeasureContext): Boolean = true

    override fun getLabelValues(
        context: ChartDrawContext,
        visibleXRange: ClosedFloatingPointRange<Float>,
        fullXRange: ClosedFloatingPointRange<Float>
    ): List<Float> = tickValues

    override fun getMeasuredLabelValues(
        context: MeasureContext,
        horizontalDimensions: HorizontalDimensions,
        fullXRange: ClosedFloatingPointRange<Float>
    ): List<Float> = tickValues

    override fun getMeasuredLabelClearance(
        context: MeasureContext,
        horizontalDimensions: HorizontalDimensions,
        fullXRange: ClosedFloatingPointRange<Float>
    ): Float {
        return fallback.getMeasuredLabelClearance(context, horizontalDimensions, fullXRange)
    }

    override fun getLineValues(
        context: ChartDrawContext,
        visibleXRange: ClosedFloatingPointRange<Float>,
        fullXRange: ClosedFloatingPointRange<Float>
    ): List<Float> = tickValues

    override fun getStartHorizontalAxisInset(
        context: MeasureContext,
        horizontalDimensions: HorizontalDimensions,
        tickThickness: Float
    ): Float {
        return fallback.getStartHorizontalAxisInset(context, horizontalDimensions, tickThickness)
    }

    override fun getEndHorizontalAxisInset(
        context: MeasureContext,
        horizontalDimensions: HorizontalDimensions,
        tickThickness: Float
    ): Float {
        return fallback.getEndHorizontalAxisInset(context, horizontalDimensions, tickThickness)
    }
}
