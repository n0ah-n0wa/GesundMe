package com.n0wa.gesundme.testing

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [WeightRepository] for unit tests.
 * Entries keep canonical kilograms and epoch-millis timestamps unchanged.
 */
class FakeWeightRepository(
    initialEntries: List<WeightEntry> = emptyList()
) : WeightRepository {

    private val entries = MutableStateFlow(initialEntries.sortedByDescending { it.timestamp })
    private var nextId: Long = (initialEntries.maxOfOrNull { it.id } ?: 0L) + 1L

    override suspend fun add(entry: WeightEntry) {
        val stored = if (entry.id == 0L) {
            entry.copy(id = nextId++)
        } else {
            nextId = maxOf(nextId, entry.id + 1L)
            entry
        }
        entries.update { current ->
            (current.filterNot { it.id == stored.id } + stored)
                .sortedByDescending { it.timestamp }
        }
    }

    override suspend fun update(entry: WeightEntry) {
        entries.update { current ->
            current.map { existing -> if (existing.id == entry.id) entry else existing }
                .sortedByDescending { it.timestamp }
        }
    }

    override suspend fun delete(id: Long) {
        entries.update { current -> current.filterNot { it.id == id } }
    }

    override fun getAll(): Flow<List<WeightEntry>> = entries

    override fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntry>> {
        return entries.map { current ->
            current.filter { it.timestamp in start..end }
        }
    }

    fun snapshot(): List<WeightEntry> = entries.value
}
