package com.n0wa.gesundme.data.repository

import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.mapper.toDomain
import com.n0wa.gesundme.data.mapper.toEntity
import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WeightRepositoryImpl(
    private val dao: WeightEntryDao
) : WeightRepository {

    override suspend fun add(entry: WeightEntry) {
        dao.insert(entry.toEntity())
    }

    override suspend fun update(entry: WeightEntry) {
        dao.update(entry.toEntity())
    }

    override suspend fun delete(id: Long) {
        dao.delete(id)
    }

    override fun getAll(): Flow<List<WeightEntry>> {
        return dao.getAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntry>> {
        return dao.getByPeriod(startInclusive = start, endExclusive = end).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getById(id: Long): WeightEntry? {
        return dao.getById(id)?.toDomain()
    }

    override suspend fun existsInRange(startInclusive: Long, endExclusive: Long): Boolean {
        return dao.existsInRange(startInclusive, endExclusive)
    }
}

