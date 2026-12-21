package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class CalculateStatisticsUseCaseTest {

    private lateinit var useCase: CalculateStatisticsUseCase

    @Before
    fun setup() {
        useCase = CalculateStatisticsUseCase()
    }

    @Test
    fun `empty current period returns unavailable metrics instead of zero measurements`() {
        val result = useCase(emptyList(), UserSettings(WeightUnit.KG, 170))

        assertNull(result.minWeight)
        assertNull(result.maxWeight)
        assertNull(result.averageWeight)
        assertNull(result.bmi)
        assertNull(result.weightChange)
        assertNull(result.totalChange)
    }

    @Test
    fun `single entry uses that value for min max average and BMI and has no total change`() {
        val result = useCase(listOf(WeightEntry(1L, 1000L, 70.0f)), UserSettings(WeightUnit.KG, 170))

        assertEquals(70.0f, result.minWeight!!, 0.01f)
        assertEquals(70.0f, result.maxWeight!!, 0.01f)
        assertEquals(70.0f, result.averageWeight!!, 0.01f)
        assertEquals(70.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
        assertNull(result.weightChange)
        assertNull(result.totalChange)
    }

    @Test
    fun `min max and average use canonical kilograms`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 75.0f),
            WeightEntry(3L, 3000L, 72.5f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(70.0f, result.minWeight!!, 0.01f)
        assertEquals(75.0f, result.maxWeight!!, 0.01f)
        assertEquals(72.5f, result.averageWeight!!, 0.01f)
    }

    @Test
    fun `BMI uses latest chronological entry not average`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 75.0f),
            WeightEntry(3L, 3000L, 80.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(80.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
        assertEquals(75.0f, result.averageWeight!!, 0.01f)
    }

    @Test
    fun `imperial display settings do not convert canonical kilogram statistics`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 80.0f),
        )
        val imperial = UserSettings(
            WeightUnit.LBS,
            170,
            measurementSystem = MeasurementSystem.IMPERIAL,
        )

        val result = useCase(entries, imperial)

        assertEquals(70.0f, result.minWeight!!, 0.01f)
        assertEquals(80.0f, result.maxWeight!!, 0.01f)
        assertEquals(75.0f, result.averageWeight!!, 0.01f)
        assertEquals(10.0f, result.totalChange!!, 0.01f)
        assertEquals(80.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
    }

    @Test
    fun `BMI stays invariant when only the display system changes`() {
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val metric = UserSettings(WeightUnit.KG, 170, measurementSystem = MeasurementSystem.METRIC)
        val imperial = UserSettings(WeightUnit.LBS, 170, measurementSystem = MeasurementSystem.IMPERIAL)

        val metricBmi = useCase(entries, metric).bmi
        val imperialBmi = useCase(entries, imperial).bmi

        assertEquals(metricBmi, imperialBmi)
        assertEquals(70.0f / (1.7f * 1.7f), imperialBmi!!, 0.01f)
    }

    @Test
    fun `invalid height makes BMI unavailable`() {
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))

        assertNull(useCase(entries, UserSettings(WeightUnit.KG, 0)).bmi)
        assertNull(useCase(entries, UserSettings(WeightUnit.KG, -10)).bmi)
        assertEquals(70.0f, useCase(entries, UserSettings(WeightUnit.KG, 0)).minWeight!!, 0.01f)
    }

    @Test
    fun `weightChange is current average minus previous average`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f),
        )
        val previousEntries = listOf(
            WeightEntry(3L, 500L, 68.0f),
            WeightEntry(4L, 600L, 69.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170), previousEntries)

        assertEquals(71.0f - 68.5f, result.weightChange!!, 0.01f)
    }

    @Test
    fun `missing previous period leaves weightChange unavailable`() {
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val settings = UserSettings(WeightUnit.KG, 170)

        assertNull(useCase(entries, settings, null).weightChange)
        assertNull(useCase(entries, settings, emptyList()).weightChange)
    }

    @Test
    fun `totalChange is latest chronological minus earliest chronological`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f),
            WeightEntry(3L, 3000L, 75.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(5.0f, result.totalChange!!, 0.01f)
    }

    @Test
    fun `unsorted inputs are ordered chronologically before BMI and totalChange`() {
        val entries = listOf(
            WeightEntry(3L, 3000L, 75.0f),
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(75.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
        assertEquals(5.0f, result.totalChange!!, 0.01f)
    }

    @Test
    fun `same date multiple entries use timestamp order for latest BMI and totalChange`() {
        val morning = 1_000L
        val evening = 2_000L
        val entries = listOf(
            WeightEntry(2L, evening, 73.0f),
            WeightEntry(1L, morning, 71.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(73.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
        assertEquals(2.0f, result.totalChange!!, 0.01f)
    }

    @Test
    fun `duplicate timestamps break ties by id for chronological order`() {
        val timestamp = 5_000L
        val entries = listOf(
            WeightEntry(2L, timestamp, 80.0f),
            WeightEntry(1L, timestamp, 70.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertEquals(80.0f / (1.7f * 1.7f), result.bmi!!, 0.01f)
        assertEquals(10.0f, result.totalChange!!, 0.01f)
        assertEquals(70.0f, result.minWeight!!, 0.01f)
        assertEquals(80.0f, result.maxWeight!!, 0.01f)
    }

    @Test
    fun `identical weights still produce a zero totalChange when two entries exist`() {
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 70.0f),
        )

        val result = useCase(entries, UserSettings(WeightUnit.KG, 170))

        assertNotNull(result.totalChange)
        assertEquals(0f, result.totalChange!!, 0.01f)
    }
}
