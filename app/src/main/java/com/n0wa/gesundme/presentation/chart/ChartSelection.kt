package com.n0wa.gesundme.presentation.chart

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot

data class ChartPlotArea(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float
        get() = (right - left).coerceAtLeast(0f)

    val height: Float
        get() = (bottom - top).coerceAtLeast(0f)

    fun contains(x: Float, y: Float): Boolean {
        return x in left..right && y in top..bottom
    }
}

data class ChartTooltipOrigin(
    val x: Float,
    val y: Float
)

/**
 * Coordinate-aware chart hit testing and tooltip placement.
 *
 * Touch positions are mapped through the plot rectangle after axes and
 * padding, then matched to the nearest measurement in chart pixels.
 */
object ChartSelection {
    fun plotArea(
        chartWidth: Float,
        chartHeight: Float,
        startInset: Float,
        bottomInset: Float,
        endInset: Float = 0f,
        topInset: Float = 0f
    ): ChartPlotArea {
        return ChartPlotArea(
            left = startInset.coerceAtLeast(0f),
            top = topInset.coerceAtLeast(0f),
            right = (chartWidth - endInset).coerceAtLeast(startInset),
            bottom = (chartHeight - bottomInset).coerceAtLeast(topInset)
        )
    }

    fun chartXForTouch(
        touchX: Float,
        plot: ChartPlotArea,
        minX: Float,
        maxX: Float
    ): Float? {
        if (plot.width <= 0f) return null
        val fraction = ((touchX - plot.left) / plot.width).coerceIn(0f, 1f)
        return if (maxX - minX <= 0f) {
            minX
        } else {
            minX + fraction * (maxX - minX)
        }
    }

    fun pointPixel(
        point: ChartPoint,
        plot: ChartPlotArea,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float
    ): Offset {
        val xFraction = if (maxX - minX <= 0f) {
            0.5f
        } else {
            ((point.x - minX) / (maxX - minX)).coerceIn(0f, 1f)
        }
        val yFraction = if (maxY - minY <= 0f) {
            0.5f
        } else {
            ((point.y - minY) / (maxY - minY)).coerceIn(0f, 1f)
        }
        return Offset(
            x = plot.left + xFraction * plot.width,
            y = plot.bottom - yFraction * plot.height
        )
    }

    fun select(
        touchX: Float,
        touchY: Float,
        plot: ChartPlotArea,
        points: List<ChartPoint>,
        minX: Float,
        maxX: Float,
        minY: Float,
        maxY: Float,
        hitSlopPx: Float
    ): ChartPoint? {
        if (points.isEmpty() || !plot.contains(touchX, touchY)) {
            return null
        }
        val nearest = points.minWith(
            compareBy<ChartPoint> { point ->
                val pixel = pointPixel(point, plot, minX, maxX, minY, maxY)
                kotlin.math.abs(touchX - pixel.x)
            }.thenBy { point ->
                val pixel = pointPixel(point, plot, minX, maxX, minY, maxY)
                hypot(touchX - pixel.x, touchY - pixel.y)
            }.thenBy { it.timestamp }
                .thenBy { it.entryId }
        )
        val nearestPixel = pointPixel(nearest, plot, minX, maxX, minY, maxY)
        return nearest.takeIf { kotlin.math.abs(touchX - nearestPixel.x) <= hitSlopPx }
    }

    fun tooltipOrigin(
        anchorX: Float,
        anchorY: Float,
        tooltipWidth: Float,
        tooltipHeight: Float,
        containerWidth: Float,
        containerHeight: Float,
        margin: Float
    ): ChartTooltipOrigin {
        val maxX = (containerWidth - tooltipWidth - margin).coerceAtLeast(margin)
        val maxY = (containerHeight - tooltipHeight - margin).coerceAtLeast(margin)
        val preferredX = anchorX - tooltipWidth / 2f
        val preferredY = anchorY - tooltipHeight - margin
        return ChartTooltipOrigin(
            x = preferredX.coerceIn(margin, maxX),
            y = preferredY.coerceIn(margin, maxY)
        )
    }
}
