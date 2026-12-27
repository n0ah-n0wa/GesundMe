package com.n0wa.gesundme.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.domain.backup.ImportMeasurement
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeightHistoryImportAdapterTest {

    private lateinit var database: GesundMeDatabase
    private lateinit var dao: WeightEntryDao
    private lateinit var adapter: WeightHistoryImportAdapter

    private val morning = 1_704_067_200_000L
    private val evening = morning + 8 * 60 * 60 * 1000L

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GesundMeDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        dao = database.weightDao()
        adapter = WeightHistoryImportAdapter(database, dao, ImportPolicy())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `merge adds new measurements and assigns generated ids`() = runTest {
        val existingId = dao.insert(WeightEntryEntity(id = 11L, timestamp = morning, weightKg = 70.0f))

        val result = adapter.importMeasurements(
            mode = ImportMode.Merge,
            incoming = listOf(ImportMeasurement(evening, 81.2)),
        )
        val snapshot = dao.getAllSnapshot()
        val inserted = snapshot.single { it.timestamp == evening }

        assertEquals(ImportMode.Merge, result.mode)
        assertEquals(1, result.incoming)
        assertEquals(1, result.added)
        assertEquals(0, result.duplicatesSkipped)
        assertEquals(0, result.rejectedRows)
        assertEquals(0, result.replacedDeleted)
        assertEquals(2, snapshot.size)
        assertEquals(11L, existingId)
        assertEquals(70.0f, dao.getById(11L)?.weightKg)
        assertTrue(inserted.id > 0L)
        assertNotEquals(11L, inserted.id)
        assertEquals(81.2f, inserted.weightKg)
    }

    @Test
    fun `merge skips exact duplicates and keeps the existing row unchanged`() = runTest {
        dao.insert(WeightEntryEntity(id = 4L, timestamp = morning, weightKg = 80.0f))

        val result = adapter.importMeasurements(
            mode = ImportMode.Merge,
            incoming = listOf(
                ImportMeasurement(morning, 80.0),
                ImportMeasurement(morning, 80.0004),
            ),
        )

        assertEquals(2, result.incoming)
        assertEquals(0, result.added)
        assertEquals(2, result.duplicatesSkipped)
        assertEquals(0, result.replacedDeleted)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(4L, dao.getAllSnapshot().single().id)
        assertEquals(80.0f, dao.getById(4L)?.weightKg)
    }

    @Test
    fun `merge keeps different readings from the same day and the same timestamp with a different weight`() = runTest {
        dao.insert(WeightEntryEntity(id = 2L, timestamp = morning, weightKg = 80.0f))

        val result = adapter.importMeasurements(
            mode = ImportMode.Merge,
            incoming = listOf(
                ImportMeasurement(evening, 80.0),
                ImportMeasurement(morning, 81.5),
            ),
        )
        val snapshot = dao.getAllSnapshot()

        assertEquals(2, result.added)
        assertEquals(0, result.duplicatesSkipped)
        assertEquals(3, snapshot.size)
        assertEquals(listOf(80.0f, 81.5f, 80.0f), snapshot.map { it.weightKg })
        assertEquals(2L, snapshot.first().id)
    }

    @Test
    fun `replace clears existing rows and inserts the validated set with new ids`() = runTest {
        dao.insert(WeightEntryEntity(id = 21L, timestamp = morning, weightKg = 70.0f))
        dao.insert(WeightEntryEntity(id = 22L, timestamp = evening, weightKg = 71.0f))

        val result = adapter.importMeasurements(
            mode = ImportMode.Replace,
            incoming = listOf(
                ImportMeasurement(morning, 80.0),
                ImportMeasurement(morning, 80.0),
                ImportMeasurement(evening, 79.5),
            ),
            rejectedRows = 1,
        )
        val snapshot = dao.getAllSnapshot()

        assertEquals(ImportMode.Replace, result.mode)
        assertEquals(4, result.incoming)
        assertEquals(2, result.added)
        assertEquals(1, result.duplicatesSkipped)
        assertEquals(1, result.rejectedRows)
        assertEquals(2, result.replacedDeleted)
        assertEquals(2, snapshot.size)
        assertTrue(snapshot.none { it.id == 21L || it.id == 22L })
        assertTrue(snapshot.all { it.id > 0L })
        assertEquals(listOf(80.0f, 79.5f), snapshot.map { it.weightKg })
    }

    @Test
    fun `merge never clears or rewrites existing rows`() = runTest {
        dao.insert(WeightEntryEntity(id = 8L, timestamp = morning, weightKg = 70.0f))

        adapter.importMeasurements(
            mode = ImportMode.Merge,
            incoming = listOf(ImportMeasurement(evening, 72.0)),
        )

        assertEquals(70.0f, dao.getById(8L)?.weightKg)
        assertEquals(morning, dao.getById(8L)?.timestamp)
        assertEquals(2, dao.getAllSnapshot().size)
    }

    @Test
    fun `replace rolls back the cleared history when insert fails`() = runTest {
        dao.insert(WeightEntryEntity(id = 15L, timestamp = morning, weightKg = 70.0f))
        val failingAdapter = WeightHistoryImportAdapter(database, InsertFailingDao(dao), ImportPolicy())

        val thrown = runCatching {
            failingAdapter.importMeasurements(
                mode = ImportMode.Replace,
                incoming = listOf(ImportMeasurement(evening, 81.0)),
            )
        }.exceptionOrNull()

        assertTrue(thrown is IllegalStateException)
        assertEquals(1, dao.getAllSnapshot().size)
        assertEquals(15L, dao.getAllSnapshot().single().id)
        assertEquals(70.0f, dao.getById(15L)?.weightKg)
    }

    private class InsertFailingDao(private val delegate: WeightEntryDao) : WeightEntryDao by delegate {
        override suspend fun insertAll(entries: List<WeightEntryEntity>): List<Long> {
            error("forced insert failure")
        }
    }
}
