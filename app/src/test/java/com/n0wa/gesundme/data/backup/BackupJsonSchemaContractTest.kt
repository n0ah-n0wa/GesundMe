package com.n0wa.gesundme.data.backup

import kotlinx.serialization.descriptors.SerialDescriptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Contract tests for the public backup schema, fixtures, and Kotlin DTOs.
 *
 * Schema checks use a test-only Draft 2020-12 subset interpreter. No extra
 * JSON Schema library is added.
 */
class BackupJsonSchemaContractTest {

    private val codec = BackupJsonCodec()
    private val validator = BackupValidator(nowEpochMillis = { 1_704_153_600_000L })
    private val schema = BackupJsonSchemaChecker.load(projectFile(SCHEMA_PATH))

    @Test
    fun `schema declares Draft 2020-12 and documents version 1 semantics`() {
        val schemaText = projectFile(SCHEMA_PATH).readText()
        val docs = projectFile(DOCS_PATH).readText()

        assertEquals(BackupJsonSchemaChecker.DRAFT_2020_12, schema.draft)
        assertTrue(schemaText.contains("\"\$schema\": \"${BackupJsonSchemaChecker.DRAFT_2020_12}\""))
        assertTrue(docs.contains("ignoreUnknownKeys"))
        assertTrue(docs.contains("formatVersion"))
        assertTrue(docs.contains("UnsupportedVersion"))
        assertFalse(schemaText.contains("\"id\""))
        assertFalse(schemaText.contains("privacyEnabled"))
        assertFalse(schemaText.contains("last_notified_local_date"))
        assertFalse(schemaText.contains("weightUnit"))
    }

    @Test
    fun `schema properties match the Kotlin DTO serial names`() {
        assertEquals(serialNames(BackupDocumentDto.serializer().descriptor), schema.propertyNames(""))
        assertEquals(serialNames(BackupAppMetadataDto.serializer().descriptor), schema.propertyNames("app"))
        assertEquals(serialNames(BackupDataDto.serializer().descriptor), schema.propertyNames("data"))
        assertEquals(
            serialNames(BackupWeightEntryDto.serializer().descriptor),
            schema.propertyNames("data.weightEntries[]"),
        )
        assertEquals(serialNames(BackupSettingsDto.serializer().descriptor), schema.propertyNames("data.settings"))
        assertEquals(
            listOf("format", "formatVersion", "createdAtEpochMillis", "app", "data"),
            schema.requiredNames(""),
        )
        assertEquals(listOf("weightEntries"), schema.requiredNames("data"))
    }

    @Test
    fun `full valid backup fixture round trips and matches the schema`() {
        val fixture = readFixture("valid-full.json")
        val decoded = codec.decode(fixture) as BackupDecodeResult.Success
        val encoded = codec.encode(decoded.document)

        assertTrue(schema.validate(fixture).isEmpty())
        assertTrue(schema.validate(encoded).isEmpty())
        assertEquals(decoded.document, (codec.decode(encoded) as BackupDecodeResult.Success).document)
        assertTrue(validator.validate(decoded.document).canMutateDatabase)
        assertEquals("METRIC", decoded.document.data.settings?.measurementSystem)
        assertNoLocalOnlyFields(encoded)
    }

    @Test
    fun `backup without settings and empty history stay valid`() {
        val withoutSettings = codec.decode(readFixture("valid-without-settings.json")) as BackupDecodeResult.Success
        val emptyHistory = codec.decode(readFixture("valid-empty-history.json")) as BackupDecodeResult.Success

        assertTrue(schema.validate(readFixture("valid-without-settings.json")).isEmpty())
        assertTrue(schema.validate(readFixture("valid-empty-history.json")).isEmpty())
        assertNull(withoutSettings.document.data.settings)
        assertTrue(withoutSettings.document.data.weightEntries.isNotEmpty())
        assertTrue(emptyHistory.document.data.weightEntries.isEmpty())
        assertTrue(validator.validate(withoutSettings.document).canMutateDatabase)
        assertTrue(validator.validate(emptyHistory.document).canMutateDatabase)
        assertFalse(codec.encode(withoutSettings.document).contains("\"settings\""))
        assertNoLocalOnlyFields(codec.encode(emptyHistory.document))
    }

    @Test
    fun `wrong format and unsupported version fail the schema and the codec`() {
        val wrongFormat = readFixture("invalid-wrong-format.json")
        val unsupportedVersion = readFixture("invalid-unsupported-version.json")

        assertTrue(schema.validate(wrongFormat).isNotEmpty())
        assertTrue(schema.validate(unsupportedVersion).isNotEmpty())
        assertEquals(BackupCodecError.WrongFormat, (codec.decode(wrongFormat) as BackupDecodeResult.Failure).error)
        assertEquals(
            BackupCodecError.UnsupportedVersion,
            (codec.decode(unsupportedVersion) as BackupDecodeResult.Failure).error,
        )
    }

    @Test
    fun `invalid settings and measurement fixtures fail schema and domain validation`() {
        val invalidSettings = codec.decode(readFixture("invalid-settings.json")) as BackupDecodeResult.Success
        val invalidMeasurement = codec.decode(readFixture("invalid-measurement.json")) as BackupDecodeResult.Success

        assertTrue(schema.validate(readFixture("invalid-settings.json")).isNotEmpty())
        assertTrue(schema.validate(readFixture("invalid-measurement.json")).isNotEmpty())
        assertFalse(validator.validate(invalidSettings.document).canMutateDatabase)
        assertFalse(validator.validate(invalidMeasurement.document).canMutateDatabase)
    }

    @Test
    fun `unknown keys stay accepted for version 1 while a future version is rejected`() {
        val withUnknownKey = readFixture("valid-full.json").replaceFirst(
            "{",
            "{\n  \"producerNote\": \"ignored\",\n",
        )
        val decoded = codec.decode(withUnknownKey)

        assertTrue(schema.validate(withUnknownKey).isEmpty())
        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(
            BackupCodecError.UnsupportedVersion,
            (codec.decode(readFixture("invalid-unsupported-version.json")) as BackupDecodeResult.Failure).error,
        )
    }

    private fun assertNoLocalOnlyFields(encoded: String) {
        assertFalse(encoded.contains("\"id\""))
        assertFalse(encoded.contains("\"weightUnit\""))
        assertFalse(encoded.contains("\"privacyEnabled\""))
        assertFalse(encoded.contains("\"last_notified_local_date\""))
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private fun serialNames(descriptor: SerialDescriptor): List<String> =
        (0 until descriptor.elementsCount).map { descriptor.getElementName(it) }

    private fun readFixture(name: String): String = projectFile("$FIXTURE_DIR/$name").readText()

    private fun projectFile(relativePath: String): File {
        val file = File(projectRoot(), relativePath)
        check(file.exists()) { "Missing $relativePath from ${projectRoot().absolutePath}" }
        return file
    }

    private fun projectRoot(): File {
        var current = File(".").canonicalFile
        repeat(6) {
            if (File(current, "settings.gradle.kts").exists() && File(current, "README.md").exists()) {
                return current
            }
            current = current.parentFile ?: return@repeat
        }
        error("Could not locate repository root from ${File(".").absolutePath}")
    }

    private companion object {
        const val SCHEMA_PATH = "docs/backup/gesundme-backup-v1.schema.json"
        const val DOCS_PATH = "docs/backup/README.md"
        const val FIXTURE_DIR = "docs/backup/fixtures"
    }
}
