package com.n0wa.gesundme.domain.backup

import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

enum class CsvDateFormat {
    ISO,
    GERMAN,
    US,
    DAY_MONTH,
}

enum class CsvDecimalFormat {
    DOT,
    COMMA,
}

data class CsvValueParseSelection(val dateFormat: CsvDateFormat? = null, val decimalFormat: CsvDecimalFormat? = null)

data class CsvParsedMeasurement(val sourceRowNumber: Int, val timestampEpochMillis: Long, val weightKg: Double)

data class CsvValueRowError(val sourceRowNumber: Int, val message: String)

sealed class CsvValueParseOutcome {
    abstract val canImport: Boolean

    data class Parsed(
        val dateFormat: CsvDateFormat?,
        val decimalFormat: CsvDecimalFormat?,
        val measurements: List<CsvParsedMeasurement>,
        val rowErrors: List<CsvValueRowError>,
    ) : CsvValueParseOutcome() {
        override val canImport: Boolean = true
    }

    data class NeedsFormatSelection(
        val dateFormatRequired: Boolean,
        val decimalFormatRequired: Boolean,
        val dateFormatCandidates: List<CsvDateFormat>,
        val decimalFormatCandidates: List<CsvDecimalFormat>,
    ) : CsvValueParseOutcome() {
        override val canImport: Boolean = false
    }
}

/**
 * Turns mapped CSV cells into timestamps and canonical kilograms.
 *
 * Date-only rows become 12:00 in the supplied zone. Ambiguous slash dates and
 * mixed decimal separators stay unresolved until the user chooses a format.
 * Separators are never rewritten by guesswork.
 */
class CsvValueParser(
    private val nowEpochMillis: () -> Long = { System.currentTimeMillis() },
    private val zoneId: () -> ZoneId = { ZoneId.systemDefault() },
) {
    fun parse(
        records: List<CsvRecord>,
        mapping: CsvColumnMapping,
        selection: CsvValueParseSelection = CsvValueParseSelection(),
    ): CsvValueParseOutcome {
        val dateFormatRequired = dateFormatRequired(records, mapping, selection.dateFormat)
        val decimalFormatRequired = decimalFormatRequired(records, mapping, selection.decimalFormat)
        if (dateFormatRequired || decimalFormatRequired) {
            return CsvValueParseOutcome.NeedsFormatSelection(
                dateFormatRequired = dateFormatRequired,
                decimalFormatRequired = decimalFormatRequired,
                dateFormatCandidates = if (dateFormatRequired) SLASH_DATE_FORMATS else emptyList(),
                decimalFormatCandidates = if (decimalFormatRequired) DECIMAL_FORMATS else emptyList(),
            )
        }

        val zone = zoneId()
        val now = nowEpochMillis()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val measurements = mutableListOf<CsvParsedMeasurement>()
        val rowErrors = mutableListOf<CsvValueRowError>()
        val usedDateFormats = linkedSetOf<CsvDateFormat>()
        val decimalFormat = selection.decimalFormat ?: detectedDecimalFormat(records, mapping)

        records.forEach { record ->
            when (val parsed = parseRecord(record, mapping, selection.dateFormat, decimalFormat, zone, now, today)) {
                is RecordParse.Valid -> {
                    measurements += parsed.measurement
                    parsed.dateFormat?.let(usedDateFormats::add)
                }
                is RecordParse.Invalid -> rowErrors += CsvValueRowError(record.lineNumber, parsed.message)
            }
        }

        return CsvValueParseOutcome.Parsed(
            dateFormat = selection.dateFormat ?: usedDateFormats.singleOrNull(),
            decimalFormat = decimalFormat,
            measurements = measurements,
            rowErrors = rowErrors,
        )
    }

    private fun dateFormatRequired(records: List<CsvRecord>, mapping: CsvColumnMapping, selected: CsvDateFormat?): Boolean {
        if (selected == CsvDateFormat.US || selected == CsvDateFormat.DAY_MONTH) {
            return false
        }
        return records.any { record -> isAmbiguousSlashDate(cell(record, mapping.dateColumn)) }
    }

    private fun decimalFormatRequired(records: List<CsvRecord>, mapping: CsvColumnMapping, selected: CsvDecimalFormat?): Boolean {
        if (selected != null) {
            return false
        }
        val separators = records.mapNotNull { record -> decimalSeparator(cell(record, mapping.weightColumn)) }.toSet()
        return separators.size > 1
    }

    private fun detectedDecimalFormat(records: List<CsvRecord>, mapping: CsvColumnMapping): CsvDecimalFormat? {
        val separators = records.mapNotNull { record -> decimalSeparator(cell(record, mapping.weightColumn)) }.toSet()
        return when (separators.singleOrNull()) {
            '.' -> CsvDecimalFormat.DOT
            ',' -> CsvDecimalFormat.COMMA
            else -> null
        }
    }

    private fun parseRecord(
        record: CsvRecord,
        mapping: CsvColumnMapping,
        selectedDateFormat: CsvDateFormat?,
        decimalFormat: CsvDecimalFormat?,
        zone: ZoneId,
        now: Long,
        today: LocalDate,
    ): RecordParse {
        val dateCell = cell(record, mapping.dateColumn)
        if (dateCell.isEmpty()) {
            return RecordParse.Invalid("Missing date")
        }
        val dateParse = parseDate(dateCell, selectedDateFormat) ?: return RecordParse.Invalid("Invalid date")
        if (dateParse.date.isBefore(EARLIEST_DATE)) {
            return RecordParse.Invalid("Date is before 1970")
        }
        if (dateParse.date.isAfter(today)) {
            return RecordParse.Invalid("Date is after today")
        }

        val timeCell = mapping.timeColumn?.let { cell(record, it) }.orEmpty()
        val dateOnly = timeCell.isEmpty()
        val time = if (dateOnly) {
            LocalTime.NOON
        } else {
            parseTime(timeCell) ?: return RecordParse.Invalid("Invalid time")
        }
        val timestamp = toEpochMillis(LocalDateTime.of(dateParse.date, time), zone)
            ?: return RecordParse.Invalid("Invalid time")
        if (!dateOnly && timestamp > now) {
            return RecordParse.Invalid("Date and time are in the future")
        }

        val weightCell = cell(record, mapping.weightColumn)
        if (weightCell.isEmpty()) {
            return RecordParse.Invalid("Missing weight")
        }
        val weight = parseWeight(weightCell, decimalFormat) ?: return RecordParse.Invalid("Invalid weight")
        val unit = resolveUnit(record, mapping) ?: return RecordParse.Invalid("Unknown unit")
        val weightKg = when (unit) {
            CsvWeightUnit.KG -> weight
            CsvWeightUnit.LB -> MeasurementConversions.poundsToKilograms(weight)
        } ?: return RecordParse.Invalid("Invalid weight")
        if (!isStorableWeight(weightKg)) {
            return RecordParse.Invalid("Invalid weight")
        }
        return RecordParse.Valid(
            measurement = CsvParsedMeasurement(
                sourceRowNumber = record.lineNumber,
                timestampEpochMillis = timestamp,
                weightKg = weightKg,
            ),
            dateFormat = dateParse.format,
        )
    }

    private fun parseDate(raw: String, selectedDateFormat: CsvDateFormat?): DateParse? {
        val value = raw.trim()
        parseWith(value, ISO_DATE, CsvDateFormat.ISO)?.let { return it }
        parseWith(value, GERMAN_DATE, CsvDateFormat.GERMAN)?.let { return it }
        if (!SLASH_DATE.matches(value)) {
            return null
        }
        val us = parseWith(value, US_DATE, CsvDateFormat.US)
        val dayMonth = parseWith(value, DAY_MONTH_DATE, CsvDateFormat.DAY_MONTH)
        return when (selectedDateFormat) {
            CsvDateFormat.US -> us
            CsvDateFormat.DAY_MONTH -> dayMonth
            CsvDateFormat.ISO, CsvDateFormat.GERMAN -> null
            null -> when {
                us != null && dayMonth != null && us.date == dayMonth.date -> us
                us != null && dayMonth == null -> us
                dayMonth != null && us == null -> dayMonth
                else -> null
            }
        }
    }

    private fun isAmbiguousSlashDate(raw: String): Boolean {
        val value = raw.trim()
        if (!SLASH_DATE.matches(value)) {
            return false
        }
        val us = parseWith(value, US_DATE, CsvDateFormat.US) ?: return false
        val dayMonth = parseWith(value, DAY_MONTH_DATE, CsvDateFormat.DAY_MONTH) ?: return false
        return us.date != dayMonth.date
    }

    private fun parseWith(value: String, formatter: DateTimeFormatter, format: CsvDateFormat): DateParse? = try {
        DateParse(LocalDate.parse(value, formatter), format)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun parseTime(raw: String): LocalTime? {
        TIME_FORMATTERS.forEach { formatter ->
            try {
                return LocalTime.parse(raw.trim(), formatter)
            } catch (_: DateTimeParseException) {
                // Try the next strict local-time pattern.
            }
        }
        return null
    }

    private fun toEpochMillis(localDateTime: LocalDateTime, zone: ZoneId): Long? {
        val offsets = zone.rules.getValidOffsets(localDateTime)
        if (offsets.isEmpty()) {
            return null
        }
        return try {
            ZonedDateTime.ofLocal(localDateTime, zone, offsets.first()).toInstant().toEpochMilli()
        } catch (_: DateTimeException) {
            null
        }
    }

    private fun parseWeight(raw: String, decimalFormat: CsvDecimalFormat?): Double? {
        val value = raw.trim()
        val format = decimalFormat ?: when (decimalSeparator(value)) {
            '.' -> CsvDecimalFormat.DOT
            ',' -> CsvDecimalFormat.COMMA
            else -> CsvDecimalFormat.DOT
        }
        val pattern = when (format) {
            CsvDecimalFormat.DOT -> DOT_WEIGHT
            CsvDecimalFormat.COMMA -> COMMA_WEIGHT
        }
        if (!pattern.matches(value)) {
            return null
        }
        val normalized = if (format == CsvDecimalFormat.COMMA) value.replace(',', '.') else value
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun resolveUnit(record: CsvRecord, mapping: CsvColumnMapping): CsvWeightUnit? {
        val unitColumn = mapping.unitColumn ?: return mapping.defaultUnit
        return when (cell(record, unitColumn).lowercase()) {
            "kg", "kgs", "kilogram" -> CsvWeightUnit.KG
            "lb", "lbs", "pound", "pounds" -> CsvWeightUnit.LB
            else -> null
        }
    }

    private fun isStorableWeight(weightKg: Double): Boolean {
        if (!weightKg.isFinite() || weightKg <= 0.0) {
            return false
        }
        val stored = weightKg.toFloat()
        return stored.isFinite() && stored > 0f
    }

    private fun decimalSeparator(raw: String): Char? {
        val value = raw.trim()
        val hasDot = value.contains('.')
        val hasComma = value.contains(',')
        return when {
            hasDot && hasComma -> null
            hasDot -> '.'
            hasComma -> ','
            else -> null
        }
    }

    private fun cell(record: CsvRecord, index: Int): String = record.columns.getOrNull(index)?.trim().orEmpty()

    private data class DateParse(val date: LocalDate, val format: CsvDateFormat)

    private sealed class RecordParse {
        data class Valid(val measurement: CsvParsedMeasurement, val dateFormat: CsvDateFormat?) : RecordParse()

        data class Invalid(val message: String) : RecordParse()
    }

    private companion object {
        val EARLIEST_DATE: LocalDate = LocalDate.of(1970, 1, 1)
        val SLASH_DATE_FORMATS = listOf(CsvDateFormat.US, CsvDateFormat.DAY_MONTH)
        val DECIMAL_FORMATS = listOf(CsvDecimalFormat.DOT, CsvDecimalFormat.COMMA)
        val ISO_DATE: DateTimeFormatter = strictFormatter("uuuu-MM-dd")
        val GERMAN_DATE: DateTimeFormatter = strictFormatter("dd.MM.uuuu")
        val US_DATE: DateTimeFormatter = strictFormatter("MM/dd/uuuu")
        val DAY_MONTH_DATE: DateTimeFormatter = strictFormatter("dd/MM/uuuu")
        val SLASH_DATE = Regex("""\d{2}/\d{2}/\d{4}""")
        val DOT_WEIGHT = Regex("""\d+(\.\d+)?""")
        val COMMA_WEIGHT = Regex("""\d+(,\d+)?""")
        val TIME_FORMATTERS = listOf(
            strictFormatter("HH:mm"),
            strictFormatter("HH:mm:ss"),
            strictFormatter("H:mm"),
            strictFormatter("H:mm:ss"),
        )

        fun strictFormatter(pattern: String): DateTimeFormatter =
            DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT)
    }
}
