package com.n0wa.gesundme.presentation.chart

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset
import java.util.Locale

class ChartXAxisLabelsTest {

    private val zone = ZoneOffset.UTC
    private val localeUs = Locale.US
    private val localeDe = Locale.GERMANY

    @Test
    fun `month range uses day-month labels and five to seven sparse ticks`() {
        val model = monthModel()
        val spec = ChartXAxisLabels.specFor(
            model = model,
            period = TimePeriod.MONTH,
            zoneId = zone
        )

        assertEquals(ChartXAxisGranularity.DAY_MONTH, spec.granularity)
        assertTrue(spec.tickXs.size in 5..7)
        assertTicksAreTimeCoordinates(model, spec.tickXs)
        spec.tickXs.forEach { x ->
            val label = ChartXAxisLabels.formatTick(x, model, spec, localeUs, zone)
            assertTrue(label.isNotBlank())
            assertFalse(label.contains("..."))
            assertFalse(label.contains("…"))
        }
    }

    @Test
    fun `day week year max and custom ranges select matching granularity`() {
        val day = ChartXAxisLabels.specFor(dayModel(), TimePeriod.DAY, zone)
        val week = ChartXAxisLabels.specFor(weekModel(), TimePeriod.WEEK, zone)
        val year = ChartXAxisLabels.specFor(yearModel(), TimePeriod.YEAR, zone)
        val max = ChartXAxisLabels.specFor(multiYearModel(), TimePeriod.MAX, zone)
        val customShort = ChartXAxisLabels.specFor(weekModel(), period = null, zoneId = zone)
        val customLong = ChartXAxisLabels.specFor(yearModel(), period = null, zoneId = zone)

        assertEquals(ChartXAxisGranularity.HOUR, day.granularity)
        assertEquals(ChartXAxisGranularity.WEEKDAY_DATE, week.granularity)
        assertEquals(ChartXAxisGranularity.MONTH, year.granularity)
        assertEquals(ChartXAxisGranularity.MONTH, max.granularity)
        assertEquals(ChartXAxisGranularity.WEEKDAY_DATE, customShort.granularity)
        assertEquals(ChartXAxisGranularity.MONTH, customLong.granularity)
        assertTrue(day.tickXs.size in 2..7)
        assertTrue(week.tickXs.size in 2..7)
        assertTrue(year.tickXs.size in 5..7)
        assertTrue(max.tickXs.size in 5..7)
    }

    @Test
    fun `formatter uses elapsed time coordinates rather than entry indices`() {
        val model = monthModel()
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.MONTH, zone)
        val midX = (model.minX + model.maxX) / 2f
        val midLabel = ChartXAxisLabels.formatTick(midX, model, spec, localeUs, zone)
        val firstLabel = ChartXAxisLabels.formatTick(model.minX, model, spec, localeUs, zone)
        val lastLabel = ChartXAxisLabels.formatTick(model.maxX, model, spec, localeUs, zone)

        assertTrue(firstLabel.contains("1") || firstLabel.contains("Jun"))
        assertTrue(lastLabel.contains("30") || lastLabel.contains("Jun"))
        assertTrue(midLabel.isNotBlank())
        assertFalse(midLabel == "2" || midLabel == "3")
        assertFalse(firstLabel == "0")
        assertFalse(lastLabel == model.points.lastIndex.toString())
    }

    @Test
    fun `labels that cross a year boundary include the year`() {
        val model = yearBoundaryModel()
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.MAX, zone)

        assertTrue(spec.includeYear)
        spec.tickXs.forEach { x ->
            val label = ChartXAxisLabels.formatTick(x, model, spec, localeUs, zone)
            assertTrue(label.contains("2025") || label.contains("2026"))
        }
    }

    @Test
    fun `same-year month labels stay compact without a year`() {
        val model = monthModel()
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.MONTH, zone)

        assertFalse(spec.includeYear)
        val label = ChartXAxisLabels.formatTick(model.minX, model, spec, localeUs, zone)
        assertFalse(label.contains("2026"))
    }

    @Test
    fun `formatter respects locale month names and never returns ellipsis`() {
        val model = monthModel()
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.MONTH, zone)
        val us = ChartXAxisLabels.formatTick(model.minX, model, spec, localeUs, zone)
        val de = ChartXAxisLabels.formatTick(model.minX, model, spec, localeDe, zone)

        assertTrue(us.contains("Jun"))
        assertTrue(de.contains("Jun") || de.contains("Juni"))
        assertFalse(us.contains("..."))
        assertFalse(de.contains("…"))
        assertTrue(us != de || us.contains("1"))
    }

    @Test
    fun `hour labels for a day view show times rather than dates only`() {
        val model = dayModel()
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.DAY, zone)
        val label = ChartXAxisLabels.formatTick(model.minX, model, spec, localeUs, zone)

        assertEquals(ChartXAxisGranularity.HOUR, spec.granularity)
        assertTrue(label.contains(":") || label.contains("AM") || label.contains("PM"))
        val labels = spec.tickXs.map { x ->
            ChartXAxisLabels.formatTick(x, model, spec, localeUs, zone)
        }
        assertEquals(labels.distinct(), labels)
        assertTrue(labels.first().contains("8:00"))
        assertTrue(labels.last().contains("6:00"))
    }

    @Test
    fun `week and year-boundary labels stay unique after thinning`() {
        val week = ChartXAxisLabels.specFor(weekModel(), TimePeriod.WEEK, zone)
        val weekLabels = week.tickXs.map { x ->
            ChartXAxisLabels.formatTick(x, weekModel(), week, localeUs, zone)
        }
        val boundaryModel = yearBoundaryModel()
        val boundary = ChartXAxisLabels.specFor(boundaryModel, TimePeriod.MAX, zone)
        val boundaryLabels = boundary.tickXs.map { x ->
            ChartXAxisLabels.formatTick(x, boundaryModel, boundary, localeUs, zone)
        }

        assertEquals(weekLabels.distinct(), weekLabels)
        assertEquals(boundaryLabels.distinct(), boundaryLabels)
        assertTrue(weekLabels.size in 2..7)
        assertTrue(boundaryLabels.size in 2..7)
    }

    @Test
    fun `single point still produces one real date label`() {
        val model = ChartTimeCoordinates.fromEntries(
            entries = listOf(
                TestData.weightEntry(
                    timestamp = TestTime.utcEpochMillis(2026, 6, 15, 12),
                    weightKg = 70f
                )
            ),
            measurementSystem = MeasurementSystem.METRIC
        )
        val spec = ChartXAxisLabels.specFor(model, TimePeriod.MONTH, zone)
        val label = ChartXAxisLabels.formatTick(spec.tickXs.single(), model, spec, localeUs, zone)

        assertEquals(1, spec.tickXs.size)
        assertTrue(label.contains("15") || label.contains("Jun"))
        assertFalse(label.contains("..."))
    }

    private fun assertTicksAreTimeCoordinates(model: ChartTimeModel, ticks: List<Float>) {
        ticks.forEach { x ->
            assertTrue(x >= model.minX - 0.01f)
            assertTrue(x <= model.maxX + 0.01f)
        }
        assertTrue(ticks.last() - ticks.first() > model.points.lastIndex.toFloat())
        assertTrue(ticks.zipWithNext().all { (a, b) -> b > a })
    }

    private fun monthModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = listOf(1, 8, 15, 22, 30).mapIndexed { index, day ->
                TestData.weightEntry(
                    id = index + 1L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, day, 12),
                    weightKg = 70f + index
                )
            },
            measurementSystem = MeasurementSystem.METRIC
        )
    }

    private fun dayModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = listOf(8, 11, 14, 18).mapIndexed { index, hour ->
                TestData.weightEntry(
                    id = index + 1L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, 15, hour),
                    weightKg = 70f + index
                )
            },
            measurementSystem = MeasurementSystem.METRIC
        )
    }

    private fun weekModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = (0..6).map { offset ->
                TestData.weightEntry(
                    id = offset + 1L,
                    timestamp = TestTime.utcEpochMillis(2026, 6, 9 + offset, 9),
                    weightKg = 70f + offset
                )
            },
            measurementSystem = MeasurementSystem.METRIC
        )
    }

    private fun yearModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = (1..12).map { month ->
                TestData.weightEntry(
                    id = month.toLong(),
                    timestamp = TestTime.utcEpochMillis(2026, month, 10, 12),
                    weightKg = 70f + month
                )
            },
            measurementSystem = MeasurementSystem.METRIC
        )
    }

    private fun multiYearModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = listOf(
                TestData.weightEntry(id = 1L, timestamp = TestTime.utcEpochMillis(2024, 3, 1, 12), weightKg = 72f),
                TestData.weightEntry(id = 2L, timestamp = TestTime.utcEpochMillis(2025, 6, 1, 12), weightKg = 71f),
                TestData.weightEntry(id = 3L, timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12), weightKg = 70f)
            ),
            measurementSystem = MeasurementSystem.METRIC
        )
    }

    private fun yearBoundaryModel(): ChartTimeModel {
        return ChartTimeCoordinates.fromEntries(
            entries = listOf(
                TestData.weightEntry(id = 1L, timestamp = TestTime.utcEpochMillis(2025, 11, 15, 12), weightKg = 71f),
                TestData.weightEntry(id = 2L, timestamp = TestTime.utcEpochMillis(2026, 2, 15, 12), weightKg = 70f)
            ),
            measurementSystem = MeasurementSystem.METRIC
        )
    }
}
