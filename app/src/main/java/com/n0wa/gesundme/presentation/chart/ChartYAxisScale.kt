package com.n0wa.gesundme.presentation.chart

import com.n0wa.gesundme.domain.measurement.MeasurementInput
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.round

/**
 * Predictable Y-axis domain and ticks for the weight chart.
 *
 * Bounds are computed in the active display unit so metric and imperial
 * charts share the same nice-step rules without converting axis labels
 * back through canonical kilograms.
 */
data class ChartYAxisScale(
    val minY: Float,
    val maxY: Float,
    val step: Float,
    val ticks: List<Float>
) {
    companion object {
        const val MIN_VISUAL_RANGE: Float = 10f
        private const val PADDING_FRACTION: Float = 0.1f
        private const val MIN_PADDING: Float = 0.5f
        private const val WIDE_RANGE_THRESHOLD: Float = 40f
        private const val NARROW_DATA_RANGE: Float = 4f
        private const val STEP_FIVE: Float = 5f
        private const val STEP_TEN: Float = 10f
        private const val STEP_TWO_POINT_FIVE: Float = 2.5f
        private const val EPSILON: Double = 1e-4

        fun fromDisplayValues(values: List<Float>): ChartYAxisScale {
            val finiteValues = values.filter { it.isFinite() }
            if (finiteValues.isEmpty()) {
                return fromBounds(
                    dataMin = 0f,
                    dataMax = MIN_VISUAL_RANGE
                )
            }
            return fromBounds(
                dataMin = finiteValues.min(),
                dataMax = finiteValues.max()
            )
        }

        fun formatTick(
            value: Float,
            locale: Locale = Locale.getDefault()
        ): String {
            val nearestInteger = round(value.toDouble())
            if (abs(value.toDouble() - nearestInteger) < EPSILON) {
                return nearestInteger.toInt().toString()
            }
            return MeasurementInput.formatDecimalForLocale(
                value = value.toDouble(),
                fractionDigits = 1,
                locale = locale
            ) ?: value.toString()
        }

        private fun fromBounds(dataMin: Float, dataMax: Float): ChartYAxisScale {
            val dataRange = (dataMax - dataMin).coerceAtLeast(0f)
            var rangeMin = dataMin
            var rangeMax = dataMax
            if (dataRange < MIN_VISUAL_RANGE) {
                val midpoint = (dataMin + dataMax) / 2f
                rangeMin = midpoint - MIN_VISUAL_RANGE / 2f
                rangeMax = midpoint + MIN_VISUAL_RANGE / 2f
            }

            val expandedRange = (rangeMax - rangeMin).coerceAtLeast(MIN_VISUAL_RANGE)
            val padding = (expandedRange * PADDING_FRACTION).coerceAtLeast(MIN_PADDING)
            var paddedMin = rangeMin - padding
            var paddedMax = rangeMax + padding
            if (dataMin >= 0f && paddedMin < 0f) {
                paddedMin = 0f
            }

            val step = chooseStep(
                dataRange = dataRange,
                paddedRange = paddedMax - paddedMin
            )
            var axisMin = floorToStep(paddedMin, step)
            var axisMax = ceilToStep(paddedMax, step)

            if (dataMin >= 0f && axisMin < 0f) {
                axisMin = 0f
            }
            if (axisMin >= dataMin) {
                axisMin = floorToStep(dataMin - step, step)
                if (dataMin >= 0f && axisMin < 0f) {
                    axisMin = 0f
                }
            }
            if (axisMax <= dataMax) {
                axisMax = ceilToStep(dataMax + step, step)
            }
            if (axisMax - axisMin < MIN_VISUAL_RANGE) {
                axisMax = ceilToStep(axisMin + MIN_VISUAL_RANGE, step)
            }
            if (axisMax <= axisMin) {
                axisMax = axisMin + step
            }

            return ChartYAxisScale(
                minY = axisMin,
                maxY = axisMax,
                step = step,
                ticks = generateTicks(axisMin, axisMax, step)
            )
        }

        private fun chooseStep(dataRange: Float, paddedRange: Float): Float {
            return when {
                dataRange >= WIDE_RANGE_THRESHOLD || paddedRange >= WIDE_RANGE_THRESHOLD -> STEP_TEN
                dataRange > 0f && dataRange <= NARROW_DATA_RANGE -> STEP_TWO_POINT_FIVE
                else -> STEP_FIVE
            }
        }

        private fun floorToStep(value: Float, step: Float): Float {
            val steps = floor(value.toDouble() / step.toDouble() + EPSILON)
            return (steps * step.toDouble()).toFloat()
        }

        private fun ceilToStep(value: Float, step: Float): Float {
            val steps = ceil(value.toDouble() / step.toDouble() - EPSILON)
            return (steps * step.toDouble()).toFloat()
        }

        private fun generateTicks(minY: Float, maxY: Float, step: Float): List<Float> {
            val ticks = mutableListOf<Float>()
            var value = minY.toDouble()
            val end = maxY.toDouble()
            val stepValue = step.toDouble()
            while (value <= end + EPSILON) {
                ticks += value.toFloat()
                value += stepValue
            }
            if (ticks.isEmpty() || ticks.last() < maxY - EPSILON.toFloat()) {
                ticks += maxY
            }
            return ticks
        }
    }
}
