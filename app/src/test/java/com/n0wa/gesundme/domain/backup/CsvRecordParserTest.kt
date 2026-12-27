package com.n0wa.gesundme.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets

class CsvRecordParserTest {
    private val parser = CsvRecordParser()

    @Test
    fun `comma delimited records keep original line numbers`() {
        val outcome = parser.parse(
            """
            date,weight
            2024-01-01,84.6
            2024-01-02,84.4
            """.trimIndent(),
        ) as CsvParseOutcome.Parsed

        assertEquals(CsvDelimiter.COMMA, outcome.delimiter)
        assertEquals(
            listOf(
                CsvRecord(1, listOf("date", "weight")),
                CsvRecord(2, listOf("2024-01-01", "84.6")),
                CsvRecord(3, listOf("2024-01-02", "84.4")),
            ),
            outcome.records,
        )
    }

    @Test
    fun `semicolon delimiter is detected when decimal commas appear in values`() {
        val outcome = parser.parse("date;weight\n01.01.2024;84,6\n") as CsvParseOutcome.Parsed

        assertEquals(CsvDelimiter.SEMICOLON, outcome.delimiter)
        assertEquals(listOf("01.01.2024", "84,6"), outcome.records[1].columns)
    }

    @Test
    fun `tab delimiter is detected`() {
        val outcome = parser.parse("date\tweight\n2024-01-01\t84.6\n") as CsvParseOutcome.Parsed

        assertEquals(CsvDelimiter.TAB, outcome.delimiter)
        assertEquals(listOf("2024-01-01", "84.6"), outcome.records[1].columns)
    }

    @Test
    fun `quoted fields may contain the delimiter`() {
        val outcome = parser.parse("date,note\n2024-01-01,\"morning, after breakfast\"\n") as CsvParseOutcome.Parsed

        assertEquals(listOf("2024-01-01", "morning, after breakfast"), outcome.records[1].columns)
    }

    @Test
    fun `escaped quotes become a single quote in the field`() {
        val outcome = parser.parse("note\n\"He said \"\"hello\"\"\"\n") as CsvParseOutcome.Parsed

        assertEquals(listOf("He said \"hello\""), outcome.records[1].columns)
    }

    @Test
    fun `utf8 bom is ignored`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "date,weight\n2024-01-01,84.6\n".toByteArray(StandardCharsets.UTF_8)

        val outcome = parser.parse(bytes) as CsvParseOutcome.Parsed

        assertEquals(listOf("date", "weight"), outcome.records.first().columns)
        assertEquals(1, outcome.records.first().lineNumber)
    }

    @Test
    fun `blank lines are skipped and later records keep original line numbers`() {
        val outcome = parser.parse("date,weight\n\n2024-01-01,84.6\n\n2024-01-02,84.4\n") as CsvParseOutcome.Parsed

        assertEquals(listOf(1, 3, 5), outcome.records.map { it.lineNumber })
        assertEquals(listOf("2024-01-02", "84.4"), outcome.records.last().columns)
    }

    @Test
    fun `malformed quoting is a file level error without partial records`() {
        val outcome = parser.parse("date,weight\n2024-01-01,\"84.6\n2024-01-02,84.4\n")

        assertEquals(CsvParseOutcome.Failed(CsvParseError.MalformedQuoting), outcome)
        assertFalse(outcome is CsvParseOutcome.Parsed)
    }

    @Test
    fun `ambiguous delimiter returns the candidate choices`() {
        val outcome = parser.parse("a,b;c\n1,2;3\n") as CsvParseOutcome.AmbiguousDelimiter

        assertEquals(listOf(CsvDelimiter.COMMA, CsvDelimiter.SEMICOLON), outcome.candidates)
    }

    @Test
    fun `explicit delimiter parses without detection`() {
        val outcome = parser.parse("a,b;c\n1,2;3\n", delimiter = CsvDelimiter.SEMICOLON) as CsvParseOutcome.Parsed

        assertEquals(CsvDelimiter.SEMICOLON, outcome.delimiter)
        assertEquals(listOf("a,b", "c"), outcome.records.first().columns)
    }

    @Test
    fun `malformed utf8 is a file level error`() {
        val outcome = parser.parse(byteArrayOf(0xC3.toByte(), 0x28))

        assertEquals(CsvParseOutcome.Failed(CsvParseError.MalformedUtf8), outcome)
    }

    @Test
    fun `parser source stays independent of android room and compose`() {
        val source = parserSource().readText()

        assertFalse(source.contains("android."))
        assertFalse(source.contains("androidx."))
        assertFalse(source.contains("Room"))
        assertFalse(source.contains("split(','") || source.contains("split(\",\")"))
        assertTrue(source.contains("class CsvRecordParser"))
    }

    private fun parserSource(): File {
        val candidates = listOf(
            File("src/main/java/com/n0wa/gesundme/domain/backup/CsvRecordParser.kt"),
            File("app/src/main/java/com/n0wa/gesundme/domain/backup/CsvRecordParser.kt"),
        )
        return candidates.first { it.isFile }
    }
}
