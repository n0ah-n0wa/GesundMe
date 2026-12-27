package com.n0wa.gesundme.domain.backup

data class CsvImportPreview(
    val delimiter: CsvDelimiter,
    val dateFormat: CsvDateFormat?,
    val decimalFormat: CsvDecimalFormat?,
    val columns: List<String>,
    val mapping: CsvColumnMapping,
    val totalSourceRows: Int,
    val validCount: Int,
    val invalidCount: Int,
    val duplicateCount: Int,
    val earliestTimestampEpochMillis: Long?,
    val latestTimestampEpochMillis: Long?,
    val validRows: List<CsvParsedMeasurement>,
    val invalidRows: List<CsvValueRowError>,
    val duplicateRows: List<CsvParsedMeasurement>,
    val validOnly: Boolean,
    val validOnlyAvailable: Boolean,
    val canImport: Boolean,
)

enum class CsvPreviewFileError {
    EmptyFile,
    HeaderOnly,
    MalformedUtf8,
    MalformedQuoting,
    MissingRequiredColumns,
}

sealed class CsvPreviewOutcome {
    data class Ready(val preview: CsvImportPreview) : CsvPreviewOutcome()

    data class NeedsDelimiterSelection(val candidates: List<CsvDelimiter>) : CsvPreviewOutcome()

    data class NeedsColumnSelection(val suggestions: CsvColumnSuggestions, val columns: List<String>) : CsvPreviewOutcome()

    data class NeedsUnitSelection(
        val mapping: CsvColumnMapping,
        val suggestions: CsvColumnSuggestions,
        val unitHint: CsvWeightUnit?,
        val columns: List<String>,
    ) : CsvPreviewOutcome()

    data class NeedsFormatSelection(
        val dateFormatRequired: Boolean,
        val decimalFormatRequired: Boolean,
        val dateFormatCandidates: List<CsvDateFormat>,
        val decimalFormatCandidates: List<CsvDecimalFormat>,
        val columns: List<String>,
        val mapping: CsvColumnMapping,
    ) : CsvPreviewOutcome()

    data class Failed(val error: CsvPreviewFileError) : CsvPreviewOutcome()
}

/**
 * Builds a CSV import preview from tokenizer, mapping, and value parsing.
 *
 * Duplicate identity is timestamp plus weight tolerance. Invalid rows stay
 * visible. Import of a mixed file requires an explicit valid-only choice.
 * Existing database duplicates are not queried here.
 */
class CsvPreviewBuilder(
    private val recordParser: CsvRecordParser = CsvRecordParser(),
    private val columnMapper: CsvColumnMapper = CsvColumnMapper(),
    private val valueParser: CsvValueParser = CsvValueParser(),
) {
    fun build(
        text: String,
        delimiter: CsvDelimiter? = null,
        columnSelection: CsvColumnSelection = CsvColumnSelection(),
        valueSelection: CsvValueParseSelection = CsvValueParseSelection(),
        validOnly: Boolean = false,
    ): CsvPreviewOutcome = when (val parsed = recordParser.parse(text, delimiter)) {
        is CsvParseOutcome.Failed -> CsvPreviewOutcome.Failed(parsed.error.toPreviewError())
        is CsvParseOutcome.AmbiguousDelimiter -> CsvPreviewOutcome.NeedsDelimiterSelection(parsed.candidates)
        is CsvParseOutcome.Parsed -> buildParsed(parsed, columnSelection, valueSelection, validOnly)
    }

    fun build(
        utf8: ByteArray,
        delimiter: CsvDelimiter? = null,
        columnSelection: CsvColumnSelection = CsvColumnSelection(),
        valueSelection: CsvValueParseSelection = CsvValueParseSelection(),
        validOnly: Boolean = false,
    ): CsvPreviewOutcome = when (val parsed = recordParser.parse(utf8, delimiter)) {
        is CsvParseOutcome.Failed -> CsvPreviewOutcome.Failed(parsed.error.toPreviewError())
        is CsvParseOutcome.AmbiguousDelimiter -> CsvPreviewOutcome.NeedsDelimiterSelection(parsed.candidates)
        is CsvParseOutcome.Parsed -> buildParsed(parsed, columnSelection, valueSelection, validOnly)
    }

    private fun buildParsed(
        parsed: CsvParseOutcome.Parsed,
        columnSelection: CsvColumnSelection,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvPreviewOutcome {
        if (parsed.records.isEmpty()) {
            return CsvPreviewOutcome.Failed(CsvPreviewFileError.EmptyFile)
        }
        val headers = parsed.records.first().columns
        val dataRecords = parsed.records.drop(1)
        if (dataRecords.isEmpty()) {
            return CsvPreviewOutcome.Failed(CsvPreviewFileError.HeaderOnly)
        }
        return when (val mapping = columnMapper.resolve(headers, dataRecords, columnSelection)) {
            is CsvMappingOutcome.Failed -> CsvPreviewOutcome.Failed(CsvPreviewFileError.MissingRequiredColumns)
            is CsvMappingOutcome.NeedsSelection -> CsvPreviewOutcome.NeedsColumnSelection(mapping.suggestions, headers)
            is CsvMappingOutcome.NeedsUnitSelection -> CsvPreviewOutcome.NeedsUnitSelection(
                mapping = mapping.mapping,
                suggestions = mapping.suggestions,
                unitHint = mapping.unitHint,
                columns = headers,
            )
            is CsvMappingOutcome.Ready -> buildReady(
                parsed = parsed,
                headers = headers,
                dataRecords = dataRecords,
                mapping = mapping.mapping,
                valueSelection = valueSelection,
                validOnly = validOnly,
            )
        }
    }

    private fun buildReady(
        parsed: CsvParseOutcome.Parsed,
        headers: List<String>,
        dataRecords: List<CsvRecord>,
        mapping: CsvColumnMapping,
        valueSelection: CsvValueParseSelection,
        validOnly: Boolean,
    ): CsvPreviewOutcome = when (val values = valueParser.parse(dataRecords, mapping, valueSelection)) {
        is CsvValueParseOutcome.NeedsFormatSelection -> CsvPreviewOutcome.NeedsFormatSelection(
            dateFormatRequired = values.dateFormatRequired,
            decimalFormatRequired = values.decimalFormatRequired,
            dateFormatCandidates = values.dateFormatCandidates,
            decimalFormatCandidates = values.decimalFormatCandidates,
            columns = headers,
            mapping = mapping,
        )
        is CsvValueParseOutcome.Parsed -> {
            val validRows = mutableListOf<CsvParsedMeasurement>()
            val duplicateRows = mutableListOf<CsvParsedMeasurement>()
            values.measurements.forEach { candidate ->
                if (validRows.any { kept -> isDuplicate(kept, candidate) }) {
                    duplicateRows += candidate
                } else {
                    validRows += candidate
                }
            }
            val validOnlyAvailable = validRows.isNotEmpty() && values.rowErrors.isNotEmpty()
            CsvPreviewOutcome.Ready(
                CsvImportPreview(
                    delimiter = parsed.delimiter,
                    dateFormat = values.dateFormat,
                    decimalFormat = values.decimalFormat,
                    columns = headers,
                    mapping = mapping,
                    totalSourceRows = dataRecords.size,
                    validCount = validRows.size,
                    invalidCount = values.rowErrors.size,
                    duplicateCount = duplicateRows.size,
                    earliestTimestampEpochMillis = validRows.minOfOrNull { it.timestampEpochMillis },
                    latestTimestampEpochMillis = validRows.maxOfOrNull { it.timestampEpochMillis },
                    validRows = validRows,
                    invalidRows = values.rowErrors,
                    duplicateRows = duplicateRows,
                    validOnly = validOnly,
                    validOnlyAvailable = validOnlyAvailable,
                    canImport = validRows.isNotEmpty() && (values.rowErrors.isEmpty() || validOnly),
                ),
            )
        }
    }

    private fun isDuplicate(left: CsvParsedMeasurement, right: CsvParsedMeasurement): Boolean = MeasurementDuplicateIdentity.areDuplicates(
        leftTimestampEpochMillis = left.timestampEpochMillis,
        leftWeightKg = left.weightKg,
        rightTimestampEpochMillis = right.timestampEpochMillis,
        rightWeightKg = right.weightKg,
    )

    private fun CsvParseError.toPreviewError(): CsvPreviewFileError = when (this) {
        CsvParseError.MalformedUtf8 -> CsvPreviewFileError.MalformedUtf8
        CsvParseError.MalformedQuoting -> CsvPreviewFileError.MalformedQuoting
    }
}
