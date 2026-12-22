package com.n0wa.gesundme.domain.measurement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MeasurementInputTest {

    @Test
    fun `parses period and comma decimal separators`() {
        assertEquals(81.2, MeasurementInput.parsePositiveWeight("81.2")!!, 0.0)
        assertEquals(81.2, MeasurementInput.parsePositiveWeight("81,2")!!, 0.0)
        assertEquals(81.2, MeasurementInput.parsePositiveWeight(" 81,2 ")!!, 0.0)
    }

    @Test
    fun `rejects malformed non finite zero and negative weight input`() {
        val invalid = listOf(
            "",
            " ",
            "abc",
            "81,2,3",
            "1,234.5",
            "NaN",
            "Infinity",
            "-Infinity",
            "0",
            "0.0",
            "-4.5",
            "-4,5",
        )
        invalid.forEach { raw ->
            assertNull("Expected rejection for '$raw'", MeasurementInput.parsePositiveWeight(raw))
        }
    }

    @Test
    fun `parses and normalizes imperial height input after a deliberate edit`() {
        val parsed = MeasurementInput.parseImperialHeight("5", "14")
        assertNotNull(parsed)
        assertEquals(6, parsed!!.feet)
        assertEquals(2.0, parsed.inches, 0.0)
        assertEquals(188, MeasurementInput.parseCanonicalHeightCm("5", "14"))
        assertEquals(178, MeasurementInput.parseCanonicalHeightCm("5", "10,0"))
    }

    @Test
    fun `rejects invalid imperial height input`() {
        assertNull(MeasurementInput.parseImperialHeight("", "10"))
        assertNull(MeasurementInput.parseImperialHeight("5", ""))
        assertNull(MeasurementInput.parseImperialHeight("five", "10"))
        assertNull(MeasurementInput.parseImperialHeight("5", "ten"))
        assertNull(MeasurementInput.parseImperialHeight("-1", "2"))
        assertNull(MeasurementInput.parseImperialHeight("5", "-1"))
        assertNull(MeasurementInput.parseCanonicalHeightCm("0", "0"))
    }

    @Test
    fun `formats decimals with documented separators`() {
        assertEquals("81.2", MeasurementInput.formatDecimal(81.2, fractionDigits = 1))
        assertEquals("81,2", MeasurementInput.formatDecimal(81.2, fractionDigits = 1, decimalSeparator = ','))
        assertNull(MeasurementInput.formatDecimal(Double.NaN))
        assertNull(MeasurementInput.formatDecimal(81.2, decimalSeparator = ';'))
    }

    @Test
    fun `locale formatting honors comma and period separators without grouping`() {
        assertEquals('.', MeasurementInput.localeDecimalSeparator(java.util.Locale.US))
        assertEquals(',', MeasurementInput.localeDecimalSeparator(java.util.Locale.GERMANY))
        assertEquals("81.2", MeasurementInput.formatDecimalForLocale(81.2, locale = java.util.Locale.US))
        assertEquals("81,2", MeasurementInput.formatDecimalForLocale(81.2, locale = java.util.Locale.GERMANY))
    }
}
