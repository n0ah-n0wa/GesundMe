package com.n0wa.gesundme.data.local.dao

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import kotlinx.coroutines.flow.first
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
}
