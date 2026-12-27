package com.n0wa.gesundme.domain.backup

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

enum class CsvDelimiter(val character: Char) {
    COMMA(','),
    SEMICOLON(';'),
    TAB('\t'),
}

data class CsvRecord(val lineNumber: Int, val columns: List<String>)

sealed class CsvParseOutcome {
    data class Parsed(val delimiter: CsvDelimiter, val records: List<CsvRecord>) : CsvParseOutcome()

    data class AmbiguousDelimiter(val candidates: List<CsvDelimiter>) : CsvParseOutcome()

    data class Failed(val error: CsvParseError) : CsvParseOutcome()
}

enum class CsvParseError {
    MalformedUtf8,
    MalformedQuoting,
}

/**
 * Tokenizes CSV records without interpreting dates, weights, or units.
 *
 * Quoted fields, escaped quotes, UTF-8, and an optional BOM are supported.
 * Blank lines are ignored, but remaining records keep their original 1-based
 * line numbers. A parse failure returns no records.
 */
class CsvRecordParser {
    fun parse(text: String, delimiter: CsvDelimiter? = null): CsvParseOutcome = parseDecoded(text.removePrefix("\uFEFF"), delimiter)

    fun parse(utf8: ByteArray, delimiter: CsvDelimiter? = null): CsvParseOutcome {
        val text = decodeUtf8(utf8) ?: return CsvParseOutcome.Failed(CsvParseError.MalformedUtf8)
        return parse(text, delimiter)
    }

    private fun parseDecoded(text: String, delimiter: CsvDelimiter?): CsvParseOutcome {
        if (delimiter != null) {
            return parseWithDelimiter(text, delimiter)
        }
        val parsedByDelimiter = CsvDelimiter.entries.associateWith { candidate -> parseWithDelimiter(text, candidate) }
        val successful = parsedByDelimiter.filterValues { outcome -> outcome is CsvParseOutcome.Parsed }
        if (successful.isEmpty()) {
            return CsvParseOutcome.Failed(CsvParseError.MalformedQuoting)
        }
        val viable = CsvDelimiter.entries.filter { candidate ->
            val parsed = successful[candidate] as? CsvParseOutcome.Parsed ?: return@filter false
            isConsistentMultiColumn(parsed.records)
        }
        return when (viable.size) {
            0 -> successful[CsvDelimiter.COMMA]
                ?: successful.values.first()
            1 -> parsedByDelimiter.getValue(viable.single())
            else -> CsvParseOutcome.AmbiguousDelimiter(viable)
        }
    }

    private fun parseWithDelimiter(text: String, delimiter: CsvDelimiter): CsvParseOutcome {
        val records = mutableListOf<CsvRecord>()
        var index = 0
        var lineNumber = 1
        while (index < text.length) {
            val recordStartLine = lineNumber
            val columns = mutableListOf<String>()
            var field = StringBuilder()
            var inQuotes = false
            var fieldStarted = false
            var quotedField = false
            var recordEnded = false
            while (index < text.length && !recordEnded) {
                val current = text[index]
                when {
                    inQuotes -> {
                        when (current) {
                            '"' -> {
                                if (index + 1 < text.length && text[index + 1] == '"') {
                                    field.append('"')
                                    index += 2
                                } else {
                                    inQuotes = false
                                    index += 1
                                }
                            }
                            '\n' -> {
                                field.append(current)
                                lineNumber += 1
                                index += 1
                            }
                            '\r' -> {
                                field.append('\n')
                                lineNumber += 1
                                index += 1
                                if (index < text.length && text[index] == '\n') {
                                    index += 1
                                }
                            }
                            else -> {
                                field.append(current)
                                index += 1
                            }
                        }
                    }
                    current == '"' && !fieldStarted -> {
                        inQuotes = true
                        quotedField = true
                        fieldStarted = true
                        index += 1
                    }
                    current == '"' -> return CsvParseOutcome.Failed(CsvParseError.MalformedQuoting)
                    current == delimiter.character -> {
                        columns += field.toString()
                        field = StringBuilder()
                        fieldStarted = false
                        quotedField = false
                        index += 1
                    }
                    current == '\n' || current == '\r' -> {
                        columns += field.toString()
                        recordEnded = true
                        index = consumeLineBreak(text, index)
                        lineNumber += 1
                    }
                    quotedField -> return CsvParseOutcome.Failed(CsvParseError.MalformedQuoting)
                    else -> {
                        field.append(current)
                        fieldStarted = true
                        index += 1
                    }
                }
            }
            if (inQuotes) {
                return CsvParseOutcome.Failed(CsvParseError.MalformedQuoting)
            }
            if (!recordEnded) {
                columns += field.toString()
            }
            if (!isBlankRecord(columns)) {
                records += CsvRecord(lineNumber = recordStartLine, columns = columns)
            }
        }
        return CsvParseOutcome.Parsed(delimiter = delimiter, records = records)
    }

    private fun consumeLineBreak(text: String, index: Int): Int = when {
        text[index] == '\r' && index + 1 < text.length && text[index + 1] == '\n' -> index + 2
        else -> index + 1
    }

    private fun isBlankRecord(columns: List<String>): Boolean = columns.size == 1 && columns.single().isEmpty()

    private fun isConsistentMultiColumn(records: List<CsvRecord>): Boolean {
        if (records.isEmpty()) {
            return false
        }
        val columnCount = records.first().columns.size
        return columnCount >= 2 && records.all { record -> record.columns.size == columnCount }
    }

    private fun decodeUtf8(utf8: ByteArray): String? {
        val hasBom = utf8.size >= 3 &&
            utf8[0] == 0xEF.toByte() &&
            utf8[1] == 0xBB.toByte() &&
            utf8[2] == 0xBF.toByte()
        val withoutBom = if (hasBom) utf8.copyOfRange(3, utf8.size) else utf8
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(withoutBom)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }
}
