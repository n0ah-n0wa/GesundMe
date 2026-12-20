package com.n0wa.gesundme.domain.measurement

/**
 * Decimal input/output policy:
 * - Parsing accepts either `,` or `.` as the decimal separator.
 * - All commas are normalized to periods before parsing, matching current app behavior.
 * - Mixed or grouped forms such as `1,234.5` are treated as malformed.
 * - Formatting uses `.` by default and can emit `,` when requested.
 * - Locale-aware formatting uses the locale decimal separator when it is `.` or `,`.
 *   Other separators fall back to `.` so the value remains parseable by this policy.
 * - Locale-specific grouping separators are not applied here.
 */
object MeasurementInput {
    fun normalizeDecimalSeparator(raw: String): String {
        return raw.trim().replace(',', '.')
    }

    fun parseDecimal(raw: String): Double? {
        val normalized = normalizeDecimalSeparator(raw)
        if (normalized.isEmpty()) return null
        if (normalized.count { it == '.' } > 1) return null
        val value = normalized.toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() }
    }

    fun parsePositiveDecimal(raw: String): Double? {
        return parseDecimal(raw)?.takeIf { MeasurementConversions.isFinitePositive(it) }
    }

    fun parsePositiveWeight(raw: String): Double? = parsePositiveDecimal(raw)

    fun parseFeet(raw: String): Int? {
        val normalized = raw.trim()
        if (normalized.isEmpty()) return null
        val feet = normalized.toIntOrNull() ?: return null
        return feet.takeIf { it >= 0 }
    }

    fun parseInches(raw: String): Double? {
        val value = parseDecimal(raw) ?: return null
        return value.takeIf { it >= 0.0 }
    }

    fun parseImperialHeight(feetRaw: String, inchesRaw: String): ImperialHeight? {
        val feet = parseFeet(feetRaw) ?: return null
        val inches = parseInches(inchesRaw) ?: return null
        return MeasurementConversions.normalizeImperialHeight(feet, inches)
    }

    fun parseCanonicalHeightCm(feetRaw: String, inchesRaw: String): Int? {
        val height = parseImperialHeight(feetRaw, inchesRaw) ?: return null
        return MeasurementConversions.imperialHeightToCanonicalCm(height.feet, height.inches)
    }

    fun formatDecimal(
        value: Double,
        fractionDigits: Int = 1,
        decimalSeparator: Char = '.'
    ): String? {
        if (!value.isFinite() || fractionDigits < 0) return null
        if (decimalSeparator != '.' && decimalSeparator != ',') return null
        val formatted = String.format(java.util.Locale.US, "%.${fractionDigits}f", value)
        return if (decimalSeparator == ',') formatted.replace('.', ',') else formatted
    }

    fun localeDecimalSeparator(locale: java.util.Locale = java.util.Locale.getDefault()): Char {
        val separator = java.text.DecimalFormatSymbols.getInstance(locale).decimalSeparator
        return if (separator == ',') ',' else '.'
    }

    fun formatDecimalForLocale(
        value: Double,
        fractionDigits: Int = MeasurementConversions.DISPLAY_FRACTION_DIGITS,
        locale: java.util.Locale = java.util.Locale.getDefault()
    ): String? {
        return formatDecimal(
            value = value,
            fractionDigits = fractionDigits,
            decimalSeparator = localeDecimalSeparator(locale)
        )
    }
}
