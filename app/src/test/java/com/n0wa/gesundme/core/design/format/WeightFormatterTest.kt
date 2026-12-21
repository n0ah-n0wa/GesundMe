package com.n0wa.gesundme.core.design.format

import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.testing.TestData
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class WeightFormatterTest {

    @Test
    fun `formats metric weights in kilograms`() {
        assertEquals("70.0 kg", WeightFormatter.formatWeight(70.0f, MeasurementSystem.METRIC, Locale.US))
        assertEquals("70,0 kg", WeightFormatter.formatWeight(70.0f, WeightUnit.KG, Locale.GERMANY))
    }

    @Test
    fun `formats imperial weights in pounds using the shared conversion`() {
        val settings = TestData.userSettings(weightUnit = WeightUnit.LBS)
        assertEquals("154.3 lb", WeightFormatter.formatWeight(70.0f, settings, Locale.US))
        assertEquals("154,3 lb", WeightFormatter.formatWeight(70.0f, MeasurementSystem.IMPERIAL, Locale.GERMANY))
        assertEquals(154.32358f, WeightFormatter.displayWeightValue(70.0f, MeasurementSystem.IMPERIAL), 0.0001f)
    }

    @Test
    fun `formats signed weight changes in the active display unit`() {
        assertEquals("+1.0 kg", WeightFormatter.formatWeightChange(1.0f, MeasurementSystem.METRIC, Locale.US))
        assertEquals("-2,2 lb", WeightFormatter.formatWeightChange(-1.0f, MeasurementSystem.IMPERIAL, Locale.GERMANY))
        assertEquals("+0.0 lb", WeightFormatter.formatWeightChange(0.0f, WeightUnit.LBS, Locale.US))
    }
}
