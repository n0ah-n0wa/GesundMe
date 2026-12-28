package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.core.notification.SharedPreferencesLastNotifiedLocalDateStore
import com.n0wa.gesundme.data.datastore.UserPreferencesDataStore
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.data.repository.SettingsRepositoryImpl
import com.n0wa.gesundme.domain.backup.BackupImportOutcome
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.testing.FakeReminderGateway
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
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrossFeatureImportIntegrationTest {
    private lateinit var database: GesundMeDatabase
    private lateinit var context: Context
    private lateinit var dataStoreRepository: SettingsRepositoryImpl
    private lateinit var lastNotifiedStore: SharedPreferencesLastNotifiedLocalDateStore

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, GesundMeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dataStoreRepository = SettingsRepositoryImpl(UserPreferencesDataStore(context))
        lastNotifiedStore = SharedPreferencesLastNotifiedLocalDateStore(context)
        dataStoreRepository.updateSettings(TestData.userSettings(heightCm = 170, privacyEnabled = true))
        context.getSharedPreferences(
            SharedPreferencesLastNotifiedLocalDateStore.PREFERENCES_NAME,
            Context.MODE_PRIVATE,
        ).edit().clear().commit()
    }

    @After
    fun tearDown() = runTest {
        dataStoreRepository.updateSettings(TestData.userSettings())
        context.getSharedPreferences(
            SharedPreferencesLastNotifiedLocalDateStore.PREFERENCES_NAME,
            Context.MODE_PRIVATE,
        ).edit().clear().commit()
        database.close()
    }

    @Test
    fun `settings restore keeps the local privacy lock in datastore`() = runTest {
        val file = writeFixture("valid-full.json")

        val outcome = repository().importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        ) as BackupImportOutcome.Completed

        val stored = dataStoreRepository.getSettings().first()
        assertTrue(outcome.summary.settingsRestored)
        assertEquals(186, stored.heightCm)
        assertTrue(stored.privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `reminder enable with permission schedules through the existing gateway`() = runTest {
        val gateway = FakeReminderGateway(permissionGranted = true)
        val file = writeBackup(reminderEnabled = true, reminderHour = 8, reminderMinute = 15)

        repository(reminderGateway = gateway).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        val stored = dataStoreRepository.getSettings().first()
        assertTrue(stored.reminderEnabled)
        assertEquals(8, stored.reminderHour)
        assertEquals(15, stored.reminderMinute)
        assertEquals(1, gateway.scheduleCalls)
        assertEquals(8, gateway.scheduledHour)
        assertEquals(15, gateway.scheduledMinute)
        assertEquals(0, gateway.cancelCalls)
        assertTrue(file.delete())
    }

    @Test
    fun `reminder enable without permission follows the settings policy through the gateway`() = runTest {
        val gateway = FakeReminderGateway(permissionGranted = false)
        val file = writeBackup(reminderEnabled = true, reminderHour = 8, reminderMinute = 15)

        repository(reminderGateway = gateway).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        val stored = dataStoreRepository.getSettings().first()
        assertFalse(stored.reminderEnabled)
        assertEquals(0, gateway.scheduleCalls)
        assertTrue(gateway.cancelCalls >= 1)
        assertTrue(file.delete())
    }

    @Test
    fun `reminder disable cancels through the existing gateway`() = runTest {
        dataStoreRepository.updateSettings(
            TestData.userSettings(heightCm = 170, reminderEnabled = true, privacyEnabled = true),
        )
        val gateway = FakeReminderGateway(permissionGranted = true)
        val file = writeBackup(reminderEnabled = false)

        repository(reminderGateway = gateway).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        assertFalse(dataStoreRepository.getSettings().first().reminderEnabled)
        assertEquals(0, gateway.scheduleCalls)
        assertEquals(1, gateway.cancelCalls)
        assertTrue(file.delete())
    }

    @Test
    fun `already enabled reminder without permission keeps the preference and does not schedule`() = runTest {
        dataStoreRepository.updateSettings(
            TestData.userSettings(heightCm = 170, reminderEnabled = true, privacyEnabled = true),
        )
        val gateway = FakeReminderGateway(permissionGranted = false)
        val file = writeBackup(reminderEnabled = true, reminderHour = 6, reminderMinute = 10)

        repository(reminderGateway = gateway).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        val stored = dataStoreRepository.getSettings().first()
        assertTrue(stored.reminderEnabled)
        assertEquals(6, stored.reminderHour)
        assertEquals(10, stored.reminderMinute)
        assertEquals(0, gateway.scheduleCalls)
        assertTrue(gateway.cancelCalls >= 1)
        assertTrue(file.delete())
    }

    @Test
    fun `datastore failure after room commit is reported as partial success`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 21L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val failing = FailingSettingsRepository(dataStoreRepository)
        val file = writeFixture("valid-full.json")

        val outcome = repository(settingsRepository = failing).importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = true,
        )

        val partial = outcome as BackupImportOutcome.PartialSettingsFailure
        assertEquals(2, partial.summary.added)
        assertEquals(1, partial.summary.replacedDeleted)
        assertTrue(partial.summary.settingsRestoreAttempted)
        assertFalse(partial.summary.settingsRestored)
        assertEquals("Weight history was imported, but settings were not restored.", partial.message)
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(dao.getAllSnapshot().none { it.id == 21L })
        assertEquals(170, dataStoreRepository.getSettings().first().heightCm)
        assertTrue(dataStoreRepository.getSettings().first().privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `retrying only settings after replace does not import weights again`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 21L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val failing = FailingSettingsRepository(dataStoreRepository)
        val file = writeFixture("valid-full.json")
        val sourceUri = Uri.fromFile(file).toString()
        val repository = repository(settingsRepository = failing)

        repository.importBackup(sourceUri, ImportMode.Replace, restoreSettings = true)
        val afterReplace = dao.getAllSnapshot().map { it.id to it.weightKg }
        failing.failUpdates = false
        val retry = repository.retrySettingsRestore(sourceUri) as BackupImportOutcome.Completed

        assertEquals(afterReplace, dao.getAllSnapshot().map { it.id to it.weightKg })
        assertEquals(2, dao.getAllSnapshot().size)
        assertTrue(retry.summary.settingsRestored)
        assertEquals(0, retry.summary.added)
        assertEquals(0, retry.summary.replacedDeleted)
        assertEquals(186, dataStoreRepository.getSettings().first().heightCm)
        assertTrue(dataStoreRepository.getSettings().first().privacyEnabled)
        assertTrue(file.delete())
    }

    @Test
    fun `reminder delivery state is not transferred by settings restore`() = runTest {
        val notifiedOn = LocalDate.of(2024, 6, 1)
        lastNotifiedStore.markNotified(notifiedOn)
        val file = writeBackup(reminderEnabled = true, reminderHour = 8, reminderMinute = 15)

        repository().importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = true,
        )

        assertEquals(notifiedOn, lastNotifiedStore.lastNotified())
        assertTrue(file.delete())
    }

    @Test
    fun `android os backup policy files stay unchanged`() {
        val manifest = readProjectFile("app/src/main/AndroidManifest.xml")
        val backupRules = readProjectFile("app/src/main/res/xml/backup_rules.xml")
        val extractionRules = readProjectFile("app/src/main/res/xml/data_extraction_rules.xml")

        assertTrue(manifest.contains("android:allowBackup=\"true\""))
        assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
        assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
        assertTrue(backupRules.contains("Sample backup rules file"))
        assertTrue(extractionRules.contains("Sample data extraction rules file"))
        assertTrue(extractionRules.contains("<!-- TODO: Use <include> and <exclude>"))
    }

    private fun repository(
        settingsRepository: SettingsRepository = dataStoreRepository,
        reminderGateway: FakeReminderGateway = FakeReminderGateway(),
    ): BackupImportRepositoryImpl = BackupImportRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        codec = BackupJsonCodec(),
        validator = BackupValidator(
            nowEpochMillis = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)::epochMillis,
        ),
        importAdapter = WeightHistoryImportAdapter(database, database.weightDao(), ImportPolicy()),
        settingsRestoreCoordinator = SettingsRestoreCoordinator(settingsRepository, reminderGateway),
    )

    private fun writeFixture(name: String): File {
        val file = File(context.cacheDir, name)
        file.writeText(projectFixture(name).readText())
        return file
    }

    private fun writeBackup(reminderEnabled: Boolean, reminderHour: Int = 9, reminderMinute: Int = 0): File {
        val file = File(context.cacheDir, "reminder-restore.json")
        file.writeText(
            """
            {
              "format": "gesundme-backup",
              "formatVersion": 1,
              "createdAtEpochMillis": 1704067200000,
              "app": {
                "applicationId": "com.n0wa.gesundme",
                "versionName": "1.0",
                "versionCode": 1
              },
              "data": {
                "weightEntries": [
                  {
                    "timestampEpochMillis": 1704067200000,
                    "weightKg": 84.6
                  }
                ],
                "settings": {
                  "measurementSystem": "METRIC",
                  "heightCm": 186,
                  "reminderEnabled": $reminderEnabled,
                  "reminderHour": $reminderHour,
                  "reminderMinute": $reminderMinute
                }
              }
            }
            """.trimIndent(),
        )
        return file
    }

    private fun projectFixture(name: String): File {
        val candidates = listOf(
            File("docs/backup/fixtures/$name"),
            File("../docs/backup/fixtures/$name"),
        )
        return candidates.first { it.isFile }
    }

    private fun readProjectFile(relativePath: String): String {
        val candidates = listOf(
            File(relativePath),
            File("..", relativePath),
            File("C:/Workspace/GesundMe", relativePath),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Missing $relativePath from ${File(".").absolutePath}")
        return file.readText()
    }

    private class FailingSettingsRepository(private val delegate: SettingsRepository) : SettingsRepository {
        var failUpdates: Boolean = true

        override fun getSettings(): Flow<UserSettings> = delegate.getSettings()

        override suspend fun updateSettings(settings: UserSettings) {
            if (failUpdates) {
                error("forced settings write failure")
            }
            delegate.updateSettings(settings)
        }
    }
}
