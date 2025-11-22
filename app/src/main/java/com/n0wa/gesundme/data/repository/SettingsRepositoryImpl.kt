package com.n0wa.gesundme.data.repository

import com.n0wa.gesundme.data.datastore.UserPreferencesDataStore
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class SettingsRepositoryImpl(
    private val dataStore: UserPreferencesDataStore
) : SettingsRepository {

    override fun getSettings(): Flow<UserSettings> {
        return dataStore.settings
    }

    override suspend fun updateSettings(settings: UserSettings) {
        dataStore.updateSettings(settings)
    }
}

