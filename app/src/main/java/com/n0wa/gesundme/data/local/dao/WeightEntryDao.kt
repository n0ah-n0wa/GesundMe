package com.n0wa.gesundme.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WeightEntryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: WeightEntryEntity): Long

    @Update
    suspend fun update(entry: WeightEntryEntity)

    @Delete
    suspend fun delete(entry: WeightEntryEntity)

    @Query("DELETE FROM weight_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM weight_entries ORDER BY timestamp DESC")
    fun getAll(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries WHERE timestamp >= :start AND timestamp <= :end ORDER BY timestamp DESC")
    fun getByPeriod(start: Long, end: Long): Flow<List<WeightEntryEntity>>
}

