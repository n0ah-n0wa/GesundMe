package com.n0wa.gesundme.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.n0wa.gesundme.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class UserPreferencesDataStore(private val context: Context) {
    val settings: Flow<UserSettings> = context.dataStore.data.map { preferences ->
        UserPreferencesMapper.read(preferences)
    }

    suspend fun updateSettings(settings: UserSettings) {
        context.dataStore.edit { preferences ->
            UserPreferencesMapper.write(preferences, settings)
        }
    }
}
