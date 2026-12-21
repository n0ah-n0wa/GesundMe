package com.n0wa.gesundme.presentation.chart

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChartSelectionTest {

    private val plot = ChartPlotArea(
        left = 48f,
        top = 16f,
        right = 320f,
        bottom = 200f
    )

    @Test
    fun `touch near a later irregular point selects that entry rather than a linear index`() {
        val model = irregularModel()
        val later = model.points.last()
        val laterPixel = ChartSelection.pointPixel(
            point = later,
            plot = plot,
            minX = model.minX,
            maxX = model.maxX,
            minY = 60f,
            maxY = 80f
        )

        val selected = ChartSelection.select(
            touchX = laterPixel.x,
            touchY = laterPixel.y,
            plot = plot,
            points = model.points,
            minX = model.minX,
            maxX = model.maxX,
            minY = 60f,
            maxY = 80f,
            hitSlopPx = 24f
        )

        assertEquals(later.entryId, selected?.entryId)
        assertEquals(later.timestamp, selected?.timestamp)
    }

    @Test
    fun `touch outside the plot area selects nothing`() {
        val model = irregularModel()

        val selected = ChartSelection.select(
            touchX = 8f,
            touchY = 100f,
            plot = plot,
            points = model.points,
            minX = model.minX,
            maxX = model.maxX,
            minY = 60f,
            maxY = 80f,
            hitSlopPx = 24f
        )

        assertNull(selected)
    }

    @Test
    fun `touch inside the plot but far from every point selects nothing`() {
        val model = irregularModel()

        val selected = ChartSelection.select(
            touchX = (plot.left + plot.right) / 2f,
            touchY = (plot.top + plot.bottom) / 2f,
            plot = plot,
            points = model.points,
            minX = model.minX,
            maxX = model.maxX,
            minY = 60f,
            maxY = 80f,
            hitSlopPx = 12f
        )

        assertNull(selected)
    }

    @Test
    fun `chart x mapping uses plot bounds rather than the full component width`() {
        val mapped = ChartSelection.chartXForTouch(
            touchX = plot.left,
            plot = plot,
            minX = 0f,
            maxX = 30f
        )
        val fullWidthMapped = (plot.left / 360f) * 30f

        assertEquals(0f, mapped!!, 0.001f)
        assertEquals(true, mapped < fullWidthMapped)
    }

    @Test
    fun `tooltip origin stays inside chart bounds using measured tooltip size`() {
        val origin = ChartSelection.tooltipOrigin(
            anchorX = 300f,
            anchorY = 20f,
            tooltipWidth = 120f,
            tooltipHeight = 56f,
            containerWidth = 320f,
            containerHeight = 220f,
            margin = 8f
        )

        assertEquals(true, origin.x >= 8f)
        assertEquals(true, origin.y >= 8f)
        assertEquals(true, origin.x + 120f <= 320f - 8f)
        assertEquals(true, origin.y + 56f <= 220f - 8f)
    }

    private fun irregularModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = listOf(
                TestData.weightEntry(
                    id = 1L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12),
                    weightKg = 70f
                ),
                TestData.weightEntry(
                    id = 2L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, 2, 12),
                    weightKg = 71f
                ),
                TestData.weightEntry(
                    id = 3L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, 30, 12),
                    weightKg = 72f
                )
            ),
            measurementSystem = MeasurementSystem.METRIC
        )
    }
}
