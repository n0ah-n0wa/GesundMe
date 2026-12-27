package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvFilePreviewFailure
import com.n0wa.gesundme.domain.backup.CsvFilePreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvPreviewFileError
import com.n0wa.gesundme.domain.backup.CsvPreviewOutcome
import com.n0wa.gesundme.domain.backup.CsvValueParser
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.testing.FixedClockProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CsvPreviewRepositoryTest {
    private lateinit var database: GesundMeDatabase
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, GesundMeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `csv preview reads mapping without writing room`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 2L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val file = File(context.cacheDir, "mapping.csv")
        file.writeText("date,weight\n2024-01-15,84.6\n")

        val outcome = repository().preview(Uri.fromFile(file).toString())

        assertTrue(outcome is CsvFilePreviewOutcome.Parsed)
        val parsed = (outcome as CsvFilePreviewOutcome.Parsed).result
        assertTrue(parsed is CsvPreviewOutcome.NeedsUnitSelection)
        val mapping = parsed as CsvPreviewOutcome.NeedsUnitSelection
        assertEquals(listOf("date", "weight"), mapping.columns)
        assertEquals(0, mapping.mapping.dateColumn)
        assertEquals(1, mapping.mapping.weightColumn)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(70.0f, dao.getAllSnapshot().single().weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `ready csv preview uses shared duplicate policy without writing room`() = runTest {
        val dao = database.weightDao()
        val noon = Instant.parse("2024-01-15T12:00:00Z").toEpochMilli()
        dao.insert(WeightEntryEntity(id = 3L, timestamp = noon, weightKg = 84.6f))
        val file = File(context.cacheDir, "ready.csv")
        file.writeText("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")

        val outcome = repository().preview(
            sourceUri = Uri.fromFile(file).toString(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        )

        assertTrue(outcome is CsvFilePreviewOutcome.Parsed)
        val parsed = outcome as CsvFilePreviewOutcome.Parsed
        assertTrue(parsed.result is CsvPreviewOutcome.Ready)
        val preview = (parsed.result as CsvPreviewOutcome.Ready).preview
        assertEquals(2, preview.validCount)
        assertTrue(preview.canImport)
        assertEquals(1, parsed.mergeDuplicatesSkipped)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(84.6f, dao.getAllSnapshot().single().weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `oversized csv is rejected without writing room`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 9L, timestamp = 1_704_000_000_000L, weightKg = 71.5f))
        val file = File(context.cacheDir, "too-large.csv")
        file.writeBytes(ByteArray((BackupDocumentLimits.MAX_INPUT_BYTES + 1).toInt()) { 'a'.code.toByte() })

        val outcome = repository().preview(Uri.fromFile(file).toString())

        assertEquals(CsvFilePreviewOutcome.Failed(CsvFilePreviewFailure.FileTooLarge), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertTrue(file.delete())
    }

    @Test
    fun `empty header only and missing column files fail without writing room`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 1L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))

        val empty = writeCsv("empty.csv", "")
        val headerOnly = writeCsv("header-only.csv", "date,weight\n")
        val missing = writeCsv("missing.csv", "notes,comment\nhello,world\n")

        assertEquals(
            CsvPreviewOutcome.Failed(CsvPreviewFileError.EmptyFile),
            (repository().preview(Uri.fromFile(empty).toString()) as CsvFilePreviewOutcome.Parsed).result,
        )
        assertEquals(
            CsvPreviewOutcome.Failed(CsvPreviewFileError.HeaderOnly),
            (repository().preview(Uri.fromFile(headerOnly).toString()) as CsvFilePreviewOutcome.Parsed).result,
        )
        assertEquals(
            CsvPreviewOutcome.Failed(CsvPreviewFileError.MissingRequiredColumns),
            (repository().preview(Uri.fromFile(missing).toString()) as CsvFilePreviewOutcome.Parsed).result,
        )
        assertEquals(1, dao.getAllSnapshot().size)
        assertTrue(empty.delete())
        assertTrue(headerOnly.delete())
        assertTrue(missing.delete())
    }

    @Test
    fun `wrong delimiter missing file and non csv bytes fail without crashing`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 2L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val csv = writeCsv("comma.csv", "date,weight\n2024-01-15,84.6\n")
        val json = writeCsv("backup.json", """{"format":"gesundme-backup","weightKg":84.6}""")
        val missing = File(context.cacheDir, "gone.csv")
        if (missing.exists()) {
            assertTrue(missing.delete())
        }

        val wrongDelimiter = repository().preview(
            sourceUri = Uri.fromFile(csv).toString(),
            delimiter = CsvDelimiter.SEMICOLON,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvFilePreviewOutcome.Parsed
        assertEquals(CsvPreviewOutcome.Failed(CsvPreviewFileError.MissingRequiredColumns), wrongDelimiter.result)
        assertEquals(
            CsvFilePreviewOutcome.Failed(CsvFilePreviewFailure.Unreadable),
            repository().preview(Uri.fromFile(missing).toString()),
        )
        assertTrue(repository().preview(Uri.fromFile(json).toString()) is CsvFilePreviewOutcome.Parsed)
        assertEquals(1, dao.getAllSnapshot().size)
        assertTrue(csv.delete())
        assertTrue(json.delete())
    }

    @Test
    fun `partially empty rows become invalid preview rows without writing room`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 5L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val file = writeCsv("partial.csv", "date,weight\n2024-01-15,84.6\n,\n2024-01-16,\n")

        val outcome = repository().preview(
            sourceUri = Uri.fromFile(file).toString(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvFilePreviewOutcome.Parsed
        val preview = (outcome.result as CsvPreviewOutcome.Ready).preview

        assertEquals(1, preview.validCount)
        assertEquals(2, preview.invalidCount)
        assertFalse(preview.canImport)
        assertEquals(1, dao.getAllSnapshot().size)
        assertTrue(file.delete())
    }

    private fun writeCsv(name: String, contents: String): File {
        val file = File(context.cacheDir, name)
        file.writeText(contents)
        return file
    }

    private fun repository(): CsvPreviewRepositoryImpl = CsvPreviewRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        previewBuilder = CsvPreviewBuilder(
            valueParser = CsvValueParser(
                nowEpochMillis = FixedClockProvider(Instant.parse("2024-12-01T10:00:00Z"), ZoneOffset.UTC)::epochMillis,
                zoneId = FixedClockProvider(Instant.parse("2024-12-01T10:00:00Z"), ZoneOffset.UTC)::zoneId,
            ),
        ),
        dao = database.weightDao(),
        policy = ImportPolicy(),
    )
}
