package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.backup.BackupImportFailure
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
class BackupImportRepositoryTest {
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
    fun `merge import writes validated measurements and leaves settings unchanged`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 3L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeFixture("valid-full.json")
        val repository = repository(settingsRepository)

        val outcome = repository.importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = false,
        )

        val completed = outcome as BackupImportOutcome.Completed
        assertEquals(ImportMode.Merge, completed.summary.mode)
        assertEquals(2, completed.summary.added)
        assertEquals(0, completed.summary.duplicatesSkipped)
        assertEquals(0, completed.summary.replacedDeleted)
        assertFalse(completed.summary.settingsRestoreAttempted)
        assertFalse(completed.summary.settingsRestored)
        assertEquals(3, dao.getAllSnapshot().size)
        assertEquals(70.0f, dao.getById(3L)?.weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `merge import skips exact duplicates against existing history`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 6L, timestamp = 1_704_067_200_000L, weightKg = 84.6f))
        val file = writeFixture("valid-full.json")

        val outcome = repository(FakeSettingsRepository(TestData.userSettings())).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = false,
        ) as BackupImportOutcome.Completed

        assertEquals(1, outcome.summary.added)
        assertEquals(1, outcome.summary.duplicatesSkipped)
        assertEquals(2, dao.getAllSnapshot().size)
        assertEquals(6L, dao.getById(6L)?.id)
        assertTrue(file.delete())
    }

    @Test
    fun `replace import deletes current history and inserts the backup once`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 21L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val file = writeFixture("valid-full.json")

        val outcome = repository(FakeSettingsRepository(TestData.userSettings())).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = false,
        ) as BackupImportOutcome.Completed

        assertEquals(2, outcome.summary.added)
        assertEquals(0, outcome.summary.duplicatesSkipped)
        assertEquals(1, outcome.summary.replacedDeleted)
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(dao.getAllSnapshot().none { it.id == 21L })
        assertTrue(file.delete())
    }

    @Test
    fun `replace with an empty backup empties history`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 8L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val file = writeFixture("valid-empty-history.json")

        val outcome = repository(FakeSettingsRepository(TestData.userSettings())).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = false,
        ) as BackupImportOutcome.Completed

        assertEquals(0, outcome.summary.added)
        assertEquals(1, outcome.summary.replacedDeleted)
        assertEquals(0, dao.getAllSnapshot().size)
        assertTrue(file.delete())
    }

    @Test
    fun `invalid backup fails without changing room or settings`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 4L, timestamp = 1_704_000_000_000L, weightKg = 68.2f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeFixture("invalid-measurement.json")

        val outcome = repository(settingsRepository).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = true,
        )

        assertEquals(BackupImportOutcome.Failed(BackupImportFailure.InvalidFields), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(68.2f, dao.getById(4L)?.weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `settings restore writes portable fields and keeps local privacy`() = runTest {
        val settingsRepository = FakeSettingsRepository(
            TestData.userSettings(
                heightCm = 170,
                privacyEnabled = true,
                measurementSystem = MeasurementSystem.METRIC,
            ),
        )
        val file = writeFixture("valid-full.json")

        val outcome = repository(settingsRepository).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        ) as BackupImportOutcome.Completed

        assertTrue(outcome.summary.settingsRestoreAttempted)
        assertTrue(outcome.summary.settingsRestored)
        assertEquals(186, settingsRepository.snapshot().heightCm)
        assertTrue(settingsRepository.snapshot().privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `settings write failure after room commit is reported as partial success`() = runTest {
        val dao = database.weightDao()
        val settingsRepository = FailingSettingsRepository(
            FakeSettingsRepository(TestData.userSettings(heightCm = 170, privacyEnabled = true)),
        )
        val file = writeFixture("valid-full.json")

        val outcome = repository(settingsRepository).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        val partial = outcome as BackupImportOutcome.PartialSettingsFailure
        assertEquals(2, partial.summary.added)
        assertTrue(partial.summary.settingsRestoreAttempted)
        assertFalse(partial.summary.settingsRestored)
        assertEquals("Weight history was imported, but settings were not restored.", partial.message)
        assertEquals(2, dao.getAllSnapshot().size)
        assertEquals(170, settingsRepository.snapshot().heightCm)
        assertTrue(settingsRepository.snapshot().privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `settings restore can be retried without repeating the measurement import`() = runTest {
        val dao = database.weightDao()
        val delegate = FakeSettingsRepository(TestData.userSettings(heightCm = 170, privacyEnabled = true))
        val settingsRepository = FailingSettingsRepository(delegate)
        val file = writeFixture("valid-full.json")
        val repository = repository(settingsRepository)
        val sourceUri = Uri.fromFile(file).toString()

        repository.importBackup(sourceUri, ImportMode.Merge, restoreSettings = true)
        settingsRepository.failUpdates = false
        val retry = repository.retrySettingsRestore(sourceUri) as BackupImportOutcome.Completed

        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(retry.summary.settingsRestored)
        assertEquals(186, delegate.snapshot().heightCm)
        assertTrue(delegate.snapshot().privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `database failure rolls back history and does not restore settings`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 15L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 170, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeFixture("valid-full.json")
        val repository = repository(
            settingsRepository = settingsRepository,
            importAdapter = WeightHistoryImportAdapter(database, InsertFailingDao(dao), ImportPolicy()),
        )

        val outcome = repository.importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = true,
        )

        assertEquals(BackupImportOutcome.Failed(BackupImportFailure.DatabaseFailed), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(15L, dao.getAllSnapshot().single().id)
        assertEquals(70.0f, dao.getById(15L)?.weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `committed import is visible through the existing weight flow`() = runTest {
        val weightRepository = WeightRepositoryImpl(database.weightDao())
        val file = writeFixture("valid-full.json")
        assertEquals(0, weightRepository.getAll().first().size)

        repository(FakeSettingsRepository(TestData.userSettings())).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = false,
        )

        val entries = weightRepository.getAll().first()
        assertEquals(2, entries.size)
        assertEquals(listOf(84.4f, 84.6f), entries.map { it.weightKg })
        assertTrue(file.delete())
    }

    private fun repository(
        settingsRepository: SettingsRepository,
        importAdapter: WeightHistoryImportAdapter = WeightHistoryImportAdapter(
            database,
            database.weightDao(),
            ImportPolicy(),
        ),
    ): BackupImportRepositoryImpl = BackupImportRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        codec = BackupJsonCodec(),
        validator = BackupValidator(
            nowEpochMillis = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)::epochMillis,
        ),
        importAdapter = importAdapter,
        settingsRestoreCoordinator = SettingsRestoreCoordinator(settingsRepository, FakeReminderGateway()),
    )

    private fun writeFixture(name: String): File {
        val file = File(context.cacheDir, name)
        file.writeText(projectFixture(name).readText())
        return file
    }

    private fun projectFixture(name: String): File {
        val candidates = listOf(
            File("docs/backup/fixtures/$name"),
            File("../docs/backup/fixtures/$name"),
        )
        return candidates.first { it.isFile }
    }

    private class InsertFailingDao(private val delegate: WeightEntryDao) : WeightEntryDao by delegate {
        override suspend fun insertAll(entries: List<WeightEntryEntity>): List<Long> {
            error("forced insert failure")
        }
    }

    private class FailingSettingsRepository(private val delegate: FakeSettingsRepository) : SettingsRepository {
        var failUpdates: Boolean = true

        override fun getSettings(): Flow<UserSettings> = delegate.getSettings()

        override suspend fun updateSettings(settings: UserSettings) {
            if (failUpdates) {
                error("forced settings write failure")
            }
            delegate.updateSettings(settings)
        }

        fun snapshot(): UserSettings = delegate.snapshot()
    }
}
