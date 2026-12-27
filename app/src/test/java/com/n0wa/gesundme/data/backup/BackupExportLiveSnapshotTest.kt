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
class BackupExportLiveSnapshotTest {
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
    fun `export reads room and settings without writing them and uses the content resolver sink`() = runTest {
        val dao = database.weightDao()
        dao.insert(WeightEntryEntity(id = 3L, timestamp = 1_704_067_200_000L, weightKg = 80.1f))
        val settings = TestData.userSettings(heightCm = 181, privacyEnabled = true)
        val settingsRepository = FakeSettingsRepository(settings)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "export-live.json")
        file.writeBytes(ByteArray(0))
        val documents = ContentResolverBackupDocuments(context.contentResolver)
        val coordinator = BackupExportCoordinator(
            snapshotSource = DaoBackupExportSnapshotSource(dao, settingsRepository),
            clock = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC),
            appMetadata = BackupAppMetadataDto("com.n0wa.gesundme", "1.0", 1),
        )

        coordinator.export(documents.sink(Uri.fromFile(file)))

        assertTrue(coordinator.state.value is BackupExportState.Success)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(80.1f, dao.getAllSnapshot().single().weightKg)
        assertEquals(settings, settingsRepository.snapshot())
        val decoded = BackupJsonCodec().decode(file.readBytes())
        assertTrue(decoded is BackupDecodeResult.Success)
        assertEquals(1, (decoded as BackupDecodeResult.Success).document.data.weightEntries.size)
        assertTrue(file.delete())
    }
}
