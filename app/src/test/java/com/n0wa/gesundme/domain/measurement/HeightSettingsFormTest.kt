package com.n0wa.gesundme.domain.measurement

import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeightSettingsFormTest {

    @Test
    fun `switching both directions without edits preserves canonical centimetres`() {
        val metric = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC)
        val imperial = metric.switchSystem(MeasurementSystem.IMPERIAL)
        val metricAgain = imperial.switchSystem(MeasurementSystem.METRIC)

        assertEquals(170, imperial.canonicalHeightCm)
        assertEquals(170, imperial.canonicalHeightForSave())
        assertFalse(imperial.heightEditedInCurrentSystem)
        assertEquals(170, metricAgain.canonicalHeightForSave())
        assertEquals("170", metricAgain.metricInput)
    }

    @Test
    fun `saving edited metric height stores integer centimetres`() {
        val edited = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC)
            .updateMetricInput("182")

        assertEquals(182, edited.canonicalHeightForSave())
        assertTrue(edited.isSaveEnabled())
    }

    @Test
    fun `saving edited imperial height converts feet and inches to centimetres`() {
        val edited = HeightSettingsForm.fromCanonical(170, MeasurementSystem.IMPERIAL)
            .updateFeetInput("5")
            .updateInchesInput("10")

        assertEquals(178, edited.canonicalHeightForSave())
    }

    @Test
    fun `invalid inches are rejected`() {
        val invalid = HeightSettingsForm.fromCanonical(170, MeasurementSystem.IMPERIAL)
            .updateInchesInput("abc")

        assertNull(invalid.canonicalHeightForSave())
        assertFalse(invalid.isSaveEnabled())
        assertEquals(HeightSettingsForm.IMPERIAL_INVALID_ERROR, invalid.liveErrorMessage())
    }

    @Test
    fun `metric boundary values 1 and 300 are accepted and 0 and 301 are rejected`() {
        val form = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC)

        assertEquals(1, form.updateMetricInput("1").canonicalHeightForSave())
        assertEquals(300, form.updateMetricInput("300").canonicalHeightForSave())
        assertNull(form.updateMetricInput("0").canonicalHeightForSave())
        assertNull(form.updateMetricInput("301").canonicalHeightForSave())
    }

    @Test
    fun `imperial values outside the canonical 1 to 300 cm bound are rejected`() {
        val form = HeightSettingsForm.fromCanonical(170, MeasurementSystem.IMPERIAL)

        assertNull(form.updateFeetInput("0").updateInchesInput("0").canonicalHeightForSave())
        assertNull(form.updateFeetInput("10").updateInchesInput("0").canonicalHeightForSave())
    }

    @Test
    fun `editing then switching systems keeps the edited canonical height`() {
        val switched = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC)
            .updateMetricInput("180")
            .switchSystem(MeasurementSystem.IMPERIAL)

        assertEquals(180, switched.canonicalHeightCm)
        assertEquals(180, switched.canonicalHeightForSave())
        assertFalse(switched.heightEditedInCurrentSystem)
    }
}
