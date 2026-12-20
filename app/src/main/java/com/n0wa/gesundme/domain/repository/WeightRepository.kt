package com.n0wa.gesundme.domain.repository

import com.n0wa.gesundme.domain.model.WeightEntry
import kotlinx.coroutines.flow.Flow

interface WeightRepository {
    suspend fun add(entry: WeightEntry)
    suspend fun update(entry: WeightEntry)
    suspend fun delete(id: Long)
    fun getAll(): Flow<List<WeightEntry>>
    /** Half-open query: [start, end). */
    fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntry>>
}

