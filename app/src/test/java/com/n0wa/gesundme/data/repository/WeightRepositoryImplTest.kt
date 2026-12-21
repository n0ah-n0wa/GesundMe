package com.n0wa.gesundme.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.domain.model.WeightEntry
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
class WeightRepositoryImplTest {

    private lateinit var database: GesundMeDatabase
    private lateinit var repository: WeightRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            GesundMeDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        repository = WeightRepositoryImpl(database.weightDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `getById maps the Room row to a domain entry`() = runTest {
        repository.add(
            WeightEntry(
                id = 0L,
                timestamp = 1_500L,
                weightKg = 81.4f,
            ),
        )
        val inserted = repository.getAll().first().single()

        val loaded = repository.getById(inserted.id)

        assertEquals(inserted.id, loaded?.id)
        assertEquals(1_500L, loaded?.timestamp)
        assertEquals(81.4f, loaded?.weightKg)
        assertNull(repository.getById(999L))
    }

    @Test
    fun `existsInRange uses half-open timestamp bounds`() = runTest {
        repository.add(WeightEntry(id = 0L, timestamp = 1_000L, weightKg = 70.0f))
        repository.add(WeightEntry(id = 0L, timestamp = 2_000L, weightKg = 71.0f))

        assertTrue(repository.existsInRange(1_000L, 2_000L))
        assertFalse(repository.existsInRange(1_001L, 2_000L))
        assertTrue(repository.existsInRange(2_000L, 3_000L))
    }
}
