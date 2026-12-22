package com.n0wa.gesundme.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity

@Database(
    entities = [WeightEntryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class GesundMeDatabase : RoomDatabase() {
    abstract fun weightDao(): WeightEntryDao
}
