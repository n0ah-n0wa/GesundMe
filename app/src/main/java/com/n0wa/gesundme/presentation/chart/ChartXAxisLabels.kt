package com.n0wa.gesundme.presentation.chart

import com.n0wa.gesundme.domain.model.TimePeriod
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

enum class ChartXAxisGranularity {
    HOUR,
    WEEKDAY_DATE,
    DAY_MONTH,
    MONTH
}

data class ChartXAxisLabelSpec(
    val granularity: ChartXAxisGranularity,
    val tickXs: List<Float>,
    val tickTimestamps: List<Long>,
    val includeYear: Boolean
)

/**
 * Sparse date labels derived from elapsed-day chart coordinates.
 *
 * Tick X values are times on the chart domain, not entry-array indices.
 * The formatter always maps those X values back to timestamps so labels
 * remain real dates even when a tick does not land on a measurement.
 */
object ChartXAxisLabels {
    const val MAX_LABEL_COUNT: Int = 7
    private const val TARGET_LABEL_COUNT: Int = 6
    private const val MIN_SPAN_DAYS: Float = 0.0001f

    fun specFor(
        model: ChartTimeModel,
        period: TimePeriod?,
        zoneId: ZoneId
    ): ChartXAxisLabelSpec {
        if (model.points.isEmpty()) {
            return ChartXAxisLabelSpec(
                granularity = ChartXAxisGranularity.DAY_MONTH,
                tickXs = emptyList(),
                tickTimestamps = emptyList(),
                includeYear = false
            )
        }

        val start = zonedTimestamp(model.points.first().timestamp, zoneId)
        val end = zonedTimestamp(model.points.last().timestamp, zoneId)
        val spanDays = (model.maxX - model.minX).coerceAtLeast(0f)
        val granularity = granularityFor(period, spanDays)
        val includeYear = start.year != end.year
        val tickTimestamps = tickTimestampsFor(
            model = model,
            start = start,
            end = end,
            granularity = granularity,
            spanDays = spanDays
        )
        return ChartXAxisLabelSpec(
            granularity = granularity,
            tickXs = tickTimestamps.map { timestamp -> xForTimestamp(model, timestamp) },
            tickTimestamps = tickTimestamps,
            includeYear = includeYear
        )
    }

    fun formatTick(
        x: Float,
        model: ChartTimeModel,
        spec: ChartXAxisLabelSpec,
        locale: Locale,
        zoneId: ZoneId
    ): String {
        val timestamp = timestampForTick(x, model, spec)
        val zoned = zonedTimestamp(timestamp, zoneId)
        val formatter = formatterFor(spec.granularity, spec.includeYear, locale)
        return formatter.format(zoned)
    }

    fun granularityFor(period: TimePeriod?, spanDays: Float): ChartXAxisGranularity {
        return when (period) {
            TimePeriod.DAY -> ChartXAxisGranularity.HOUR
            TimePeriod.WEEK -> ChartXAxisGranularity.WEEKDAY_DATE
            TimePeriod.MONTH -> ChartXAxisGranularity.DAY_MONTH
            TimePeriod.SIX_MONTHS, TimePeriod.YEAR -> ChartXAxisGranularity.MONTH
            TimePeriod.MAX, null -> adaptiveGranularity(spanDays)
        }
    }

    private fun adaptiveGranularity(spanDays: Float): ChartXAxisGranularity {
        return when {
            spanDays < 1.5f -> ChartXAxisGranularity.HOUR
            spanDays < 10f -> ChartXAxisGranularity.WEEKDAY_DATE
            spanDays < 45f -> ChartXAxisGranularity.DAY_MONTH
            else -> ChartXAxisGranularity.MONTH
        }
    }

    private fun tickTimestampsFor(
        model: ChartTimeModel,
        start: ZonedDateTime,
        end: ZonedDateTime,
        granularity: ChartXAxisGranularity,
        spanDays: Float
    ): List<Long> {
        if (spanDays < MIN_SPAN_DAYS) {
            return listOf(model.points.first().timestamp)
        }

        val candidateTimestamps = uniqueBucketTimestamps(start, end, granularity)
            .filter { timestamp ->
                val x = xForTimestamp(model, timestamp)
                x >= model.minX - MIN_SPAN_DAYS && x <= model.maxX + MIN_SPAN_DAYS
            }

        val ticks = if (candidateTimestamps.size >= 2) {
            candidateTimestamps
        } else {
            evenlySpaced(model.minX, model.maxX, TARGET_LABEL_COUNT).map { x ->
                model.baseTimestamp + kotlin.math.round(
                    x.toDouble() * ChartTimeCoordinates.MILLIS_PER_DAY
                ).toLong()
            }
        }
        return thin(ticks, maxCountFor(granularity, ticks.size))
    }

    private fun timestampForTick(
        x: Float,
        model: ChartTimeModel,
        spec: ChartXAxisLabelSpec
    ): Long {
        val matchedIndex = spec.tickXs.indices.minByOrNull { index ->
            kotlin.math.abs(spec.tickXs[index] - x)
        }
        if (
            matchedIndex != null &&
            matchedIndex < spec.tickTimestamps.size &&
            kotlin.math.abs(spec.tickXs[matchedIndex] - x) < MIN_SPAN_DAYS
        ) {
            return spec.tickTimestamps[matchedIndex]
        }
        val elapsedMillis = kotlin.math.round(
            x.toDouble() * ChartTimeCoordinates.MILLIS_PER_DAY
        ).toLong()
        return model.baseTimestamp + elapsedMillis
    }

    private fun candidateTimestamps(
        start: ZonedDateTime,
        end: ZonedDateTime,
        granularity: ChartXAxisGranularity
    ): List<Long> {
        val timestamps = linkedSetOf(
            start.toInstant().toEpochMilli(),
            end.toInstant().toEpochMilli()
        )
        var cursor = firstAlignedTick(start, granularity)
        while (!cursor.isAfter(end)) {
            if (!cursor.isBefore(start)) {
                timestamps += cursor.toInstant().toEpochMilli()
            }
            cursor = nextTick(cursor, granularity)
        }
        return timestamps.sorted()
    }

    private fun uniqueBucketTimestamps(
        start: ZonedDateTime,
        end: ZonedDateTime,
        granularity: ChartXAxisGranularity
    ): List<Long> {
        val unique = linkedMapOf<String, Long>()
        candidateTimestamps(start, end, granularity).forEach { timestamp ->
            val key = bucketKey(zonedTimestamp(timestamp, start.zone), granularity)
            unique.putIfAbsent(key, timestamp)
        }
        return unique.values.toList()
    }

    private fun bucketKey(
        zoned: ZonedDateTime,
        granularity: ChartXAxisGranularity
    ): String {
        return when (granularity) {
            ChartXAxisGranularity.HOUR -> zoned.truncatedTo(ChronoUnit.HOURS).toInstant().toString()
            ChartXAxisGranularity.WEEKDAY_DATE,
            ChartXAxisGranularity.DAY_MONTH -> zoned.toLocalDate().toString()
            ChartXAxisGranularity.MONTH -> "${zoned.year}-${zoned.monthValue}"
        }
    }

    private fun firstAlignedTick(
        start: ZonedDateTime,
        granularity: ChartXAxisGranularity
    ): ZonedDateTime {
        return when (granularity) {
            ChartXAxisGranularity.HOUR -> {
                val truncated = start.truncatedTo(ChronoUnit.HOURS)
                if (truncated.isBefore(start)) truncated.plusHours(1) else truncated
            }
            ChartXAxisGranularity.WEEKDAY_DATE,
            ChartXAxisGranularity.DAY_MONTH -> {
                val truncated = start.truncatedTo(ChronoUnit.DAYS)
                if (truncated.isBefore(start)) truncated.plusDays(1) else truncated
            }
            ChartXAxisGranularity.MONTH -> {
                val truncated = start.withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS)
                if (truncated.isBefore(start)) truncated.plusMonths(1) else truncated
            }
        }
    }

    private fun nextTick(
        current: ZonedDateTime,
        granularity: ChartXAxisGranularity
    ): ZonedDateTime {
        return when (granularity) {
            ChartXAxisGranularity.HOUR -> current.plusHours(1)
            ChartXAxisGranularity.WEEKDAY_DATE,
            ChartXAxisGranularity.DAY_MONTH -> current.plusDays(1)
            ChartXAxisGranularity.MONTH -> current.plusMonths(1)
        }
    }

    private fun maxCountFor(granularity: ChartXAxisGranularity, candidateCount: Int): Int {
        val preferred = when (granularity) {
            ChartXAxisGranularity.WEEKDAY_DATE -> MAX_LABEL_COUNT
            else -> TARGET_LABEL_COUNT
        }
        return preferred.coerceAtMost(candidateCount.coerceAtLeast(1)).coerceAtMost(MAX_LABEL_COUNT)
    }

    private fun <T> thin(values: List<T>, maxCount: Int): List<T> {
        if (values.size <= maxCount) return values
        if (maxCount <= 1) return listOf(values.first())
        val lastIndex = values.lastIndex
        return (0 until maxCount).map { index ->
            val sourceIndex = ((index.toDouble() / (maxCount - 1)) * lastIndex).roundToInt()
            values[sourceIndex]
        }.distinct()
    }

    private fun evenlySpaced(minX: Float, maxX: Float, count: Int): List<Float> {
        if (count <= 1 || maxX - minX < MIN_SPAN_DAYS) return listOf(minX)
        val last = count - 1
        return (0..last).map { index ->
            minX + (maxX - minX) * index / last.toFloat()
        }
    }

    private fun formatterFor(
        granularity: ChartXAxisGranularity,
        includeYear: Boolean,
        locale: Locale
    ): DateTimeFormatter {
        val pattern = when (granularity) {
            ChartXAxisGranularity.HOUR -> null
            ChartXAxisGranularity.WEEKDAY_DATE -> if (includeYear) "EEE d MMM yyyy" else "EEE d MMM"
            ChartXAxisGranularity.DAY_MONTH -> if (includeYear) "d MMM yyyy" else "d MMM"
            ChartXAxisGranularity.MONTH -> if (includeYear) "MMM yyyy" else "MMM"
        }
        return if (pattern == null) {
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
        } else {
            DateTimeFormatter.ofPattern(pattern, locale)
        }
    }

    private fun xForTimestamp(model: ChartTimeModel, timestamp: Long): Float {
        val elapsedMillis = timestamp - model.baseTimestamp
        return (elapsedMillis.toDouble() / ChartTimeCoordinates.MILLIS_PER_DAY).toFloat()
    }

    private fun zonedTimestamp(timestamp: Long, zoneId: ZoneId): ZonedDateTime {
        return Instant.ofEpochMilli(timestamp).atZone(zoneId)
    }
}
