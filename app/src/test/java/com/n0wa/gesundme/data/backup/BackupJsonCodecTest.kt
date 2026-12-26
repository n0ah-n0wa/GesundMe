package com.n0wa.gesundme.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonCodecTest {

    private val codec = BackupJsonCodec()

    @Test
    fun `round trip preserves a version 1 document and pretty prints it`() {
        val document = sampleDocument(settings = sampleSettings())

        val encoded = codec.encode(document)
        val decoded = codec.decode(encoded)

        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(document, (decoded as BackupDecodeResult.Success).document)
        assertTrue(encoded.contains("\n"))
        assertTrue(encoded.contains("\"format\": \"gesundme-backup\""))
        assertEquals(encoded, encoded.toByteArray(Charsets.UTF_8).toString(Charsets.UTF_8))
    }

    @Test
    fun `empty history without settings round trips`() {
        val document = sampleDocument(weightEntries = emptyList(), settings = null)

        val decoded = codec.decode(codec.encode(document)) as BackupDecodeResult.Success

        assertTrue(decoded.document.data.weightEntries.isEmpty())
        assertNull(decoded.document.data.settings)
    }

    @Test
    fun `utf8 bytes including a BOM decode to the same document`() {
        val document = sampleDocument(settings = sampleSettings())
        val utf8 = codec.encodeToUtf8(document)
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + utf8

        assertEquals(document, (codec.decode(utf8) as BackupDecodeResult.Success).document)
        assertEquals(document, (codec.decode(withBom) as BackupDecodeResult.Success).document)
    }

    @Test
    fun `unknown keys are ignored when format and version stay supported`() {
        val encoded = codec.encode(sampleDocument(settings = sampleSettings()))
            .replaceFirst("{", "{\n  \"producerNote\": \"ignored\",\n")
            .replace("\"versionName\": \"1.0\"", "\"versionName\": \"1.0\",\n    \"buildLabel\": \"debug\"")

        val decoded = codec.decode(encoded)

        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals("1.0", (decoded as BackupDecodeResult.Success).document.app.versionName)
    }

    @Test
    fun `a different app version name does not reject an otherwise valid backup`() {
        val document = sampleDocument(versionName = "9.9-other")

        val decoded = codec.decode(codec.encode(document)) as BackupDecodeResult.Success

        assertEquals("9.9-other", decoded.document.app.versionName)
    }

    @Test
    fun `wrong format identifier is a typed format error`() {
        val encoded = codec.encode(sampleDocument()).replace("gesundme-backup", "other-backup")

        val decoded = codec.decode(encoded)

        assertTrue(decoded is BackupDecodeResult.Failure)
        assertEquals(BackupCodecError.WrongFormat, (decoded as BackupDecodeResult.Failure).error)
    }

    @Test
    fun `future format version is rejected before the document is treated as version 1`() {
        val encoded = codec.encode(sampleDocument()).replace("\"formatVersion\": 1", "\"formatVersion\": 2")

        val decoded = codec.decode(encoded)

        assertTrue(decoded is BackupDecodeResult.Failure)
        assertEquals(BackupCodecError.UnsupportedVersion, (decoded as BackupDecodeResult.Failure).error)
    }

    @Test
    fun `malformed json is a syntax error and not a domain validation error`() {
        val decoded = codec.decode("{ this is not json")

        assertTrue(decoded is BackupDecodeResult.Failure)
        assertEquals(BackupCodecError.MalformedJson, (decoded as BackupDecodeResult.Failure).error)
        assertFalse(decoded.toString().contains("84.6"))
    }

    @Test
    fun `missing required fields are structural errors`() {
        val decoded = codec.decode(
            """
            {
              "format": "gesundme-backup",
              "formatVersion": 1,
              "createdAtEpochMillis": 1704067200000
            }
            """.trimIndent(),
        )

        assertTrue(decoded is BackupDecodeResult.Failure)
        assertEquals(BackupCodecError.MissingRequiredField, (decoded as BackupDecodeResult.Failure).error)
    }

    @Test
    fun `invalid json utf8 bytes are rejected as malformed`() {
        val decoded = codec.decode(byteArrayOf(0x7B, 0xFF.toByte(), 0x7D))

        assertTrue(decoded is BackupDecodeResult.Failure)
        assertEquals(BackupCodecError.MalformedJson, (decoded as BackupDecodeResult.Failure).error)
    }

    @Test
    fun `codec accepts structurally valid values that domain validation will reject later`() {
        val document = sampleDocument(
            weightEntries = listOf(
                BackupWeightEntryDto(timestampEpochMillis = 1_704_067_200_000L, weightKg = -4.0),
            ),
        )

        val decoded = codec.decode(codec.encode(document)) as BackupDecodeResult.Success

        assertEquals(-4.0, decoded.document.data.weightEntries.single().weightKg, 0.0)
    }

    private fun sampleDocument(
        versionName: String = "1.0",
        weightEntries: List<BackupWeightEntryDto> = listOf(
            BackupWeightEntryDto(timestampEpochMillis = 1_704_067_200_000L, weightKg = 84.6),
        ),
        settings: BackupSettingsDto? = null,
    ): BackupDocumentDto = BackupDocumentDto(
        format = BackupFormat.IDENTIFIER,
        formatVersion = BackupFormat.VERSION,
        createdAtEpochMillis = 1_704_067_200_000L,
        app = BackupAppMetadataDto(
            applicationId = "com.n0wa.gesundme",
            versionName = versionName,
            versionCode = 1,
        ),
        data = BackupDataDto(weightEntries = weightEntries, settings = settings),
    )

    private fun sampleSettings(): BackupSettingsDto = BackupSettingsDto(
        measurementSystem = "METRIC",
        heightCm = 186,
        reminderEnabled = false,
        reminderHour = 9,
        reminderMinute = 0,
    )
}
