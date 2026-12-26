package com.n0wa.gesundme.data.local.dao

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WeightEntryDaoTest {

    private lateinit var database: GesundMeDatabase
    private lateinit var dao: WeightEntryDao

    private val startInclusive = 1_000L
    private val endExclusive = 2_000L

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GesundMeDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        dao = database.weightDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `getById returns the stored entry and keeps its canonical values`() = runTest {
        val id = dao.insert(
            WeightEntryEntity(
                timestamp = 1_500L,
                weightKg = 81.4f,
            ),
        )

        val loaded = dao.getById(id)

        assertEquals(id, loaded?.id)
        assertEquals(1_500L, loaded?.timestamp)
        assertEquals(81.4f, loaded?.weightKg)
    }

    @Test
    fun `getById returns null when the id is missing`() = runTest {
        dao.insert(WeightEntryEntity(timestamp = 1_500L, weightKg = 70.0f))

        assertNull(dao.getById(999L))
    }

    @Test
    fun `existsInRange is true for an entry at startInclusive`() = runTest {
        dao.insert(WeightEntryEntity(timestamp = startInclusive, weightKg = 70.0f))

        assertTrue(dao.existsInRange(startInclusive, endExclusive))
    }

    @Test
    fun `existsInRange is true for an entry just before endExclusive`() = runTest {
        dao.insert(WeightEntryEntity(timestamp = endExclusive - 1L, weightKg = 70.0f))

        assertTrue(dao.existsInRange(startInclusive, endExclusive))
    }

    @Test
    fun `existsInRange is false for an entry exactly at endExclusive`() = runTest {
        dao.insert(WeightEntryEntity(timestamp = endExclusive, weightKg = 70.0f))

        assertFalse(dao.existsInRange(startInclusive, endExclusive))
    }

    @Test
    fun `getByPeriod includes startInclusive and excludes endExclusive`() = runTest {
        dao.insert(WeightEntryEntity(id = 7L, timestamp = startInclusive, weightKg = 70.0f))
        dao.insert(WeightEntryEntity(id = 8L, timestamp = endExclusive - 1L, weightKg = 71.0f))
        dao.insert(WeightEntryEntity(id = 9L, timestamp = endExclusive, weightKg = 72.0f))

        val entries = dao.getByPeriod(startInclusive, endExclusive).first()

        assertEquals(listOf(8L, 7L), entries.map { it.id })
        assertEquals(listOf(71.0f, 70.0f), entries.map { it.weightKg })
    }

    @Test
    fun `existsInRange is false when the interval is empty`() = runTest {
        dao.insert(WeightEntryEntity(timestamp = startInclusive - 1L, weightKg = 70.0f))
        dao.insert(WeightEntryEntity(timestamp = endExclusive, weightKg = 71.0f))

        assertFalse(dao.existsInRange(startInclusive, endExclusive))
    }

    @Test
    fun `snapshot returns every stored entry`() = runTest {
        dao.insert(WeightEntryEntity(id = 3L, timestamp = 3_000L, weightKg = 73.0f))
        dao.insert(WeightEntryEntity(id = 1L, timestamp = 1_000L, weightKg = 71.0f))
        dao.insert(WeightEntryEntity(id = 2L, timestamp = 1_000L, weightKg = 72.0f))

        val snapshot = dao.getAllSnapshot()

        assertEquals(listOf(1L, 2L, 3L), snapshot.map { it.id })
        assertEquals(listOf(1_000L, 1_000L, 3_000L), snapshot.map { it.timestamp })
        assertEquals(listOf(71.0f, 72.0f, 73.0f), snapshot.map { it.weightKg })
    }

    @Test
    fun `snapshot is empty when the table has no rows`() = runTest {
        assertTrue(dao.getAllSnapshot().isEmpty())
    }

    @Test
    fun `batch insert with id 0 generates local ids and keeps same-timestamp rows`() = runTest {
        val insertedIds = dao.insertAll(
            listOf(
                WeightEntryEntity(id = 0L, timestamp = 1_500L, weightKg = 80.1f),
                WeightEntryEntity(id = 0L, timestamp = 1_500L, weightKg = 80.4f),
            ),
        )

        val snapshot = dao.getAllSnapshot()

        assertEquals(2, insertedIds.size)
        assertEquals(2, insertedIds.distinct().size)
        assertTrue(insertedIds.all { it > 0L })
        assertEquals(insertedIds.sorted(), snapshot.map { it.id }.sorted())
        assertEquals(listOf(80.1f, 80.4f), snapshot.sortedBy { it.weightKg }.map { it.weightKg })
        assertTrue(snapshot.all { it.timestamp == 1_500L })
    }

    @Test
    fun `batch insert with generated ids does not overwrite an unrelated existing row`() = runTest {
        dao.insert(WeightEntryEntity(id = 5L, timestamp = 1_000L, weightKg = 70.0f))

        val insertedIds = dao.insertAll(
            listOf(WeightEntryEntity(id = 0L, timestamp = 2_000L, weightKg = 81.0f)),
        )

        val existing = dao.getById(5L)
        val inserted = dao.getById(insertedIds.single())

        assertEquals(70.0f, existing?.weightKg)
        assertEquals(1_000L, existing?.timestamp)
        assertNotEquals(5L, insertedIds.single())
        assertEquals(81.0f, inserted?.weightKg)
        assertEquals(2, dao.getAllSnapshot().size)
    }

    @Test
    fun `batch insert aborts on a primary key conflict and leaves the existing row unchanged`() = runTest {
        dao.insert(WeightEntryEntity(id = 5L, timestamp = 1_000L, weightKg = 70.0f))

        val thrown = runCatching {
            dao.insertAll(listOf(WeightEntryEntity(id = 5L, timestamp = 2_000L, weightKg = 99.0f)))
        }.exceptionOrNull()

        val existing = dao.getById(5L)

        assertTrue(thrown is SQLiteConstraintException || thrown?.cause is SQLiteConstraintException)
        assertEquals(70.0f, existing?.weightKg)
        assertEquals(1_000L, existing?.timestamp)
        assertEquals(1, dao.getAllSnapshot().size)
    }

    @Test
    fun `clearAll removes every row and leaves later inserts able to generate ids`() = runTest {
        dao.insert(WeightEntryEntity(id = 4L, timestamp = 1_000L, weightKg = 70.0f))
        dao.insertAll(listOf(WeightEntryEntity(id = 0L, timestamp = 2_000L, weightKg = 71.0f)))

        dao.clearAll()

        assertTrue(dao.getAllSnapshot().isEmpty())
        assertFalse(dao.existsInRange(0L, 10_000L))

        val newId = dao.insertAll(listOf(WeightEntryEntity(id = 0L, timestamp = 3_000L, weightKg = 72.0f))).single()

        assertTrue(newId > 0L)
        assertEquals(72.0f, dao.getById(newId)?.weightKg)
    }
}
