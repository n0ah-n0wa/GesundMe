package com.n0wa.gesundme.presentation.chart

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.presentation.util.WeightFormatter
import kotlin.math.abs

/**
 * Chart coordinates derived from elapsed time rather than list index.
 *
 * [ChartPoint.x] is days since [baseTimestamp]. Relative days keep Float
 * coordinates precise enough for chart spacing without putting epoch
 * milliseconds into a low-precision Float. Exact [ChartPoint.timestamp] and
 * [ChartPoint.entryId] remain on every point so duplicate or near-identical
 * times stay addressable even if rendered X values collide.
 */
data class ChartPoint(
    val entryId: Long,
    val timestamp: Long,
    val elapsedMillis: Long,
    val x: Float,
    val y: Float,
    val weightKg: Float
)

data class ChartTimeModel(
    val baseTimestamp: Long,
    val points: List<ChartPoint>,
    val entriesById: Map<Long, WeightEntry>
) {
    val minX: Float
        get() = points.minOfOrNull { it.x } ?: 0f

    val maxX: Float
        get() = points.maxOfOrNull { it.x } ?: 0f

    fun pointForEntryId(entryId: Long): ChartPoint? {
        return points.firstOrNull { it.entryId == entryId }
    }

    fun entryForPoint(point: ChartPoint): WeightEntry? {
        return entriesById[point.entryId]
    }

    fun nearestPoint(x: Float): ChartPoint? {
        if (points.isEmpty()) return null
        return points.minWith(
            compareBy<ChartPoint> { abs(it.x - x) }
                .thenBy { it.timestamp }
                .thenBy { it.entryId }
        )
    }

    fun timestampForX(x: Float): Long {
        return baseTimestamp + (x.toDouble() * ChartTimeCoordinates.MILLIS_PER_DAY).toLong()
    }
}

object ChartTimeCoordinates {
    const val MILLIS_PER_DAY: Double = 86_400_000.0

    fun fromEntries(
        entries: List<WeightEntry>,
        measurementSystem: MeasurementSystem?
    ): ChartTimeModel {
        if (entries.isEmpty()) {
            return ChartTimeModel(
                baseTimestamp = 0L,
                points = emptyList(),
                entriesById = emptyMap()
            )
        }

        val chronological = entries.sortedWith(
            compareBy<WeightEntry> { it.timestamp }.thenBy { it.id }
        )
        val baseTimestamp = chronological.first().timestamp
        val points = chronological.map { entry ->
            val elapsedMillis = entry.timestamp - baseTimestamp
            ChartPoint(
                entryId = entry.id,
                timestamp = entry.timestamp,
                elapsedMillis = elapsedMillis,
                x = (elapsedMillis.toDouble() / MILLIS_PER_DAY).toFloat(),
                y = WeightFormatter.displayWeightValue(entry.weightKg, measurementSystem),
                weightKg = entry.weightKg
            )
        }
        return ChartTimeModel(
            baseTimestamp = baseTimestamp,
            points = points,
            entriesById = chronological.associateBy { it.id }
        )
    }
}
