package com.n0wa.gesundme.domain.measurement

import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementConversionsTest {

    @Test
    fun `converts kilograms and pounds with documented constants`() {
        val pounds = MeasurementConversions.kilogramsToPounds(70.0)
        assertNotNull(pounds)
        assertEquals(70.0 * 2.2046226218, pounds!!, 1e-12)

        val kilograms = MeasurementConversions.poundsToKilograms(pounds)
        assertNotNull(kilograms)
        assertEquals(70.0, kilograms!!, 1e-12)
    }

    @Test
    fun `converts centimetres and inches with documented constants`() {
        val inches = MeasurementConversions.centimetresToInches(170.0)
        assertNotNull(inches)
        assertEquals(170.0 / 2.54, inches!!, 1e-12)

        val centimetres = MeasurementConversions.inchesToCentimetres(inches)
        assertNotNull(centimetres)
        assertEquals(170.0, centimetres!!, 1e-12)
    }

    @Test
    fun `rejects non finite zero and negative conversion inputs`() {
        val invalid = listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            0.0,
            -1.0,
        )
        invalid.forEach { value ->
            assertNull(MeasurementConversions.kilogramsToPounds(value))
            assertNull(MeasurementConversions.poundsToKilograms(value))
            assertNull(MeasurementConversions.centimetresToInches(value))
            assertNull(MeasurementConversions.inchesToCentimetres(value))
        }
    }

    @Test
    fun `repeated kilogram pound switching does not drift canonical weight`() {
        var kilograms = 81.2
        repeat(250) {
            val pounds = MeasurementConversions.kilogramsToPounds(kilograms)
            assertNotNull(pounds)
            kilograms = MeasurementConversions.poundsToKilograms(pounds!!)!!
        }
        assertEquals(81.2, kilograms, 1e-9)
    }

    @Test
    fun `repeated centimetre inch switching does not drift canonical height`() {
        var centimetres = 170.0
        repeat(250) {
            val inches = MeasurementConversions.centimetresToInches(centimetres)
            assertNotNull(inches)
            centimetres = MeasurementConversions.inchesToCentimetres(inches!!)!!
        }
        assertEquals(170.0, centimetres, 1e-9)
    }

    @Test
    fun `normalizes imperial inches before converting a deliberate height edit`() {
        val normalized = MeasurementConversions.normalizeImperialHeight(feet = 5, inches = 14.0)
        assertNotNull(normalized)
        assertEquals(6, normalized!!.feet)
        assertEquals(2.0, normalized.inches, 0.0)

        val heightCm = MeasurementConversions.imperialHeightToCanonicalCm(feet = 5, inches = 14.0)
        assertEquals(188, heightCm)
    }

    @Test
    fun `imperial height edit rounds to integer centimetres and keeps 1 to 300 bounds`() {
        assertEquals(178, MeasurementConversions.imperialHeightToCanonicalCm(feet = 5, inches = 10.0))
        assertNull(MeasurementConversions.imperialHeightToCanonicalCm(feet = 0, inches = 0.0))
        assertNull(MeasurementConversions.imperialHeightToCanonicalCm(feet = -1, inches = 2.0))
        assertNull(MeasurementConversions.imperialHeightToCanonicalCm(feet = 5, inches = -0.5))
        assertNull(MeasurementConversions.imperialHeightToCanonicalCm(feet = 10, inches = 0.0))
    }

    @Test
    fun `display weight conversion uses metric kilograms and imperial pounds`() {
        assertEquals(70.0, MeasurementConversions.kilogramsToDisplayWeight(70.0, MeasurementSystem.METRIC)!!, 0.0)
        assertEquals(
            70.0 * 2.2046226218,
            MeasurementConversions.kilogramsToDisplayWeight(70.0, MeasurementSystem.IMPERIAL)!!,
            1e-12,
        )
        assertEquals(81.2, MeasurementConversions.displayWeightToKilograms(81.2, MeasurementSystem.METRIC)!!, 0.0)
        assertEquals(
            154.3 / 2.2046226218,
            MeasurementConversions.displayWeightToKilograms(154.3, MeasurementSystem.IMPERIAL)!!,
            1e-12,
        )
    }

    @Test
    fun `signed kilogram deltas convert for display including zero and negative values`() {
        assertEquals(0.0, MeasurementConversions.kilogramsDeltaToDisplay(0.0, MeasurementSystem.IMPERIAL)!!, 0.0)
        assertEquals(
            -1.5 * 2.2046226218,
            MeasurementConversions.kilogramsDeltaToDisplay(-1.5, MeasurementSystem.IMPERIAL)!!,
            1e-12,
        )
        assertNull(MeasurementConversions.kilogramsDeltaToDisplay(Double.NaN, MeasurementSystem.METRIC))
    }

    @Test
    fun `display conversion from canonical height does not change stored centimetres`() {
        val storedHeightCm = 170
        val display = MeasurementConversions.centimetresToFeetAndInches(storedHeightCm)
        assertNotNull(display)
        assertEquals(5, display!!.feet)
        assertTrue(display.inches > 6.0 && display.inches < 7.0)
        assertEquals(170, storedHeightCm)
    }
}
