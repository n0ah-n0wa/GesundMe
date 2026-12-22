package com.n0wa.gesundme.feature.statistics.component.chart

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class ChartTimeCoordinatesTest {

    private val dayMillis = TimeUnit.DAYS.toMillis(1)

    @Test
    fun `entries are sorted chronologically then by id`() {
        val later = TestData.weightEntry(
            id = 3L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 18),
            weightKg = 73.0f,
        )
        val earlier = TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8),
            weightKg = 71.0f,
        )
        val sameTimeHigherId = TestData.weightEntry(
            id = 4L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8),
            weightKg = 72.0f,
        )

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(later, sameTimeHigherId, earlier),
            measurementSystem = MeasurementSystem.METRIC,
        )

        assertEquals(listOf(1L, 4L, 3L), model.points.map { it.entryId })
        assertEquals(
            listOf(earlier.timestamp, sameTimeHigherId.timestamp, later.timestamp),
            model.points.map { it.timestamp },
        )
    }

    @Test
    fun `x coordinates are elapsed days from the earliest timestamp not list indices`() {
        val first = TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12),
            weightKg = 70.0f,
        )
        val second = TestData.weightEntry(
            id = 2L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 2, 12),
            weightKg = 71.0f,
        )
        val third = TestData.weightEntry(
            id = 3L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 5, 12),
            weightKg = 72.0f,
        )

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(first, second, third),
            measurementSystem = MeasurementSystem.METRIC,
        )

        assertEquals(first.timestamp, model.baseTimestamp)
        assertEquals(0f, model.points[0].x, 0.0001f)
        assertEquals(1f, model.points[1].x, 0.0001f)
        assertEquals(4f, model.points[2].x, 0.0001f)
        assertTrue(first.timestamp.toFloat() > 1_000_000f)
        assertTrue(model.points[2].x < 10f)
    }

    @Test
    fun `equal elapsed times produce equal horizontal distances for irregular intervals`() {
        val start = TestTime.utcEpochMillis(2026, 6, 1, 9)
        val entries = listOf(
            TestData.weightEntry(id = 1L, timestamp = start, weightKg = 70.0f),
            TestData.weightEntry(id = 2L, timestamp = start + dayMillis, weightKg = 71.0f),
            TestData.weightEntry(id = 3L, timestamp = start + 4 * dayMillis, weightKg = 72.0f),
            TestData.weightEntry(id = 4L, timestamp = start + 5 * dayMillis, weightKg = 73.0f),
        )

        val model = ChartTimeCoordinates.fromEntries(entries, MeasurementSystem.METRIC)
        val firstGap = model.points[1].x - model.points[0].x
        val laterEqualGap = model.points[3].x - model.points[2].x
        val threeDayGap = model.points[2].x - model.points[1].x

        assertEquals(firstGap, laterEqualGap, 0.0001f)
        assertEquals(3f, threeDayGap, 0.0001f)
        assertTrue(threeDayGap > firstGap)
    }

    @Test
    fun `same day multiple entries remain separate points with distinct timestamps`() {
        val morning = TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 8),
            weightKg = 70.0f,
        )
        val evening = TestData.weightEntry(
            id = 2L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 20),
            weightKg = 71.5f,
        )

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(evening, morning),
            measurementSystem = MeasurementSystem.METRIC,
        )

        assertEquals(2, model.points.size)
        assertEquals(listOf(1L, 2L), model.points.map { it.entryId })
        assertEquals(0f, model.points[0].x, 0.0001f)
        assertEquals(0.5f, model.points[1].x, 0.0001f)
        assertEquals(morning.timestamp, model.pointForEntryId(1L)?.timestamp)
        assertEquals(evening.timestamp, model.pointForEntryId(2L)?.timestamp)
    }

    @Test
    fun `multi month gaps keep elapsed time spacing`() {
        val june = TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12),
            weightKg = 70.0f,
        )
        val september = TestData.weightEntry(
            id = 2L,
            timestamp = TestTime.utcEpochMillis(2026, 9, 1, 12),
            weightKg = 74.0f,
        )

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(september, june),
            measurementSystem = MeasurementSystem.METRIC,
        )

        val expectedDays = (september.timestamp - june.timestamp).toDouble() / dayMillis.toDouble()
        assertEquals(expectedDays.toFloat(), model.points[1].x - model.points[0].x, 0.001f)
        assertTrue(model.points[1].x > 90f)
    }

    @Test
    fun `duplicate timestamps remain addressable as distinct records`() {
        val timestamp = TestTime.utcEpochMillis(2026, 6, 15, 12)
        val first = TestData.weightEntry(id = 1L, timestamp = timestamp, weightKg = 70.0f)
        val second = TestData.weightEntry(id = 2L, timestamp = timestamp, weightKg = 71.0f)

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(second, first),
            measurementSystem = MeasurementSystem.METRIC,
        )

        assertEquals(2, model.points.size)
        assertEquals(0f, model.points[0].x, 0.0001f)
        assertEquals(0f, model.points[1].x, 0.0001f)
        assertEquals(1L, model.pointForEntryId(1L)?.entryId)
        assertEquals(2L, model.pointForEntryId(2L)?.entryId)
        assertEquals(70.0f, model.pointForEntryId(1L)?.weightKg)
        assertEquals(71.0f, model.pointForEntryId(2L)?.weightKg)
    }

    @Test
    fun `near identical timestamps remain distinct records`() {
        val firstTimestamp = TestTime.utcEpochMillis(2026, 6, 15, 12)
        val first = TestData.weightEntry(id = 8L, timestamp = firstTimestamp, weightKg = 70.0f)
        val second = TestData.weightEntry(id = 9L, timestamp = firstTimestamp + 1L, weightKg = 70.2f)

        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(second, first),
            measurementSystem = MeasurementSystem.METRIC,
        )

        assertEquals(2, model.points.size)
        assertEquals(listOf(8L, 9L), model.points.map { it.entryId })
        assertEquals(firstTimestamp, model.points[0].timestamp)
        assertEquals(firstTimestamp + 1L, model.points[1].timestamp)
        assertEquals(first, model.entryForPoint(model.points[0]))
        assertEquals(second, model.entryForPoint(model.points[1]))
    }

    @Test
    fun `nearest point uses time coordinate rather than list index`() {
        val start = TestTime.utcEpochMillis(2026, 6, 1, 12)
        val entries = listOf(
            TestData.weightEntry(id = 1L, timestamp = start, weightKg = 70.0f),
            TestData.weightEntry(id = 2L, timestamp = start + dayMillis, weightKg = 71.0f),
            TestData.weightEntry(id = 3L, timestamp = start + 10 * dayMillis, weightKg = 72.0f),
        )
        val model = ChartTimeCoordinates.fromEntries(entries, MeasurementSystem.METRIC)

        val nearestToNineDays = model.nearestPoint(x = 9f)

        assertEquals(3L, nearestToNineDays?.entryId)
        assertEquals(entries[2].timestamp, nearestToNineDays?.timestamp)
        assertNotEquals(2L, nearestToNineDays?.entryId)
    }

    @Test
    fun `display conversion happens after canonical mapping and does not change x`() {
        val entry = TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 12),
            weightKg = 70.0f,
        )

        val metric = ChartTimeCoordinates.fromEntries(listOf(entry), MeasurementSystem.METRIC)
        val imperial = ChartTimeCoordinates.fromEntries(listOf(entry), MeasurementSystem.IMPERIAL)

        assertEquals(metric.points.single().x, imperial.points.single().x, 0.0001f)
        assertEquals(70.0f, metric.points.single().y, 0.01f)
        assertTrue(imperial.points.single().y > 150f)
        assertEquals(entry.id, imperial.points.single().entryId)
        assertEquals(entry.timestamp, imperial.points.single().timestamp)
    }
}
