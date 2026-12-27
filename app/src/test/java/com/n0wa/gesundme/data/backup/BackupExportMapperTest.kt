package com.n0wa.gesundme.data.backup

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupExportMapperTest {

    private val mapper = BackupExportMapper()
    private val codec = BackupJsonCodec()
    private val createdAt = 1_704_153_600_000L
    private val app = BackupAppMetadataDto("com.n0wa.gesundme", "1.0", 1)
    private val morning = 1_704_067_200_000L
    private val evening = morning + 8 * 60 * 60 * 1000L

    @Test
    fun `mapper sorts measurements by timestamp then weight and drops Room ids`() {
        val document = mapper.toDocument(
            snapshot = BackupExportSnapshot(
                entries = listOf(
                    WeightEntry(id = 9L, timestamp = evening, weightKg = 81.0f),
                    WeightEntry(id = 3L, timestamp = morning, weightKg = 82.4f),
                    WeightEntry(id = 1L, timestamp = morning, weightKg = 80.1f),
                ),
                settings = sampleSettings(),
            ),
            createdAtEpochMillis = createdAt,
            app = app,
        )

        assertEquals(
            listOf(morning to 80.1f.toDouble(), morning to 82.4f.toDouble(), evening to 81.0f.toDouble()),
            document.data.weightEntries.map { it.timestampEpochMillis to it.weightKg },
        )
        assertFalse(codec.encode(document).contains("\"id\""))
    }

    @Test
    fun `mapper exports only portable settings in canonical centimetres`() {
        val document = mapper.toDocument(
            snapshot = BackupExportSnapshot(
                entries = emptyList(),
                settings = UserSettings(
                    weightUnit = WeightUnit.LBS,
                    heightCm = 186,
                    reminderEnabled = true,
                    reminderHour = 7,
                    reminderMinute = 30,
                    privacyEnabled = true,
                    measurementSystem = MeasurementSystem.IMPERIAL,
                ),
            ),
            createdAtEpochMillis = createdAt,
            app = app,
        )
        val encoded = codec.encode(document)

        assertEquals(BackupFormat.IDENTIFIER, document.format)
        assertEquals(BackupFormat.VERSION, document.formatVersion)
        assertEquals(createdAt, document.createdAtEpochMillis)
        assertTrue(document.data.weightEntries.isEmpty())
        assertEquals("IMPERIAL", document.data.settings?.measurementSystem)
        assertEquals(186, document.data.settings?.heightCm)
        assertEquals(true, document.data.settings?.reminderEnabled)
        assertEquals(7, document.data.settings?.reminderHour)
        assertEquals(30, document.data.settings?.reminderMinute)
        assertFalse(encoded.contains("\"privacyEnabled\""))
        assertFalse(encoded.contains("\"weightUnit\""))
        assertFalse(encoded.contains("\"last_notified_local_date\""))
        assertFalse(encoded.contains("\"id\""))
    }

    @Test
    fun `empty history maps to an empty measurement list`() {
        val document = mapper.toDocument(
            snapshot = BackupExportSnapshot(entries = emptyList(), settings = sampleSettings()),
            createdAtEpochMillis = createdAt,
            app = app,
        )

        assertTrue(document.data.weightEntries.isEmpty())
        assertEquals("METRIC", document.data.settings?.measurementSystem)
        assertEquals(170, document.data.settings?.heightCm)
    }

    @Test
    fun `mapper does not mutate the source snapshot`() {
        val entries = mutableListOf(
            WeightEntry(id = 2L, timestamp = evening, weightKg = 81.0f),
            WeightEntry(id = 1L, timestamp = morning, weightKg = 80.0f),
        )
        val snapshot = BackupExportSnapshot(entries = entries, settings = sampleSettings())

        mapper.toDocument(snapshot, createdAt, app)

        assertEquals(listOf(2L, 1L), entries.map { it.id })
        assertEquals(listOf(2L, 1L), snapshot.entries.map { it.id })
    }

    private fun sampleSettings(): UserSettings = UserSettings(
        weightUnit = WeightUnit.KG,
        heightCm = 170,
        reminderEnabled = false,
        reminderHour = 9,
        reminderMinute = 0,
        privacyEnabled = true,
        measurementSystem = MeasurementSystem.METRIC,
    )
}
