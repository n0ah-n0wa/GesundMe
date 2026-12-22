package com.n0wa.gesundme.data.datastore

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.preferencesOf
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPreferencesMapperTest {

    @Test
    fun `fresh install defaults to metric without writing height or reminder values`() {
        val settings = UserPreferencesMapper.read(preferencesOf())

        assertEquals(MeasurementSystem.METRIC, settings.measurementSystem)
        assertEquals(WeightUnit.KG, settings.weightUnit)
        assertEquals(170, settings.heightCm)
        assertFalse(settings.reminderEnabled)
        assertEquals(9, settings.reminderHour)
        assertEquals(0, settings.reminderMinute)
        assertFalse(settings.privacyEnabled)
    }

    @Test
    fun `legacy KG preference infers metric and preserves height`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "KG",
                UserPreferencesMapper.HEIGHT_CM_KEY to 183,
            ),
        )

        assertEquals(MeasurementSystem.METRIC, settings.measurementSystem)
        assertEquals(WeightUnit.KG, settings.weightUnit)
        assertEquals(183, settings.heightCm)
    }

    @Test
    fun `legacy LBS preference infers imperial and preserves height`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "LBS",
                UserPreferencesMapper.HEIGHT_CM_KEY to 165,
            ),
        )

        assertEquals(MeasurementSystem.IMPERIAL, settings.measurementSystem)
        assertEquals(WeightUnit.LBS, settings.weightUnit)
        assertEquals(165, settings.heightCm)
    }

    @Test
    fun `new measurement_system overrides conflicting legacy weight_unit`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.MEASUREMENT_SYSTEM_KEY to "METRIC",
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "LBS",
                UserPreferencesMapper.HEIGHT_CM_KEY to 171,
            ),
        )

        assertEquals(MeasurementSystem.METRIC, settings.measurementSystem)
        assertEquals(WeightUnit.KG, settings.weightUnit)
        assertEquals(171, settings.heightCm)
    }

    @Test
    fun `invalid legacy weight_unit falls back to metric`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "STONE",
                UserPreferencesMapper.HEIGHT_CM_KEY to 170,
            ),
        )

        assertEquals(MeasurementSystem.METRIC, settings.measurementSystem)
        assertEquals(WeightUnit.KG, settings.weightUnit)
    }

    @Test
    fun `invalid measurement_system falls back to legacy weight_unit`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.MEASUREMENT_SYSTEM_KEY to "CUSTOM",
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "LBS",
            ),
        )

        assertEquals(MeasurementSystem.IMPERIAL, settings.measurementSystem)
        assertEquals(WeightUnit.LBS, settings.weightUnit)
    }

    @Test
    fun `read preserves reminder and privacy values exactly`() {
        val settings = UserPreferencesMapper.read(
            preferencesOf(
                UserPreferencesMapper.WEIGHT_UNIT_KEY to "LBS",
                UserPreferencesMapper.HEIGHT_CM_KEY to 180,
                UserPreferencesMapper.REMINDER_ENABLED_KEY to true,
                UserPreferencesMapper.REMINDER_HOUR_KEY to 21,
                UserPreferencesMapper.REMINDER_MINUTE_KEY to 45,
                UserPreferencesMapper.PRIVACY_ENABLED_KEY to true,
            ),
        )

        assertEquals(180, settings.heightCm)
        assertTrue(settings.reminderEnabled)
        assertEquals(21, settings.reminderHour)
        assertEquals(45, settings.reminderMinute)
        assertTrue(settings.privacyEnabled)
        assertEquals(MeasurementSystem.IMPERIAL, settings.measurementSystem)
    }

    @Test
    fun `successful save persists measurement_system and mirrors legacy weight_unit`() {
        val mutable = mutablePreferencesOf(
            UserPreferencesMapper.WEIGHT_UNIT_KEY to "LBS",
            UserPreferencesMapper.HEIGHT_CM_KEY to 168,
            UserPreferencesMapper.REMINDER_ENABLED_KEY to true,
            UserPreferencesMapper.REMINDER_HOUR_KEY to 7,
            UserPreferencesMapper.REMINDER_MINUTE_KEY to 15,
            UserPreferencesMapper.PRIVACY_ENABLED_KEY to true,
        )

        UserPreferencesMapper.write(
            mutable,
            UserSettings(
                weightUnit = WeightUnit.KG,
                heightCm = 168,
                reminderEnabled = true,
                reminderHour = 7,
                reminderMinute = 15,
                privacyEnabled = true,
                measurementSystem = MeasurementSystem.METRIC,
            ),
        )

        assertEquals("METRIC", mutable[UserPreferencesMapper.MEASUREMENT_SYSTEM_KEY])
        assertEquals("KG", mutable[UserPreferencesMapper.WEIGHT_UNIT_KEY])
        assertEquals(168, mutable[UserPreferencesMapper.HEIGHT_CM_KEY])
        assertEquals(true, mutable[UserPreferencesMapper.REMINDER_ENABLED_KEY])
        assertEquals(7, mutable[UserPreferencesMapper.REMINDER_HOUR_KEY])
        assertEquals(15, mutable[UserPreferencesMapper.REMINDER_MINUTE_KEY])
        assertEquals(true, mutable[UserPreferencesMapper.PRIVACY_ENABLED_KEY])
    }

    @Test
    fun `imperial save reloads measurement system and canonical height without resetting reminders`() {
        val mutable = mutablePreferencesOf(
            UserPreferencesMapper.WEIGHT_UNIT_KEY to "KG",
            UserPreferencesMapper.HEIGHT_CM_KEY to 170,
            UserPreferencesMapper.REMINDER_ENABLED_KEY to true,
            UserPreferencesMapper.REMINDER_HOUR_KEY to 21,
            UserPreferencesMapper.REMINDER_MINUTE_KEY to 45,
            UserPreferencesMapper.PRIVACY_ENABLED_KEY to true,
        )

        UserPreferencesMapper.write(
            mutable,
            UserSettings(
                weightUnit = WeightUnit.LBS,
                heightCm = 178,
                reminderEnabled = true,
                reminderHour = 21,
                reminderMinute = 45,
                privacyEnabled = true,
                measurementSystem = MeasurementSystem.IMPERIAL,
            ),
        )

        val reloaded = UserPreferencesMapper.read(mutable)
        assertEquals(MeasurementSystem.IMPERIAL, reloaded.measurementSystem)
        assertEquals(WeightUnit.LBS, reloaded.weightUnit)
        assertEquals(178, reloaded.heightCm)
        assertTrue(reloaded.reminderEnabled)
        assertEquals(21, reloaded.reminderHour)
        assertEquals(45, reloaded.reminderMinute)
        assertTrue(reloaded.privacyEnabled)
    }
}
