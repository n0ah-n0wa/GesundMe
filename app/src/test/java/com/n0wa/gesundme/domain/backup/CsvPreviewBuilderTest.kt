package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class CsvPreviewBuilderTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val now = localMillis(LocalDate.of(2024, 12, 1), LocalTime.of(10, 0))
    private val builder = CsvPreviewBuilder(
        valueParser = CsvValueParser(nowEpochMillis = { now }, zoneId = { zone }),
    )

    @Test
    fun `comma iso preview reports formats columns unit and date range`() {
        val outcome = preview(
            """
            date,weight
            2024-01-10,84.6
            2024-01-20,83.9
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready

        val preview = outcome.preview
        assertEquals(CsvDelimiter.COMMA, preview.delimiter)
        assertEquals(CsvDateFormat.ISO, preview.dateFormat)
        assertEquals(CsvDecimalFormat.DOT, preview.decimalFormat)
        assertEquals(listOf("date", "weight"), preview.columns)
        assertEquals(0, preview.mapping.dateColumn)
        assertEquals(1, preview.mapping.weightColumn)
        assertEquals(CsvWeightUnit.KG, preview.mapping.defaultUnit)
        assertEquals(2, preview.totalSourceRows)
        assertEquals(2, preview.validCount)
        assertEquals(0, preview.invalidCount)
        assertEquals(0, preview.duplicateCount)
        assertEquals(noon(LocalDate.of(2024, 1, 10)), preview.earliestTimestampEpochMillis)
        assertEquals(noon(LocalDate.of(2024, 1, 20)), preview.latestTimestampEpochMillis)
        assertTrue(preview.canImport)
        assertFalse(preview.validOnlyAvailable)
        assertCountersConsistent(preview)
    }

    @Test
    fun `semicolon german decimal comma preview keeps source row numbers`() {
        val outcome = preview(
            """
            datum;gewicht
            10.01.2024;84,6
            11.01.2024;83,9
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready

        val preview = outcome.preview
        assertEquals(CsvDelimiter.SEMICOLON, preview.delimiter)
        assertEquals(CsvDateFormat.GERMAN, preview.dateFormat)
        assertEquals(CsvDecimalFormat.COMMA, preview.decimalFormat)
        assertEquals(listOf(2, 3), preview.validRows.map { it.sourceRowNumber })
        assertEquals("84.6".toDouble(), preview.validRows.first().weightKg, 0.0)
        assertCountersConsistent(preview)
    }

    @Test
    fun `mixed valid invalid and duplicate rows keep separate counters and exact line numbers`() {
        val outcome = preview(
            """
            date,weight
            2024-01-10,84.6
            not-a-date,84.1
            2024-01-10,84.6
            2024-01-11,0
            2024-01-12,83.9
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            validOnly = true,
        ) as CsvPreviewOutcome.Ready

        val preview = outcome.preview
        assertEquals(5, preview.totalSourceRows)
        assertEquals(2, preview.validCount)
        assertEquals(2, preview.invalidCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(listOf(2, 6), preview.validRows.map { it.sourceRowNumber })
        assertEquals(listOf(3, 5), preview.invalidRows.map { it.sourceRowNumber })
        assertEquals(listOf(4), preview.duplicateRows.map { it.sourceRowNumber })
        assertTrue(preview.invalidRows.isNotEmpty())
        assertTrue(preview.validOnlyAvailable)
        assertTrue(preview.canImport)
        assertCountersConsistent(preview)
    }

    @Test
    fun `invalid rows stay visible and block import until valid only is chosen`() {
        val csv = """
            date,weight
            2024-01-10,84.6
            bad,84.1
        """.trimIndent()

        val blocked = preview(
            csv,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready
        assertEquals(1, blocked.preview.validCount)
        assertEquals(1, blocked.preview.invalidCount)
        assertEquals(listOf(3), blocked.preview.invalidRows.map { it.sourceRowNumber })
        assertTrue(blocked.preview.validOnlyAvailable)
        assertFalse(blocked.preview.canImport)

        val accepted = preview(
            csv,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            validOnly = true,
        ) as CsvPreviewOutcome.Ready
        assertEquals(listOf(3), accepted.preview.invalidRows.map { it.sourceRowNumber })
        assertTrue(accepted.preview.canImport)
    }

    @Test
    fun `all invalid rows make import unavailable even with valid only`() {
        val outcome = preview(
            """
            date,weight
            bad,0
            also-bad,-1
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            validOnly = true,
        ) as CsvPreviewOutcome.Ready

        assertEquals(2, outcome.preview.totalSourceRows)
        assertEquals(0, outcome.preview.validCount)
        assertEquals(2, outcome.preview.invalidCount)
        assertEquals(0, outcome.preview.duplicateCount)
        assertFalse(outcome.preview.validOnlyAvailable)
        assertFalse(outcome.preview.canImport)
        assertNull(outcome.preview.earliestTimestampEpochMillis)
        assertCountersConsistent(outcome.preview)
    }

    @Test
    fun `same day readings stay valid when timestamp or weight differs`() {
        val outcome = preview(
            """
            date,weight,time
            2024-01-15,84.6,08:00
            2024-01-15,84.4,18:15
            2024-01-15,83.9,
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready

        val preview = outcome.preview
        assertEquals(3, preview.totalSourceRows)
        assertEquals(3, preview.validCount)
        assertEquals(0, preview.duplicateCount)
        assertEquals(0, preview.invalidCount)
        assertEquals(
            listOf(
                localMillis(LocalDate.of(2024, 1, 15), LocalTime.of(8, 0)),
                localMillis(LocalDate.of(2024, 1, 15), LocalTime.of(18, 15)),
                noon(LocalDate.of(2024, 1, 15)),
            ),
            preview.validRows.map { it.timestampEpochMillis },
        )
        assertTrue(preview.canImport)
        assertCountersConsistent(preview)
    }

    @Test
    fun `duplicate identity uses timestamp and weight tolerance rather than calendar date`() {
        val outcome = preview(
            """
            date,weight
            2024-01-15,80.0
            2024-01-15,80.001
            2024-01-15,80.002
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready

        val preview = outcome.preview
        assertEquals(3, preview.totalSourceRows)
        assertEquals(2, preview.validCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(listOf(2, 4), preview.validRows.map { it.sourceRowNumber })
        assertEquals(listOf(3), preview.duplicateRows.map { it.sourceRowNumber })
        assertCountersConsistent(preview)
    }

    @Test
    fun `empty header only missing columns and wrong delimiter are file level errors`() {
        assertEquals(CsvPreviewOutcome.Failed(CsvPreviewFileError.EmptyFile), preview(""))
        assertEquals(CsvPreviewOutcome.Failed(CsvPreviewFileError.HeaderOnly), preview("date,weight\n"))
        assertEquals(
            CsvPreviewOutcome.Failed(CsvPreviewFileError.MissingRequiredColumns),
            preview("notes,comment\nhello,world\n"),
        )
        assertEquals(
            CsvPreviewOutcome.Failed(CsvPreviewFileError.MissingRequiredColumns),
            preview(
                "date,weight\n2024-01-10,84.6\n",
                delimiter = CsvDelimiter.SEMICOLON,
                columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
            ),
        )
    }

    @Test
    fun `partially empty rows stay row errors and do not crash preview`() {
        val outcome = preview(
            """
            date,weight
            2024-01-10,84.6
            ,
            2024-01-11,
            """.trimIndent(),
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        ) as CsvPreviewOutcome.Ready

        assertEquals(1, outcome.preview.validCount)
        assertEquals(2, outcome.preview.invalidCount)
        assertEquals(listOf(3, 4), outcome.preview.invalidRows.map { it.sourceRowNumber })
        assertFalse(outcome.preview.canImport)
        assertCountersConsistent(outcome.preview)
    }

    @Test
    fun `preview source stays independent of ui android and room`() {
        val source = previewSource().readText()

        assertFalse(source.contains("android."))
        assertFalse(source.contains("androidx."))
        assertFalse(source.contains("Compose"))
        assertFalse(source.contains("Room"))
        assertFalse(source.contains("Dao"))
        assertTrue(source.contains("class CsvPreviewBuilder"))
    }

    private fun preview(
        csv: String,
        columnSelection: CsvColumnSelection = CsvColumnSelection(),
        valueSelection: CsvValueParseSelection = CsvValueParseSelection(),
        validOnly: Boolean = false,
        delimiter: CsvDelimiter? = null,
    ): CsvPreviewOutcome = builder.build(
        text = csv,
        delimiter = delimiter,
        columnSelection = columnSelection,
        valueSelection = valueSelection,
        validOnly = validOnly,
    )

    private fun assertCountersConsistent(preview: CsvImportPreview) {
        assertEquals(preview.validRows.size, preview.validCount)
        assertEquals(preview.invalidRows.size, preview.invalidCount)
        assertEquals(preview.duplicateRows.size, preview.duplicateCount)
        assertEquals(preview.totalSourceRows, preview.validCount + preview.invalidCount + preview.duplicateCount)
    }

    private fun noon(date: LocalDate): Long = localMillis(date, LocalTime.NOON)

    private fun localMillis(date: LocalDate, time: LocalTime): Long = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()

    private fun previewSource(): File {
        val candidates = listOf(
            File("src/main/java/com/n0wa/gesundme/domain/backup/CsvPreviewBuilder.kt"),
            File("app/src/main/java/com/n0wa/gesundme/domain/backup/CsvPreviewBuilder.kt"),
        )
        return candidates.first { it.isFile }
    }
}
