package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.domain.backup.BackupPreviewFailure
import com.n0wa.gesundme.domain.backup.BackupPreviewOutcome
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class BackupPreviewRepositoryTest {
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
    fun `valid backup creates a read only preview and leaves room and settings unchanged`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 2L, timestamp = 1_704_000_000_000L, weightKg = 70.0f))
        val settings = TestData.userSettings(heightCm = 181, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val file = writeFixture("valid-full.json")
        val repository = repository()

        val outcome = repository.preview(Uri.fromFile(file).toString())

        assertTrue(outcome is BackupPreviewOutcome.Ready)
        val preview = (outcome as BackupPreviewOutcome.Ready).preview
        assertEquals(1, preview.formatVersion)
        assertEquals(1_704_067_200_000L, preview.createdAtEpochMillis)
        assertEquals(2, preview.entryCount)
        assertEquals(1_704_067_200_000L, preview.earliestTimestampEpochMillis)
        assertEquals(1_704_096_000_000L, preview.latestTimestampEpochMillis)
        assertTrue(preview.settingsPresent)
        assertEquals(0, preview.warningCount)
        assertEquals(0, preview.duplicateCount)
        assertEquals(0, preview.mergeDuplicatesSkipped)
        assertEquals(1, preview.existingEntryCount)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(70.0f, dao.getAllSnapshot().single().weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        assertTrue(file.delete())
    }

    @Test
    fun `wrong format is a blocking error and does not change room`() = runTest {
        assertBlockingFailure("invalid-wrong-format.json", BackupPreviewFailure.WrongFormat)
    }

    @Test
    fun `unsupported version is a blocking error and does not change room`() = runTest {
        assertBlockingFailure("invalid-unsupported-version.json", BackupPreviewFailure.UnsupportedVersion)
    }

    @Test
    fun `invalid fields are a blocking error and do not change room`() = runTest {
        assertBlockingFailure("invalid-measurement.json", BackupPreviewFailure.InvalidFields)
    }

    @Test
    fun `oversized file is a blocking error and does not change room`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 9L, timestamp = 1_704_000_000_000L, weightKg = 71.5f))
        val file = File(context.cacheDir, "too-large-backup.json")
        file.writeBytes(ByteArray((BackupDocumentLimits.MAX_INPUT_BYTES + 1).toInt()) { '{'.code.toByte() })

        val outcome = repository().preview(Uri.fromFile(file).toString())

        assertEquals(BackupPreviewOutcome.Failed(BackupPreviewFailure.FileTooLarge), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(71.5f, dao.getAllSnapshot().single().weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `preview counts exact duplicates against existing history without writing`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 6L, timestamp = 1_704_067_200_000L, weightKg = 84.6f))
        val file = writeFixture("valid-full.json")

        val outcome = repository().preview(Uri.fromFile(file).toString())

        val preview = (outcome as BackupPreviewOutcome.Ready).preview
        assertEquals(1, preview.mergeDuplicatesSkipped)
        assertEquals(0, preview.replaceDuplicatesSkipped)
        assertEquals(1, preview.existingEntryCount)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(84.6f, dao.getAllSnapshot().single().weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `empty history without settings still creates a preview`() = runTest {
        val file = writeFixture("valid-empty-history.json")

        val outcome = repository().preview(Uri.fromFile(file).toString())

        val preview = (outcome as BackupPreviewOutcome.Ready).preview
        assertEquals(0, preview.entryCount)
        assertNull(preview.earliestTimestampEpochMillis)
        assertNull(preview.latestTimestampEpochMillis)
        assertFalse(preview.settingsPresent)
        assertTrue(file.delete())
    }

    private suspend fun assertBlockingFailure(fixture: String, failure: BackupPreviewFailure) {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 4L, timestamp = 1_704_000_000_000L, weightKg = 68.2f))
        val file = writeFixture(fixture)

        val outcome = repository().preview(Uri.fromFile(file).toString())

        assertEquals(BackupPreviewOutcome.Failed(failure), outcome)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(68.2f, dao.getAllSnapshot().single().weightKg)
        assertTrue(file.delete())
    }

    private fun repository(): BackupPreviewRepositoryImpl = BackupPreviewRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        codec = BackupJsonCodec(),
        validator = BackupValidator(
            nowEpochMillis = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)::epochMillis,
        ),
        dao = database.weightDao(),
        policy = com.n0wa.gesundme.domain.backup.ImportPolicy(),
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
}
