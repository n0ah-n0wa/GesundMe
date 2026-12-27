package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.TestData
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
class BackupExportSafDestinationTest {
    private lateinit var database: GesundMeDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GesundMeDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `export writes the chosen destination and the json passes codec and validator`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 5L, timestamp = 1_704_067_200_000L, weightKg = 79.4f))
        val settingsRepository = FakeSettingsRepository(TestData.userSettings(heightCm = 178))
        val context = ApplicationProvider.getApplicationContext<Context>()
        val destination = File(context.cacheDir, "saf-destination.json")
        destination.writeBytes(ByteArray(0))
        val unused = File(context.cacheDir, "unused-destination.json")
        unused.writeText("untouched")
        val repository = BackupExportRepositoryImpl(
            coordinator = BackupExportCoordinator(
                snapshotSource = DaoBackupExportSnapshotSource(dao, settingsRepository),
                clock = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC),
                appMetadata = BackupAppMetadataDto("com.n0wa.gesundme", "1.0", 1),
            ),
            documents = ContentResolverBackupDocuments(context.contentResolver),
        )

        val outcome = repository.export(Uri.fromFile(destination).toString())
        val decoded = BackupJsonCodec().decode(destination.readBytes())
        val validator = BackupValidator(nowEpochMillis = { Instant.parse("2026-06-16T00:00:00Z").toEpochMilli() })

        assertTrue(outcome is com.n0wa.gesundme.domain.backup.BackupExportOutcome.Success)
        assertTrue(decoded is BackupDecodeResult.Success)
        val validation = validator.validate((decoded as BackupDecodeResult.Success).document)
        assertTrue(validation.canMutateDatabase)
        assertEquals(1, (decoded as BackupDecodeResult.Success).document.data.weightEntries.size)
        assertEquals("untouched", unused.readText())
        assertTrue(destination.delete())
        assertTrue(unused.delete())
    }
}
