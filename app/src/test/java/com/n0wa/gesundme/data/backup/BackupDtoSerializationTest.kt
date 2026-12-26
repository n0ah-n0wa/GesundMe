package com.n0wa.gesundme.data.backup

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the public backup DTO contract: JSON names, Double weights, optional settings,
 * and the absence of local-only fields. Parsing policy belongs to the later codec.
 */
class BackupDtoSerializationTest {

    private val json = Json

    @Test
    fun `version 1 document round trips with specification field names`() {
        val document = BackupDocumentDto(
            format = BackupFormat.IDENTIFIER,
            formatVersion = BackupFormat.VERSION,
            createdAtEpochMillis = 1_704_067_200_000L,
            app = BackupAppMetadataDto(
                applicationId = "com.n0wa.gesundme",
                versionName = "1.0",
                versionCode = 1,
            ),
            data = BackupDataDto(
                weightEntries = listOf(
                    BackupWeightEntryDto(
                        timestampEpochMillis = 1_704_067_200_000L,
                        weightKg = 84.6,
                    ),
                ),
                settings = BackupSettingsDto(
                    measurementSystem = "METRIC",
                    heightCm = 186,
                    reminderEnabled = false,
                    reminderHour = 9,
                    reminderMinute = 0,
                ),
            ),
        )

        val encoded = json.encodeToString(BackupDocumentDto.serializer(), document)
        val decoded = json.decodeFromString(BackupDocumentDto.serializer(), encoded)

        assertEquals(document, decoded)
        assertEquals("gesundme-backup", BackupFormat.IDENTIFIER)
        assertEquals(1, BackupFormat.VERSION)
        assertTrue(encoded.contains("\"format\""))
        assertTrue(encoded.contains("\"formatVersion\""))
        assertTrue(encoded.contains("\"createdAtEpochMillis\""))
        assertTrue(encoded.contains("\"timestampEpochMillis\""))
        assertTrue(encoded.contains("\"weightKg\""))
        assertTrue(encoded.contains("\"measurementSystem\""))
        assertTrue(encoded.contains("\"heightCm\""))
        assertTrue(encoded.contains("\"reminderEnabled\""))
        assertTrue(encoded.contains("\"reminderHour\""))
        assertTrue(encoded.contains("\"reminderMinute\""))
        assertFalse(encoded.contains("\"id\""))
        assertFalse(encoded.contains("\"weightUnit\""))
        assertFalse(encoded.contains("\"privacyEnabled\""))
        assertFalse(encoded.contains("\"last_notified_local_date\""))
    }

    @Test
    fun `settings stay absent when the backup carries measurements only`() {
        val document = BackupDocumentDto(
            format = BackupFormat.IDENTIFIER,
            formatVersion = BackupFormat.VERSION,
            createdAtEpochMillis = 1_704_067_200_000L,
            app = BackupAppMetadataDto(
                applicationId = "com.n0wa.gesundme",
                versionName = "1.0",
                versionCode = 1,
            ),
            data = BackupDataDto(weightEntries = emptyList()),
        )

        val encoded = json.encodeToString(BackupDocumentDto.serializer(), document)
        val decoded = json.decodeFromString(BackupDocumentDto.serializer(), encoded)

        assertEquals(document, decoded)
        assertNull(decoded.data.settings)
        assertTrue(decoded.data.weightEntries.isEmpty())
    }

    @Test
    fun `weight stays a Double that a Float cannot represent exactly`() {
        val encoded = """
            {"timestampEpochMillis":1704067200000,"weightKg":84.6}
        """.trimIndent()

        val entry = json.decodeFromString(BackupWeightEntryDto.serializer(), encoded)

        assertEquals(1_704_067_200_000L, entry.timestampEpochMillis)
        assertEquals(84.6, entry.weightKg, 0.0)
        assertTrue(entry.weightKg.toFloat().toDouble() != 84.6)
    }
}
