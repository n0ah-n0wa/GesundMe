package com.n0wa.gesundme.di

import android.content.Context
import androidx.room.Room
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): GesundMeDatabase {
        return Room.databaseBuilder(
            context,
            GesundMeDatabase::class.java,
            "gesundme_database"
        ).build()
    }

    @Provides
    fun provideWeightEntryDao(
        database: GesundMeDatabase
    ): WeightEntryDao {
        return database.weightDao()
    }
}

