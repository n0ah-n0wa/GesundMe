package com.n0wa.gesundme.testing

import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory [SettingsRepository] for unit tests.
 * [UserSettings.heightCm] is stored as centimetres without conversion.
 */
class FakeSettingsRepository(
    initialSettings: UserSettings = TestData.userSettings()
) : SettingsRepository {

    private val settings = MutableStateFlow(initialSettings)

    override fun getSettings(): Flow<UserSettings> = settings.asStateFlow()

    override suspend fun updateSettings(settings: UserSettings) {
        this.settings.value = settings
    }

    fun snapshot(): UserSettings = settings.value
}
