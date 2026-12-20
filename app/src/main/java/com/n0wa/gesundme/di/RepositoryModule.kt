package com.n0wa.gesundme.di

import android.content.Context
import com.n0wa.gesundme.data.datastore.UserPreferencesDataStore
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.repository.SettingsRepositoryImpl
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
import com.n0wa.gesundme.presentation.util.AndroidReminderGateway
import com.n0wa.gesundme.presentation.util.ReminderGateway
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWeightRepository(
        weightRepositoryImpl: WeightRepositoryImpl
    ): WeightRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        settingsRepositoryImpl: SettingsRepositoryImpl
    ): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun provideWeightRepositoryImpl(
            dao: WeightEntryDao
        ): WeightRepositoryImpl {
            return WeightRepositoryImpl(dao)
        }

        @Provides
        @Singleton
        fun provideSettingsRepositoryImpl(
            dataStore: UserPreferencesDataStore
        ): SettingsRepositoryImpl {
            return SettingsRepositoryImpl(dataStore)
        }

        @Provides
        @Singleton
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context
        ): UserPreferencesDataStore {
            return UserPreferencesDataStore(context)
        }

        @Provides
        @Singleton
        fun provideReminderGateway(
            @ApplicationContext context: Context
        ): ReminderGateway {
            return AndroidReminderGateway(context)
        }
    }
}

