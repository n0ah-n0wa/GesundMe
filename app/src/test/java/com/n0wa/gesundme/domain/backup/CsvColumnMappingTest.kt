package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CsvColumnMappingTest {
    private val mapper = CsvColumnMapper()

    @Test
    fun `header aliases are matched after trim case and separator normalization`() {
        val suggestions = mapper.suggest(
            listOf(" Date ", "WEIGHT_KG", "Weight Unit", "Measurement Time"),
        )

        assertEquals(listOf(0), suggestions.dateColumns)
        assertEquals(listOf(1), suggestions.weightColumns)
        assertEquals(listOf(2), suggestions.unitColumns)
        assertEquals(listOf(3), suggestions.timeColumns)
        assertEquals(CsvWeightUnit.KG, suggestions.unitHint)
    }

    @Test
    fun `supported aliases from the specification are recognized`() {
        assertEquals(listOf(0), mapper.suggest(listOf("measurement_date", "gewicht")).dateColumns)
        assertEquals(listOf(0), mapper.suggest(listOf("measured_at", "weight")).dateColumns)
        assertEquals(listOf(0), mapper.suggest(listOf("datum", "weight_lb")).dateColumns)
        assertEquals(listOf(1), mapper.suggest(listOf("datum", "weight_lb")).weightColumns)
        assertEquals(listOf(1), mapper.suggest(listOf("date", "weight_lbs")).weightColumns)
        assertEquals(listOf(2), mapper.suggest(listOf("date", "weight", "unit")).unitColumns)
        assertEquals(listOf(2), mapper.suggest(listOf("date", "weight", "measurement_unit")).unitColumns)
        assertEquals(listOf(2), mapper.suggest(listOf("date", "weight", "time")).timeColumns)
    }

    @Test
    fun `ambiguous date or weight headers stay unresolved until the user chooses`() {
        val headers = listOf("date", "measurement_date", "weight", "gewicht")
        val suggestions = mapper.suggest(headers)

        assertEquals(listOf(0, 1), suggestions.dateColumns)
        assertEquals(listOf(2, 3), suggestions.weightColumns)

        val unresolved = mapper.resolve(headers = headers, records = dataRecords())
        assertTrue(unresolved is CsvMappingOutcome.NeedsSelection)
        assertFalse(unresolved.canImport)

        val resolved = mapper.resolve(
            headers = headers,
            records = dataRecords(),
            selection = CsvColumnSelection(dateColumn = 1, weightColumn = 3, defaultUnit = CsvWeightUnit.KG),
        ) as CsvMappingOutcome.Ready

        assertEquals(1, resolved.mapping.dateColumn)
        assertEquals(3, resolved.mapping.weightColumn)
        assertTrue(resolved.canImport)
    }

    @Test
    fun `explicit date and weight columns override header suggestions`() {
        val headers = listOf("date", "weight", "notes", "reading")
        val outcome = mapper.resolve(
            headers = headers,
            records = listOf(CsvRecord(2, listOf("ignored", "ignored", "2024-01-01", "84.6"))),
            selection = CsvColumnSelection(dateColumn = 2, weightColumn = 3, defaultUnit = CsvWeightUnit.LB),
        ) as CsvMappingOutcome.Ready

        assertEquals(2, outcome.mapping.dateColumn)
        assertEquals(3, outcome.mapping.weightColumn)
        assertEquals(CsvWeightUnit.LB, outcome.mapping.defaultUnit)
    }

    @Test
    fun `missing required date or weight column is a file level error`() {
        val outcome = mapper.resolve(
            headers = listOf("notes", "comment"),
            records = listOf(CsvRecord(2, listOf("a", "b"))),
        )

        assertEquals(CsvMappingOutcome.Failed(CsvMappingError.MissingRequiredColumns), outcome)
        assertFalse(outcome.canImport)
    }

    @Test
    fun `missing unit column blocks import until kg or lb is selected`() {
        val headers = listOf("date", "weight")
        val records = listOf(CsvRecord(2, listOf("2024-01-01", "84.6")))

        val blocked = mapper.resolve(headers = headers, records = records)
        assertTrue(blocked is CsvMappingOutcome.NeedsUnitSelection)
        assertFalse(blocked.canImport)
        assertNull((blocked as CsvMappingOutcome.NeedsUnitSelection).unitHint)

        val selected = mapper.resolve(
            headers = headers,
            records = records,
            selection = CsvColumnSelection(defaultUnit = CsvWeightUnit.LB),
        ) as CsvMappingOutcome.Ready

        assertEquals(CsvWeightUnit.LB, selected.mapping.defaultUnit)
        assertNull(selected.mapping.unitColumn)
        assertTrue(selected.canImport)
    }

    @Test
    fun `weight lbs header is only a hint and does not override the user unit choice`() {
        val headers = listOf("date", "weight_lbs")
        val records = listOf(CsvRecord(2, listOf("2024-01-01", "186")))

        val blocked = mapper.resolve(headers = headers, records = records) as CsvMappingOutcome.NeedsUnitSelection
        assertEquals(CsvWeightUnit.LB, blocked.unitHint)
        assertFalse(blocked.canImport)

        val selected = mapper.resolve(
            headers = headers,
            records = records,
            selection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvMappingOutcome.Ready

        assertEquals(CsvWeightUnit.KG, selected.mapping.defaultUnit)
        assertEquals(CsvWeightUnit.LB, selected.unitHint)
        assertTrue(selected.canImport)
    }

    @Test
    fun `unit column makes a default unit unnecessary`() {
        val outcome = mapper.resolve(
            headers = listOf("date", "weight", "unit"),
            records = listOf(CsvRecord(2, listOf("2024-01-01", "84.6", "kg"))),
        ) as CsvMappingOutcome.Ready

        assertEquals(2, outcome.mapping.unitColumn)
        assertNull(outcome.mapping.defaultUnit)
        assertTrue(outcome.canImport)
        assertTrue(outcome.rowErrors.isEmpty())
    }

    @Test
    fun `unknown unit values are row errors and do not hide the source line`() {
        val outcome = mapper.resolve(
            headers = listOf("date", "weight", "unit"),
            records = listOf(
                CsvRecord(2, listOf("2024-01-01", "84.6", "stone")),
                CsvRecord(3, listOf("2024-01-02", "84.4", "KG")),
            ),
        ) as CsvMappingOutcome.Ready

        assertEquals(listOf(CsvUnitRowError(lineNumber = 2, value = "stone")), outcome.rowErrors)
        assertEquals(1, outcome.rowErrors.size)
        assertTrue(outcome.canImport)
    }

    @Test
    fun `recognized unit aliases are accepted case insensitively`() {
        val records = listOf(
            CsvRecord(2, listOf("2024-01-01", "84.6", "kgs")),
            CsvRecord(3, listOf("2024-01-02", "186", "Pounds")),
            CsvRecord(4, listOf("2024-01-03", "84.4", "kilogram")),
            CsvRecord(5, listOf("2024-01-04", "185", "lb")),
        )

        val outcome = mapper.resolve(
            headers = listOf("date", "weight", "unit"),
            records = records,
        ) as CsvMappingOutcome.Ready

        assertTrue(outcome.rowErrors.isEmpty())
    }

    @Test
    fun `mapping model stays independent of ui android and room`() {
        val source = mappingSource().readText()

        assertFalse(source.contains("android."))
        assertFalse(source.contains("androidx."))
        assertFalse(source.contains("Compose"))
        assertFalse(source.contains("Room"))
        assertTrue(source.contains("class CsvColumnMapper"))
    }

    private fun dataRecords(): List<CsvRecord> = listOf(CsvRecord(2, listOf("2024-01-01", "2024-01-01", "84.6", "84.6")))

    private fun mappingSource(): File {
        val candidates = listOf(
            File("src/main/java/com/n0wa/gesundme/domain/backup/CsvColumnMapper.kt"),
            File("app/src/main/java/com/n0wa/gesundme/domain/backup/CsvColumnMapper.kt"),
        )
        return candidates.first { it.isFile }
    }
}
