package com.n0wa.gesundme.testing

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * [WeightRepository] that delays period queries so ViewModel cancellation can be asserted.
 */
class DelayedWeightRepository(
    private val delegate: FakeWeightRepository,
    private val delayMillisForRange: (start: Long, end: Long) -> Long = { _, _ -> 0L }
) : WeightRepository {

    private val activeQueries = ConcurrentHashMap<Pair<Long, Long>, AtomicInteger>()
    private val startedQueries = ConcurrentHashMap<Pair<Long, Long>, AtomicInteger>()
    private val cancelledQueries = ConcurrentHashMap<Pair<Long, Long>, AtomicInteger>()

    val activeQueryCount: Int
        get() = activeQueries.values.sumOf { it.get() }

    fun startedCount(start: Long, end: Long): Int {
        return startedQueries[start to end]?.get() ?: 0
    }

    fun cancelledCount(start: Long, end: Long): Int {
        return cancelledQueries[start to end]?.get() ?: 0
    }

    fun activeCount(start: Long, end: Long): Int {
        return activeQueries[start to end]?.get() ?: 0
    }

    override suspend fun add(entry: WeightEntry) = delegate.add(entry)

    override suspend fun update(entry: WeightEntry) = delegate.update(entry)

    override suspend fun delete(id: Long) = delegate.delete(id)

    override fun getAll(): Flow<List<WeightEntry>> = delegate.getAll()

    override suspend fun getById(id: Long): WeightEntry? = delegate.getById(id)

    override suspend fun existsInRange(startInclusive: Long, endExclusive: Long): Boolean {
        return delegate.existsInRange(startInclusive, endExclusive)
    }

    override fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntry>> {
        val key = start to end
        return flow {
            val delayMillis = delayMillisForRange(start, end)
            if (delayMillis > 0L) {
                delay(delayMillis)
            }
            emitAll(delegate.getByPeriod(start, end))
        }
            .onStart {
                startedQueries.getOrPut(key) { AtomicInteger(0) }.incrementAndGet()
                activeQueries.getOrPut(key) { AtomicInteger(0) }.incrementAndGet()
            }
            .onCompletion { cause ->
                activeQueries[key]?.decrementAndGet()
                if (cause is kotlinx.coroutines.CancellationException) {
                    cancelledQueries.getOrPut(key) { AtomicInteger(0) }.incrementAndGet()
                }
            }
    }

    fun snapshot(): List<WeightEntry> = delegate.snapshot()
}
