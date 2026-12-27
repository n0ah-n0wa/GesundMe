package com.n0wa.gesundme.domain.backup

enum class CsvWeightUnit {
    KG,
    LB,
}

data class CsvColumnSuggestions(
    val dateColumns: List<Int>,
    val weightColumns: List<Int>,
    val unitColumns: List<Int>,
    val timeColumns: List<Int>,
    val unitHint: CsvWeightUnit?,
)

data class CsvColumnSelection(
    val dateColumn: Int? = null,
    val weightColumn: Int? = null,
    val unitColumn: Int? = null,
    val timeColumn: Int? = null,
    val defaultUnit: CsvWeightUnit? = null,
)

data class CsvColumnMapping(
    val dateColumn: Int,
    val weightColumn: Int,
    val unitColumn: Int?,
    val timeColumn: Int?,
    val defaultUnit: CsvWeightUnit?,
)

data class CsvUnitRowError(val lineNumber: Int, val value: String)

enum class CsvMappingError {
    MissingRequiredColumns,
}

sealed class CsvMappingOutcome {
    abstract val canImport: Boolean

    data class Ready(
        val mapping: CsvColumnMapping,
        val suggestions: CsvColumnSuggestions,
        val unitHint: CsvWeightUnit?,
        val rowErrors: List<CsvUnitRowError>,
    ) : CsvMappingOutcome() {
        override val canImport: Boolean = true
    }

    data class NeedsSelection(val suggestions: CsvColumnSuggestions) : CsvMappingOutcome() {
        override val canImport: Boolean = false
    }

    data class NeedsUnitSelection(val mapping: CsvColumnMapping, val suggestions: CsvColumnSuggestions, val unitHint: CsvWeightUnit?) :
        CsvMappingOutcome() {
        override val canImport: Boolean = false
    }

    data class Failed(val error: CsvMappingError) : CsvMappingOutcome() {
        override val canImport: Boolean = false
    }
}

/**
 * Maps CSV headers onto date, weight, and optional unit/time columns.
 *
 * Suggestions come from normalized aliases. Explicit user column choices win.
 * A weight header such as `weight_lbs` may hint at a unit, but it never
 * replaces an explicit kg/lb selection and never fills a missing unit by itself.
 */
class CsvColumnMapper {
    fun suggest(headers: List<String>): CsvColumnSuggestions {
        val normalized = headers.map(::normalizeHeader)
        return CsvColumnSuggestions(
            dateColumns = matchingColumns(normalized, DATE_ALIASES),
            weightColumns = matchingColumns(normalized, WEIGHT_ALIASES),
            unitColumns = matchingColumns(normalized, UNIT_ALIASES),
            timeColumns = matchingColumns(normalized, TIME_ALIASES),
            unitHint = unitHint(normalized),
        )
    }

    fun resolve(headers: List<String>, records: List<CsvRecord>, selection: CsvColumnSelection = CsvColumnSelection()): CsvMappingOutcome {
        val suggestions = suggest(headers)
        val dateColumn = resolveRequiredColumn(selection.dateColumn, suggestions.dateColumns, headers.size)
        val weightColumn = resolveRequiredColumn(selection.weightColumn, suggestions.weightColumns, headers.size)
        if (dateColumn is ColumnResolution.Missing || weightColumn is ColumnResolution.Missing) {
            return CsvMappingOutcome.Failed(CsvMappingError.MissingRequiredColumns)
        }
        if (dateColumn is ColumnResolution.Ambiguous || weightColumn is ColumnResolution.Ambiguous) {
            return CsvMappingOutcome.NeedsSelection(suggestions)
        }
        val mapping = CsvColumnMapping(
            dateColumn = (dateColumn as ColumnResolution.Selected).index,
            weightColumn = (weightColumn as ColumnResolution.Selected).index,
            unitColumn = resolveOptionalColumn(selection.unitColumn, suggestions.unitColumns, headers.size),
            timeColumn = resolveOptionalColumn(selection.timeColumn, suggestions.timeColumns, headers.size),
            defaultUnit = selection.defaultUnit,
        )
        if (mapping.unitColumn == null && mapping.defaultUnit == null) {
            return CsvMappingOutcome.NeedsUnitSelection(
                mapping = mapping,
                suggestions = suggestions,
                unitHint = suggestions.unitHint,
            )
        }
        return CsvMappingOutcome.Ready(
            mapping = mapping,
            suggestions = suggestions,
            unitHint = suggestions.unitHint,
            rowErrors = unitRowErrors(records, mapping.unitColumn),
        )
    }

    private fun resolveRequiredColumn(explicit: Int?, suggested: List<Int>, columnCount: Int): ColumnResolution = when {
        explicit != null && explicit in 0 until columnCount -> ColumnResolution.Selected(explicit)
        explicit != null -> ColumnResolution.Missing
        suggested.size == 1 -> ColumnResolution.Selected(suggested.single())
        suggested.size > 1 -> ColumnResolution.Ambiguous
        else -> ColumnResolution.Missing
    }

    private fun resolveOptionalColumn(explicit: Int?, suggested: List<Int>, columnCount: Int): Int? = when {
        explicit != null && explicit in 0 until columnCount -> explicit
        explicit != null -> null
        suggested.size == 1 -> suggested.single()
        else -> null
    }

    private fun unitRowErrors(records: List<CsvRecord>, unitColumn: Int?): List<CsvUnitRowError> {
        if (unitColumn == null) {
            return emptyList()
        }
        return records.mapNotNull { record ->
            val value = record.columns.getOrNull(unitColumn).orEmpty()
            if (isRecognizedUnit(value)) {
                null
            } else {
                CsvUnitRowError(lineNumber = record.lineNumber, value = value)
            }
        }
    }

    private fun unitHint(normalizedHeaders: List<String>): CsvWeightUnit? {
        val hints = normalizedHeaders.mapNotNull { header ->
            when (header) {
                "weight_kg" -> CsvWeightUnit.KG
                "weight_lb", "weight_lbs" -> CsvWeightUnit.LB
                else -> null
            }
        }.distinct()
        return hints.singleOrNull()
    }

    private fun matchingColumns(normalizedHeaders: List<String>, aliases: Set<String>): List<Int> =
        normalizedHeaders.mapIndexedNotNull { index, header -> index.takeIf { header in aliases } }

    private fun isRecognizedUnit(value: String): Boolean = normalizeHeader(value) in RECOGNIZED_UNITS

    private fun normalizeHeader(value: String): String = value.trim().lowercase().replace(WHITESPACE_OR_UNDERSCORE, "_")

    private sealed class ColumnResolution {
        data class Selected(val index: Int) : ColumnResolution()

        data object Ambiguous : ColumnResolution()

        data object Missing : ColumnResolution()
    }

    private companion object {
        val WHITESPACE_OR_UNDERSCORE = Regex("[\\s_]+")
        val DATE_ALIASES = setOf("date", "measurement_date", "measured_at", "datum")
        val WEIGHT_ALIASES = setOf("weight", "weight_kg", "weight_lbs", "weight_lb", "gewicht")
        val UNIT_ALIASES = setOf("unit", "weight_unit", "measurement_unit")
        val TIME_ALIASES = setOf("time", "measurement_time")
        val RECOGNIZED_UNITS = setOf("kg", "kgs", "kilogram", "lb", "lbs", "pound", "pounds")
    }
}
