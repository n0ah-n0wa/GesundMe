package com.n0wa.gesundme.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_settings")

class UserPreferencesDataStore(private val context: Context) {
    companion object {
        private val WEIGHT_UNIT_KEY = stringPreferencesKey("weight_unit")
        private val HEIGHT_CM_KEY = intPreferencesKey("height_cm")
        
        private const val DEFAULT_WEIGHT_UNIT = "KG"
        private const val DEFAULT_HEIGHT_CM = 170
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { preferences ->
        val weightUnitString = preferences[WEIGHT_UNIT_KEY] ?: DEFAULT_WEIGHT_UNIT
        val weightUnit = try {
            WeightUnit.valueOf(weightUnitString)
        } catch (e: IllegalArgumentException) {
            WeightUnit.KG
        }
        
        val heightCm = preferences[HEIGHT_CM_KEY] ?: DEFAULT_HEIGHT_CM
        
        UserSettings(
            weightUnit = weightUnit,
            heightCm = heightCm
        )
    }

    suspend fun updateSettings(settings: UserSettings) {
        context.dataStore.edit { preferences ->
            preferences[WEIGHT_UNIT_KEY] = settings.weightUnit.name
            preferences[HEIGHT_CM_KEY] = settings.heightCm
        }
    }
}

