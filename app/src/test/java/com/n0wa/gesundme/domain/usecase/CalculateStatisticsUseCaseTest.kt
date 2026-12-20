package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class CalculateStatisticsUseCaseTest {

    private lateinit var useCase: CalculateStatisticsUseCase

    @Before
    fun setup() {
        useCase = CalculateStatisticsUseCase()
    }

    @Test
    fun `invoke returns zero statistics for empty entries`() {
        // Given
        val entries = emptyList<WeightEntry>()
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        assertEquals(0f, result.minWeight, 0.01f)
        assertEquals(0f, result.maxWeight, 0.01f)
        assertEquals(0f, result.averageWeight, 0.01f)
        assertEquals(0f, result.bmi, 0.01f)
        assertNull(result.weightChange)
        assertNull(result.averageWeightChange)
    }

    @Test
    fun `invoke calculates correct statistics for single entry`() {
        // Given
        val entry = WeightEntry(1L, 1000L, 70.0f)
        val entries = listOf(entry)
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        assertEquals(70.0f, result.minWeight, 0.01f)
        assertEquals(70.0f, result.maxWeight, 0.01f)
        assertEquals(70.0f, result.averageWeight, 0.01f)
        val expectedBmi = 70.0f / (1.7f * 1.7f)
        assertEquals(expectedBmi, result.bmi, 0.01f)
        assertNull(result.weightChange) // No previous period data
        assertNull(result.averageWeightChange) // Requires at least 2 entries
    }

    @Test
    fun `invoke calculates correct min max and average for multiple entries`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 75.0f),
            WeightEntry(3L, 3000L, 72.5f)
        )
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        assertEquals(70.0f, result.minWeight, 0.01f)
        assertEquals(75.0f, result.maxWeight, 0.01f)
        assertEquals(72.5f, result.averageWeight, 0.01f)
    }

    @Test
    fun `invoke calculates BMI using latest weight entry not average`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),  // First entry
            WeightEntry(2L, 2000L, 75.0f),  // Middle entry
            WeightEntry(3L, 3000L, 80.0f)  // Latest entry (should be used for BMI)
        )
        val settings = UserSettings(WeightUnit.KG, 170) // 1.7m

        // When
        val result = useCase(entries, settings)

        // Then
        // Average would be (70 + 75 + 80) / 3 = 75.0f
        // But BMI should use latest entry: 80.0f
        val expectedBmi = 80.0f / (1.7f * 1.7f) // latest weight / height^2
        assertEquals(expectedBmi, result.bmi, 0.01f)
        // Verify average is different from latest
        assertEquals(75.0f, result.averageWeight, 0.01f)
    }

    @Test
    fun `invoke calculates correct BMI`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f)
        )
        val settings = UserSettings(WeightUnit.KG, 170) // 1.7m

        // When
        val result = useCase(entries, settings)

        // Then
        val expectedBmi = 70.0f / (1.7f * 1.7f) // weight / height^2
        assertEquals(expectedBmi, result.bmi, 0.01f)
    }

    @Test
    fun `BMI stays invariant when only the display system changes`() {
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val metric = UserSettings(WeightUnit.KG, 170, measurementSystem = com.n0wa.gesundme.domain.model.MeasurementSystem.METRIC)
        val imperial = UserSettings(WeightUnit.LBS, 170, measurementSystem = com.n0wa.gesundme.domain.model.MeasurementSystem.IMPERIAL)

        val metricBmi = useCase(entries, metric).bmi
        val imperialBmi = useCase(entries, imperial).bmi

        assertEquals(metricBmi, imperialBmi, 0.0f)
        assertEquals(70.0f / (1.7f * 1.7f), imperialBmi, 0.01f)
    }

    @Test
    fun `invoke returns zero BMI for zero height`() {
        // Given
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val settings = UserSettings(WeightUnit.KG, 0)

        // When
        val result = useCase(entries, settings)

        // Then
        assertEquals(0f, result.bmi, 0.01f)
    }

    @Test
    fun `invoke calculates weight change vs previous period`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f)
        )
        val previousEntries = listOf(
            WeightEntry(3L, 500L, 68.0f),
            WeightEntry(4L, 600L, 69.0f)
        )
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings, previousEntries)

        // Then
        val currentAverage = 71.0f // (70 + 72) / 2
        val previousAverage = 68.5f // (68 + 69) / 2
        val expectedChange = currentAverage - previousAverage
        assertNotNull(result.weightChange)
        assertEquals(expectedChange, result.weightChange!!, 0.01f)
    }

    @Test
    fun `invoke returns null weight change when no previous period`() {
        // Given
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings, null)

        // Then
        assertNull(result.weightChange) // No previous period data available
    }

    @Test
    fun `invoke returns null weight change when previous period is empty`() {
        // Given
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings, emptyList())

        // Then
        assertNull(result.weightChange) // No previous period data available
    }

    @Test
    fun `invoke calculates average weight change from first to last entry`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f),
            WeightEntry(3L, 3000L, 75.0f)
        )
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        val expectedChange = 75.0f - 70.0f // last - first
        assertNotNull(result.averageWeightChange)
        assertEquals(expectedChange, result.averageWeightChange!!, 0.01f)
    }

    @Test
    fun `invoke returns null average weight change for single entry`() {
        // Given
        val entries = listOf(WeightEntry(1L, 1000L, 70.0f))
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        assertNull(result.averageWeightChange) // Requires at least 2 entries to calculate change
    }

    @Test
    fun `invoke handles entries with same weight`() {
        // Given
        val entries = listOf(
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 70.0f),
            WeightEntry(3L, 3000L, 70.0f)
        )
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        assertEquals(70.0f, result.minWeight, 0.01f)
        assertEquals(70.0f, result.maxWeight, 0.01f)
        assertEquals(70.0f, result.averageWeight, 0.01f)
        assertNotNull(result.averageWeightChange) // All entries same weight, so change is 0
        assertEquals(0f, result.averageWeightChange!!, 0.01f)
    }

    @Test
    fun `invoke handles unsorted entries correctly`() {
        // Given
        val entries = listOf(
            WeightEntry(3L, 3000L, 75.0f),
            WeightEntry(1L, 1000L, 70.0f),
            WeightEntry(2L, 2000L, 72.0f)
        )
        val settings = UserSettings(WeightUnit.KG, 170)

        // When
        val result = useCase(entries, settings)

        // Then
        // Should sort by timestamp for averageWeightChange
        assertEquals(70.0f, result.minWeight, 0.01f)
        assertEquals(75.0f, result.maxWeight, 0.01f)
        val expectedChange = 75.0f - 70.0f // sorted: first(1000L) to last(3000L)
        assertNotNull(result.averageWeightChange)
        assertEquals(expectedChange, result.averageWeightChange!!, 0.01f)
    }
}

