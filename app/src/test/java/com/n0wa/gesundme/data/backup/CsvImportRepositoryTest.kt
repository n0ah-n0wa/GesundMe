package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvImportFailure
import com.n0wa.gesundme.domain.backup.CsvImportOutcome
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvValueParser
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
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
class CsvImportRepositoryTest {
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
    fun `merge import writes valid csv rows and leaves settings unchanged`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 3L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true, measurementSystem = MeasurementSystem.METRIC)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")

        val outcome = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvImportOutcome.Completed

        assertEquals(ImportMode.Merge, outcome.summary.mode)
        assertEquals(2, outcome.summary.added)
        assertEquals(0, outcome.summary.inputDuplicatesSkipped)
        assertEquals(0, outcome.summary.existingDuplicatesSkipped)
        assertEquals(0, outcome.summary.skippedInvalidRows)
        assertEquals(0, outcome.summary.replacedDeleted)
        assertEquals(3, dao.getAllSnapshot().size)
        assertEquals(70.0f, dao.getById(3L)?.weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `merge import rechecks existing duplicates inside the transaction`() = runTest {
        val dao = database.weightDao()
        val noon = Instant.parse("2024-01-15T12:00:00Z").toEpochMilli()
        dao.insert(WeightEntryEntity(id = 6L, timestamp = noon, weightKg = 84.6f))
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")

        val outcome = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvImportOutcome.Completed

        assertEquals(1, outcome.summary.added)
        assertEquals(0, outcome.summary.inputDuplicatesSkipped)
        assertEquals(1, outcome.summary.existingDuplicatesSkipped)
        assertEquals(2, dao.getAllSnapshot().size)
        assertEquals(6L, dao.getById(6L)?.id)
        assertTrue(file.delete())
    }

    @Test
    fun `merge import reports in-file duplicates separately from existing duplicates`() = runTest {
        val dao = database.weightDao()
        val noon = Instant.parse("2024-01-15T12:00:00Z").toEpochMilli()
        dao.insert(WeightEntryEntity(id = 8L, timestamp = noon, weightKg = 84.6f))
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-15,84.6\n2024-01-16,83.9\n")

        val outcome = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvImportOutcome.Completed

        assertEquals(1, outcome.summary.added)
        assertEquals(1, outcome.summary.inputDuplicatesSkipped)
        assertEquals(1, outcome.summary.existingDuplicatesSkipped)
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(file.delete())
    }

    @Test
    fun `replace import deletes current history and inserts unique csv rows`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 21L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-15,84.6\n2024-01-16,83.9\n")

        val outcome = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvImportOutcome.Completed

        assertEquals(2, outcome.summary.added)
        assertEquals(1, outcome.summary.inputDuplicatesSkipped)
        assertEquals(0, outcome.summary.existingDuplicatesSkipped)
        assertEquals(1, outcome.summary.replacedDeleted)
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(dao.getAllSnapshot().none { it.id == 21L })
        assertTrue(file.delete())
    }

    @Test
    fun `invalid rows block import unless valid only is chosen`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 4L, timestamp = 1_704_000_000_000L, weightKg = 68.2f))
        val file = writeCsv("date,weight\n2024-01-15,84.6\nbad,84.1\n")

        val blocked = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            validOnly = false,
        )

        assertEquals(CsvImportOutcome.Failed(CsvImportFailure.InvalidRows), blocked)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(68.2f, dao.getById(4L)?.weightKg)

        val accepted = repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            validOnly = true,
        ) as CsvImportOutcome.Completed

        assertEquals(1, accepted.summary.added)
        assertEquals(1, accepted.summary.skippedInvalidRows)
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(file.delete())
    }

    @Test
    fun `database failure rolls back csv replace and leaves settings unchanged`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 15L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeCsv("date,weight\n2024-01-15,84.6\n")

        val outcome = repository(
            importAdapter = WeightHistoryImportAdapter(database, InsertFailingDao(dao), ImportPolicy()),
        ).importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        )

        assertEquals(CsvImportOutcome.Failed(CsvImportFailure.DatabaseFailed), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(15L, dao.getAllSnapshot().single().id)
        assertEquals(70.0f, dao.getById(15L)?.weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `committed csv import is visible through the existing weight flow`() = runTest {
        val weightRepository = WeightRepositoryImpl(database.weightDao())
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")
        assertEquals(0, weightRepository.getAll().first().size)

        repository().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        )

        val entries = weightRepository.getAll().first()
        assertEquals(2, entries.size)
        assertEquals(listOf(83.9f, 84.6f), entries.map { it.weightKg })
        assertTrue(file.delete())
    }

    @Test
    fun `empty header only and unreadable csv files do not change room or settings`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 7L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val empty = writeCsv("")
        val headerOnly = File(context.cacheDir, "header-only.csv").also { it.writeText("date,weight\n") }
        val missing = File(context.cacheDir, "missing-import.csv")
        if (missing.exists()) {
            assertTrue(missing.delete())
        }

        assertEquals(
            CsvImportOutcome.Failed(CsvImportFailure.InvalidFields),
            repository().importCsv(
                sourceUri = Uri.fromFile(empty).toString(),
                mode = ImportMode.Replace,
                columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            ),
        )
        assertEquals(
            CsvImportOutcome.Failed(CsvImportFailure.InvalidFields),
            repository().importCsv(
                sourceUri = Uri.fromFile(headerOnly).toString(),
                mode = ImportMode.Merge,
                columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            ),
        )
        assertEquals(
            CsvImportOutcome.Failed(CsvImportFailure.Unreadable),
            repository().importCsv(
                sourceUri = Uri.fromFile(missing).toString(),
                mode = ImportMode.Merge,
                columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            ),
        )
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(7L, dao.getById(7L)?.id)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(empty.delete())
        assertTrue(headerOnly.delete())
    }

    private fun repository(
        importAdapter: WeightHistoryImportAdapter = WeightHistoryImportAdapter(
            database,
            database.weightDao(),
            ImportPolicy(),
        ),
    ): CsvImportRepositoryImpl = CsvImportRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        previewBuilder = CsvPreviewBuilder(
            valueParser = CsvValueParser(
                nowEpochMillis = FixedClockProvider(Instant.parse("2024-12-01T10:00:00Z"), ZoneOffset.UTC)::epochMillis,
                zoneId = FixedClockProvider(Instant.parse("2024-12-01T10:00:00Z"), ZoneOffset.UTC)::zoneId,
            ),
        ),
        importAdapter = importAdapter,
    )

    private fun writeCsv(contents: String): File {
        val file = File(context.cacheDir, "import.csv")
        file.writeText(contents)
        return file
    }

    private class InsertFailingDao(private val delegate: WeightEntryDao) : WeightEntryDao by delegate {
        override suspend fun insertAll(entries: List<WeightEntryEntity>): List<Long> {
            error("forced insert failure")
        }
    }
}
