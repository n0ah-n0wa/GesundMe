package com.n0wa.gesundme.characterization

import com.n0wa.gesundme.data.mapper.toDomain
import com.n0wa.gesundme.data.mapper.toEntity
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant

/**
 * Characterization tests for current canonical storage meaning.
 * These lock kilograms, centimetres and Unix epoch milliseconds.
 * They do not lock current UI conversion bugs, save-navigation races or chart defects.
 */
class CanonicalStorageCharacterizationTest {

    @Test
    fun `characterization WeightEntry_weightKg represents kilograms`() {
        val entry = TestData.weightEntry(weightKg = 70.0f)
        val settings = TestData.userSettings(heightCm = 170)

        val statistics = CalculateStatisticsUseCase()(listOf(entry), settings)

        // BMI uses kg / (heightCm / 100)^2. 70 kg at 170 cm is about 24.2.
        // The same numeric 70 interpreted as pounds would produce a BMI near 11.
        val expectedBmiFromKilograms = 70.0f / (1.70f * 1.70f)
        assertEquals(70.0f, entry.weightKg)
        assertEquals(expectedBmiFromKilograms, statistics.bmi!!, 0.01f)
        assertTrue(statistics.bmi!! in 24.0f..24.5f)
    }

    @Test
    fun `characterization UserSettings_heightCm represents centimetres`() = runTest {
        val repository = FakeSettingsRepository(TestData.userSettings(heightCm = 170))
        val stored = repository.getSettings().first()
        val entry = TestData.weightEntry(weightKg = 70.0f)

        val statistics = CalculateStatisticsUseCase()(listOf(entry), stored)

        // 170 means 1.70 metres. Treating 170 as metres would collapse BMI to a near-zero value.
        assertEquals(170, stored.heightCm)
        assertEquals(1.70f, stored.heightCm / 100f)
        assertEquals(70.0f / (1.70f * 1.70f), statistics.bmi!!, 0.01f)
        assertTrue(statistics.bmi!! > 20f)
    }

    @Test
    fun `characterization timestamps represent Unix epoch milliseconds`() {
        val newYear2024UtcMillis = 1_704_067_200_000L
        val entry = TestData.weightEntry(timestamp = newYear2024UtcMillis)

        assertEquals(newYear2024UtcMillis, Instant.parse("2024-01-01T00:00:00Z").toEpochMilli())
        assertEquals(newYear2024UtcMillis, entry.timestamp)
        assertEquals(
            Instant.ofEpochMilli(entry.timestamp),
            Instant.parse("2024-01-01T00:00:00Z"),
        )
        assertEquals(TestTime.FIXED_EPOCH_MILLIS, TestTime.FIXED_INSTANT.toEpochMilli())
        assertEquals(
            Instant.ofEpochMilli(TestTime.utcEpochMillis(2026, 6, 15, 12)),
            TestTime.FIXED_INSTANT,
        )
    }

    @Test
    fun `characterization mapper preserves kilograms and epoch millis without conversion`() {
        val entry = TestData.weightEntry(
            id = 42L,
            timestamp = TestTime.FIXED_EPOCH_MILLIS,
            weightKg = 81.2f,
        )

        val entity = entry.toEntity()
        val restored = entity.toDomain()

        assertEquals(81.2f, entity.weightKg)
        assertEquals(TestTime.FIXED_EPOCH_MILLIS, entity.timestamp)
        assertEquals(entry, restored)
    }

    @Test
    fun `characterization exported Room schema stores weightKg as REAL and timestamp as INTEGER`() {
        val schemaFile = locateVersion1Schema()
        val schema = schemaFile.readText()

        assertTrue(schema.contains("\"tableName\": \"weight_entries\""))
        assertTrue(schema.contains("\"columnName\": \"weightKg\""))
        assertTrue(schema.contains("\"columnName\": \"timestamp\""))
        assertTrue(schema.contains("`weightKg` REAL NOT NULL"))
        assertTrue(schema.contains("`timestamp` INTEGER NOT NULL"))
        assertTrue(schema.contains("index_weight_entries_timestamp"))
    }

    private fun locateVersion1Schema(): File {
        val relativePath =
            "schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json"
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
            File("../app/$relativePath"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Generated Room version-1 schema was not found")
    }
}
