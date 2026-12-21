package com.n0wa.gesundme.presentation.chart

import com.patrykandpatrick.vico.core.axis.AxisItemPlacer
import com.patrykandpatrick.vico.core.axis.AxisPosition
import com.patrykandpatrick.vico.core.axis.vertical.VerticalAxis
import com.patrykandpatrick.vico.core.chart.draw.ChartDrawContext
import com.patrykandpatrick.vico.core.context.MeasureContext

/**
 * Places Y-axis labels and guidelines on the precomputed nice ticks.
 */
class ChartYAxisItemPlacer(
    ticks: List<Float>
) : AxisItemPlacer.Vertical {
    private val tickValues: List<Float> = ticks.ifEmpty { listOf(0f) }
    private val fallback = AxisItemPlacer.Vertical.default(
        maxItemCount = tickValues.size.coerceAtLeast(1)
    )

    override fun getShiftTopLines(chartDrawContext: ChartDrawContext): Boolean = false

    override fun getLabelValues(
        context: ChartDrawContext,
        visibleXRange: Float,
        fullXRange: Float,
        position: AxisPosition.Vertical
    ): List<Float> = tickValues

    override fun getWidthMeasurementLabelValues(
        context: MeasureContext,
        minY: Float,
        maxY: Float,
        position: AxisPosition.Vertical
    ): List<Float> = tickValues

    override fun getHeightMeasurementLabelValues(
        context: MeasureContext,
        position: AxisPosition.Vertical
    ): List<Float> = tickValues

    override fun getLineValues(
        context: ChartDrawContext,
        minY: Float,
        maxY: Float,
        position: AxisPosition.Vertical
    ): List<Float> = tickValues

    override fun getTopVerticalAxisInset(
        verticalLabelPosition: VerticalAxis.VerticalLabelPosition,
        maxLabelHeight: Float,
        maxLineThickness: Float
    ): Float {
        return fallback.getTopVerticalAxisInset(
            verticalLabelPosition,
            maxLabelHeight,
            maxLineThickness
        )
    }

    override fun getBottomVerticalAxisInset(
        verticalLabelPosition: VerticalAxis.VerticalLabelPosition,
        maxLabelHeight: Float,
        maxLineThickness: Float
    ): Float {
        return fallback.getBottomVerticalAxisInset(
            verticalLabelPosition,
            maxLabelHeight,
            maxLineThickness
        )
    }
}
