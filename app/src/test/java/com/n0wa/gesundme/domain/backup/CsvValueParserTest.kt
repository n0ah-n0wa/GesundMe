package com.n0wa.gesundme.domain.backup

import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CsvValueParserTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = localMillis(LocalDate.of(2024, 12, 1), LocalTime.of(10, 0))
    private val parser = CsvValueParser(nowEpochMillis = { now }, zoneId = { zone })

    @Test
    fun `iso date without time becomes noon local and keeps canonical kilograms`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("2024-01-15", "84.65"))),
        ) as CsvValueParseOutcome.Parsed

        val measurement = outcome.measurements.single()
        assertEquals(2, measurement.sourceRowNumber)
        assertEquals(noon(LocalDate.of(2024, 1, 15)), measurement.timestampEpochMillis)
        assertEquals("84.65".toDouble(), measurement.weightKg, 0.0)
        assertNotEquals(84.7, measurement.weightKg, 0.0)
        assertEquals(CsvDateFormat.ISO, outcome.dateFormat)
        assertEquals(CsvDecimalFormat.DOT, outcome.decimalFormat)
        assertTrue(outcome.rowErrors.isEmpty())
    }

    @Test
    fun `german date without time becomes noon local`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("15.01.2024", "84.6"))),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(noon(LocalDate.of(2024, 1, 15)), outcome.measurements.single().timestampEpochMillis)
        assertEquals(CsvDateFormat.GERMAN, outcome.dateFormat)
    }

    @Test
    fun `unambiguous us date is accepted without an explicit format choice`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("01/13/2024", "84.6"))),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(noon(LocalDate.of(2024, 1, 13)), outcome.measurements.single().timestampEpochMillis)
        assertEquals(CsvDateFormat.US, outcome.dateFormat)
    }

    @Test
    fun `unambiguous day first slash date is accepted without hiding the interpretation`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("13/01/2024", "84.6"))),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(noon(LocalDate.of(2024, 1, 13)), outcome.measurements.single().timestampEpochMillis)
        assertEquals(CsvDateFormat.DAY_MONTH, outcome.dateFormat)
    }

    @Test
    fun `ambiguous slash date is not interpreted until the user chooses a format`() {
        val records = listOf(CsvRecord(2, listOf("03/04/2024", "84.6")))

        val blocked = parse(records = records)
        assertTrue(blocked is CsvValueParseOutcome.NeedsFormatSelection)
        assertFalse(blocked.canImport)
        val selection = blocked as CsvValueParseOutcome.NeedsFormatSelection
        assertTrue(selection.dateFormatRequired)
        assertEquals(listOf(CsvDateFormat.US, CsvDateFormat.DAY_MONTH), selection.dateFormatCandidates)

        val us = parse(
            records = records,
            selection = CsvValueParseSelection(dateFormat = CsvDateFormat.US),
        ) as CsvValueParseOutcome.Parsed
        assertEquals(noon(LocalDate.of(2024, 3, 4)), us.measurements.single().timestampEpochMillis)

        val dayMonth = parse(
            records = records,
            selection = CsvValueParseSelection(dateFormat = CsvDateFormat.DAY_MONTH),
        ) as CsvValueParseOutcome.Parsed
        assertEquals(noon(LocalDate.of(2024, 4, 3)), dayMonth.measurements.single().timestampEpochMillis)
    }

    @Test
    fun `date and time are parsed as a strict local date time`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("2024-01-15", "84.6", "08:30"))),
            mapping = mapping(timeColumn = 2),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(
            localMillis(LocalDate.of(2024, 1, 15), LocalTime.of(8, 30)),
            outcome.measurements.single().timestampEpochMillis,
        )
    }

    @Test
    fun `dst gap local time is a row error and overlap uses a deterministic offset`() {
        val gap = parse(
            records = listOf(CsvRecord(2, listOf("2024-03-31", "84.6", "02:30"))),
            mapping = mapping(timeColumn = 2),
        ) as CsvValueParseOutcome.Parsed
        assertTrue(gap.measurements.isEmpty())
        assertEquals(2, gap.rowErrors.single().sourceRowNumber)
        assertTrue(gap.rowErrors.single().message.isNotBlank())

        val overlapLocal = LocalDateTime.of(2024, 10, 27, 2, 30)
        val earlierOffset = zone.rules.getValidOffsets(overlapLocal).first()
        val expected = ZonedDateTime.ofLocal(overlapLocal, zone, earlierOffset).toInstant().toEpochMilli()
        val overlap = parse(
            records = listOf(CsvRecord(3, listOf("2024-10-27", "84.6", "02:30"))),
            mapping = mapping(timeColumn = 2),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(expected, overlap.measurements.single().timestampEpochMillis)
        assertEquals(3, overlap.measurements.single().sourceRowNumber)
    }

    @Test
    fun `decimal comma is parsed when the file uses only comma separators`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("15.01.2024", "84,6"))),
        ) as CsvValueParseOutcome.Parsed

        assertEquals("84.6".toDouble(), outcome.measurements.single().weightKg, 0.0)
        assertEquals(CsvDecimalFormat.COMMA, outcome.decimalFormat)
    }

    @Test
    fun `mixed decimal separators are not guessed and wait for the user`() {
        val records = listOf(
            CsvRecord(2, listOf("2024-01-15", "84.6")),
            CsvRecord(3, listOf("2024-01-16", "84,4")),
        )

        val blocked = parse(records = records)
        assertTrue(blocked is CsvValueParseOutcome.NeedsFormatSelection)
        assertFalse(blocked.canImport)
        val selection = blocked as CsvValueParseOutcome.NeedsFormatSelection
        assertTrue(selection.decimalFormatRequired)
        assertEquals(listOf(CsvDecimalFormat.DOT, CsvDecimalFormat.COMMA), selection.decimalFormatCandidates)

        val dot = parse(
            records = records,
            selection = CsvValueParseSelection(decimalFormat = CsvDecimalFormat.DOT),
        ) as CsvValueParseOutcome.Parsed
        assertEquals(listOf(2), dot.measurements.map { it.sourceRowNumber })
        assertEquals(listOf(3), dot.rowErrors.map { it.sourceRowNumber })
        assertEquals("84.6".toDouble(), dot.measurements.single().weightKg, 0.0)

        val comma = parse(
            records = records,
            selection = CsvValueParseSelection(decimalFormat = CsvDecimalFormat.COMMA),
        ) as CsvValueParseOutcome.Parsed
        assertEquals(listOf(3), comma.measurements.map { it.sourceRowNumber })
        assertEquals(listOf(2), comma.rowErrors.map { it.sourceRowNumber })
        assertEquals("84.4".toDouble(), comma.measurements.single().weightKg, 0.0)
    }

    @Test
    fun `pounds convert to kilograms with the domain constant and keep same day readings`() {
        val pounds = 186.0
        val expectedKg = MeasurementConversions.poundsToKilograms(pounds)
        assertNotNull(expectedKg)

        val outcome = parse(
            records = listOf(
                CsvRecord(2, listOf("2024-01-15", "186", "08:00")),
                CsvRecord(3, listOf("2024-01-15", "185.5", "18:15")),
            ),
            mapping = mapping(timeColumn = 2, defaultUnit = CsvWeightUnit.LB),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(2, outcome.measurements.size)
        assertEquals(expectedKg!!, outcome.measurements[0].weightKg, 1e-12)
        assertEquals(
            MeasurementConversions.poundsToKilograms("185.5".toDouble())!!,
            outcome.measurements[1].weightKg,
            1e-12,
        )
        assertEquals(
            localMillis(LocalDate.of(2024, 1, 15), LocalTime.of(8, 0)),
            outcome.measurements[0].timestampEpochMillis,
        )
        assertEquals(
            localMillis(LocalDate.of(2024, 1, 15), LocalTime.of(18, 15)),
            outcome.measurements[1].timestampEpochMillis,
        )
        assertNotEquals(pounds, outcome.measurements[0].weightKg, 0.0)
    }

    @Test
    fun `unit column converts recognized pound aliases without rounding to display precision`() {
        val outcome = parse(
            records = listOf(CsvRecord(2, listOf("2024-01-15", "100", "lbs"))),
            mapping = mapping(unitColumn = 2, defaultUnit = null),
        ) as CsvValueParseOutcome.Parsed

        val expected = MeasurementConversions.poundsToKilograms(100.0)!!
        assertEquals(expected, outcome.measurements.single().weightKg, 1e-12)
        assertNotEquals(45.4, outcome.measurements.single().weightKg, 0.0)
    }

    @Test
    fun `invalid dates times weights and units stay row errors with source line numbers`() {
        val outcome = parse(
            records = listOf(
                CsvRecord(2, listOf("2024-02-31", "84.6", "kg")),
                CsvRecord(3, listOf("2024-01-15", "84.6", "kg", "25:00")),
                CsvRecord(4, listOf("2024-01-16", "0", "kg")),
                CsvRecord(5, listOf("2024-01-17", "-1", "kg")),
                CsvRecord(6, listOf("2024-01-18", "NaN", "kg")),
                CsvRecord(7, listOf("2024-01-19", "Infinity", "kg")),
                CsvRecord(8, listOf("2024-01-20", "", "kg")),
                CsvRecord(9, listOf("2024-01-21", "84.6", "stone")),
                CsvRecord(10, listOf("2024-01-22", "84.6", "kg")),
            ),
            mapping = mapping(unitColumn = 2, timeColumn = 3, defaultUnit = null),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(listOf(10), outcome.measurements.map { it.sourceRowNumber })
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8, 9), outcome.rowErrors.map { it.sourceRowNumber })
        outcome.rowErrors.forEach { error ->
            assertTrue(error.message.isNotBlank())
            assertFalse(error.message.contains('\n'))
        }
    }

    @Test
    fun `dates before 1970 and after today are rejected while today noon is allowed`() {
        val outcome = parse(
            records = listOf(
                CsvRecord(2, listOf("1969-12-31", "84.6")),
                CsvRecord(3, listOf("2024-12-02", "84.6")),
                CsvRecord(4, listOf("2024-12-01", "84.6")),
                CsvRecord(5, listOf("2024-12-01", "84.5", "15:00")),
            ),
            mapping = mapping(timeColumn = 2),
        ) as CsvValueParseOutcome.Parsed

        assertEquals(listOf(4), outcome.measurements.map { it.sourceRowNumber })
        assertEquals(noon(LocalDate.of(2024, 12, 1)), outcome.measurements.single().timestampEpochMillis)
        assertEquals(listOf(2, 3, 5), outcome.rowErrors.map { it.sourceRowNumber })
    }

    @Test
    fun `parser source stays independent of ui android and room`() {
        val source = parserSource().readText()

        assertFalse(source.contains("android."))
        assertFalse(source.contains("androidx."))
        assertFalse(source.contains("Compose"))
        assertFalse(source.contains("Room"))
        assertFalse(source.contains("normalizeDecimalSeparator"))
        assertTrue(source.contains("class CsvValueParser"))
        assertTrue(source.contains("java.time"))
    }

    private fun parse(
        records: List<CsvRecord>,
        mapping: CsvColumnMapping = mapping(),
        selection: CsvValueParseSelection = CsvValueParseSelection(),
    ): CsvValueParseOutcome = parser.parse(records = records, mapping = mapping, selection = selection)

    private fun mapping(
        dateColumn: Int = 0,
        weightColumn: Int = 1,
        unitColumn: Int? = null,
        timeColumn: Int? = null,
        defaultUnit: CsvWeightUnit? = CsvWeightUnit.KG,
    ): CsvColumnMapping = CsvColumnMapping(
        dateColumn = dateColumn,
        weightColumn = weightColumn,
        unitColumn = unitColumn,
        timeColumn = timeColumn,
        defaultUnit = defaultUnit,
    )

    private fun noon(date: LocalDate): Long = localMillis(date, LocalTime.NOON)

    private fun localMillis(date: LocalDate, time: LocalTime): Long = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()

    private fun parserSource(): File {
        val candidates = listOf(
            File("src/main/java/com/n0wa/gesundme/domain/backup/CsvValueParser.kt"),
            File("app/src/main/java/com/n0wa/gesundme/domain/backup/CsvValueParser.kt"),
        )
        return candidates.first { it.isFile }
    }
}
