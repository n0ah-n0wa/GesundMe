package com.n0wa.gesundme.feature.statistics.component.chart

import com.n0wa.gesundme.core.design.format.WeightFormatter
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ChartYAxisScaleTest {

    @Test
    fun `kg range around 92 to 96 does not start at zero or use awkward ticks`() {
        val scale = ChartYAxisScale.fromDisplayValues(listOf(92.0f, 94.2f, 96.0f))

        assertTrue(scale.minY > 0f)
        assertTrue(scale.minY <= 92.0f)
        assertTrue(scale.maxY >= 96.0f)
        assertTrue(scale.minY < 92.0f)
        assertTrue(scale.maxY > 96.0f)
        assertTrue(scale.step == 2.5f || scale.step == 5.0f || scale.step == 10.0f)
        assertFalse(
            scale.ticks.any { tick ->
                val formatted = ChartYAxisScale.formatTick(tick, Locale.US)
                formatted.contains('.') && formatted.endsWith("0").not() && scale.step != 2.5f
            },
        )
        scale.ticks.forEach { tick ->
            assertEquals(tick, snapToStep(tick, scale.step), 0.001f)
        }
    }

    @Test
    fun `narrow kg range keeps every point visible with padding`() {
        val values = listOf(70.1f, 70.4f, 70.8f)
        val scale = ChartYAxisScale.fromDisplayValues(values)

        values.forEach { value ->
            assertTrue(value > scale.minY)
            assertTrue(value < scale.maxY)
        }
        assertTrue(scale.maxY - scale.minY >= ChartYAxisScale.MIN_VISUAL_RANGE)
        assertTrue(scale.ticks.size >= 3)
    }

    @Test
    fun `wide kg range uses ten unit ticks`() {
        val scale = ChartYAxisScale.fromDisplayValues(listOf(62.0f, 88.0f, 114.0f))

        assertEquals(10.0f, scale.step, 0.001f)
        assertTrue(scale.minY <= 62.0f)
        assertTrue(scale.maxY >= 114.0f)
        assertTrue(scale.minY >= 0f)
        assertEquals(scale.minY, snapToStep(scale.minY, 10.0f), 0.001f)
        assertEquals(scale.maxY, snapToStep(scale.maxY, 10.0f), 0.001f)
    }

    @Test
    fun `identical kg values keep a usable non collapsing range`() {
        val scale = ChartYAxisScale.fromDisplayValues(listOf(70.0f, 70.0f, 70.0f))

        assertTrue(scale.minY < 70.0f)
        assertTrue(scale.maxY > 70.0f)
        assertTrue(scale.maxY - scale.minY >= ChartYAxisScale.MIN_VISUAL_RANGE)
        assertTrue(scale.ticks.size >= 3)
        assertTrue(scale.minY >= 0f)
    }

    @Test
    fun `imperial display values use the same nice scale rules in pounds`() {
        val pounds = listOf(70.0f, 72.0f, 74.0f).map {
            WeightFormatter.displayWeightValue(it, MeasurementSystem.IMPERIAL)
        }
        val scale = ChartYAxisScale.fromDisplayValues(pounds)

        pounds.forEach { value ->
            assertTrue(value >= scale.minY)
            assertTrue(value <= scale.maxY)
        }
        assertTrue(scale.minY > 100f)
        assertTrue(scale.step == 2.5f || scale.step == 5.0f || scale.step == 10.0f)
        assertTrue(scale.maxY - scale.minY >= ChartYAxisScale.MIN_VISUAL_RANGE)
    }

    @Test
    fun `constant imperial values stay negative free and padded`() {
        val pounds = WeightFormatter.displayWeightValue(70.0f, MeasurementSystem.IMPERIAL)
        val scale = ChartYAxisScale.fromDisplayValues(listOf(pounds, pounds))

        assertTrue(scale.minY >= 0f)
        assertTrue(scale.minY < pounds)
        assertTrue(scale.maxY > pounds)
        assertTrue(scale.maxY - scale.minY >= ChartYAxisScale.MIN_VISUAL_RANGE)
    }

    @Test
    fun `integer ticks omit trailing decimals and fractional ticks use locale separators`() {
        assertEquals("90", ChartYAxisScale.formatTick(90.0f, Locale.US))
        assertEquals("90", ChartYAxisScale.formatTick(90.0f, Locale.GERMANY))
        assertEquals("87.5", ChartYAxisScale.formatTick(87.5f, Locale.US))
        assertEquals("87,5", ChartYAxisScale.formatTick(87.5f, Locale.GERMANY))
    }

    @Test
    fun `scale remains negative free for ordinary body weight ranges`() {
        val kg = ChartYAxisScale.fromDisplayValues(listOf(48.0f, 51.5f, 53.0f))
        val lb = ChartYAxisScale.fromDisplayValues(
            listOf(48.0f, 51.5f, 53.0f).map {
                WeightFormatter.displayWeightValue(it, MeasurementSystem.IMPERIAL)
            },
        )

        assertTrue(kg.minY >= 0f)
        assertTrue(lb.minY >= 0f)
        assertTrue(kg.ticks.all { it >= 0f })
        assertTrue(lb.ticks.all { it >= 0f })
    }

    private fun snapToStep(value: Float, step: Float): Float = (kotlin.math.round(value / step) * step)
}
