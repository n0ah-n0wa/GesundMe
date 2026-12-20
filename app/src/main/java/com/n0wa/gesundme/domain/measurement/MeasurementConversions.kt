package com.n0wa.gesundme.domain.measurement

import com.n0wa.gesundme.domain.model.MeasurementSystem

/**
 * Canonical conversion constants and helpers.
 *
 * Weight storage is kilograms as IEEE-754 Float (Room REAL). Height storage is centimetres.
 * Display values use 1 decimal place in the active unit. Saving an unchanged displayed
 * edit value must keep the original canonical kilograms so 1-decimal rounding cannot
 * rewrite storage. A changed displayed value is converted exactly once, then stored as Float.
 * Display-system switching must not rewrite stored canonical values.
 */
object MeasurementConversions {
    const val POUNDS_PER_KILOGRAM: Double = 2.2046226218
    const val CENTIMETRES_PER_INCH: Double = 2.54
    const val INCHES_PER_FOOT: Int = 12
    const val MIN_HEIGHT_CM: Int = 1
    const val MAX_HEIGHT_CM: Int = 300
    const val DISPLAY_FRACTION_DIGITS: Int = 1

    fun kilogramsToPounds(kilograms: Double): Double? {
        if (!isFinitePositive(kilograms)) return null
        return kilograms * POUNDS_PER_KILOGRAM
    }

    fun poundsToKilograms(pounds: Double): Double? {
        if (!isFinitePositive(pounds)) return null
        return pounds / POUNDS_PER_KILOGRAM
    }

    /**
     * Converts a canonical kilogram weight into the active display unit.
     * Metric returns kilograms unchanged. Imperial converts to pounds.
     */
    fun kilogramsToDisplayWeight(kilograms: Double, system: MeasurementSystem): Double? {
        if (!isFinitePositive(kilograms)) return null
        return when (system) {
            MeasurementSystem.METRIC -> kilograms
            MeasurementSystem.IMPERIAL -> kilogramsToPounds(kilograms)
        }
    }

    /**
     * Converts a display-unit weight into canonical kilograms exactly once.
     * Metric interprets the value as kilograms. Imperial interprets it as pounds.
     */
    fun displayWeightToKilograms(displayWeight: Double, system: MeasurementSystem): Double? {
        if (!isFinitePositive(displayWeight)) return null
        return when (system) {
            MeasurementSystem.METRIC -> displayWeight
            MeasurementSystem.IMPERIAL -> poundsToKilograms(displayWeight)
        }
    }

    /**
     * Converts a signed kilogram delta into the active display unit.
     * Zero and negative changes are valid; non-finite values are rejected.
     */
    fun kilogramsDeltaToDisplay(deltaKg: Double, system: MeasurementSystem): Double? {
        if (!deltaKg.isFinite()) return null
        return when (system) {
            MeasurementSystem.METRIC -> deltaKg
            MeasurementSystem.IMPERIAL -> deltaKg * POUNDS_PER_KILOGRAM
        }
    }

    fun kilogramsToDisplayWeightFloat(weightKg: Float, system: MeasurementSystem): Float {
        val display = kilogramsToDisplayWeight(weightKg.toDouble(), system)
        return display?.toFloat() ?: weightKg
    }

    fun centimetresToInches(centimetres: Double): Double? {
        if (!isFinitePositive(centimetres)) return null
        return centimetres / CENTIMETRES_PER_INCH
    }

    fun inchesToCentimetres(inches: Double): Double? {
        if (!isFinitePositive(inches)) return null
        return inches * CENTIMETRES_PER_INCH
    }

    /**
     * Display-only conversion from canonical centimetres to feet and inches.
     * The returned display value must not be written back to storage unless the user edits height.
     */
    fun centimetresToFeetAndInches(heightCm: Int): ImperialHeight? {
        if (heightCm !in MIN_HEIGHT_CM..MAX_HEIGHT_CM) return null
        val totalInches = centimetresToInches(heightCm.toDouble()) ?: return null
        return normalizeImperialHeight(
            feet = 0,
            inches = totalInches
        )
    }

    /**
     * Converts a deliberate imperial height edit into canonical integer centimetres.
     * Inches are normalized before conversion. Result is rejected outside 1–300 cm.
     */
    fun imperialHeightToCanonicalCm(feet: Int, inches: Double): Int? {
        val normalized = normalizeImperialHeight(feet, inches) ?: return null
        val totalInches = normalized.feet * INCHES_PER_FOOT + normalized.inches
        val centimetres = inchesToCentimetres(totalInches) ?: return null
        val rounded = kotlin.math.round(centimetres).toInt()
        return rounded.takeIf { it in MIN_HEIGHT_CM..MAX_HEIGHT_CM }
    }

    /**
     * Normalizes imperial height so inches are in `[0, 12)`.
     * Example: 5 ft 14 in becomes 6 ft 2 in.
     */
    fun normalizeImperialHeight(feet: Int, inches: Double): ImperialHeight? {
        if (feet < 0 || !inches.isFinite() || inches < 0.0) return null
        if (feet == 0 && inches == 0.0) return null

        val extraFeet = kotlin.math.floor(inches / INCHES_PER_FOOT).toInt()
        val normalizedInches = inches - extraFeet * INCHES_PER_FOOT
        val normalizedFeet = feet + extraFeet
        if (normalizedFeet == 0 && normalizedInches == 0.0) return null
        return ImperialHeight(feet = normalizedFeet, inches = normalizedInches)
    }

    fun isFinitePositive(value: Double): Boolean {
        return value.isFinite() && value > 0.0
    }
}

data class ImperialHeight(
    val feet: Int,
    val inches: Double
)
