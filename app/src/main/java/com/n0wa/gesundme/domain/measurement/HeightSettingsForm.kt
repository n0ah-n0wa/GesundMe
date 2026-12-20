package com.n0wa.gesundme.domain.measurement

import com.n0wa.gesundme.domain.model.MeasurementSystem

/**
 * Settings height editor state.
 *
 * Canonical height is always integer centimetres. Display fields are derived from that
 * value unless the user edits height in the current system. Switching Metric/Imperial
 * never writes a rounded display conversion back to storage by itself.
 */
data class HeightSettingsForm(
    val measurementSystem: MeasurementSystem,
    val canonicalHeightCm: Int,
    val heightEditedInCurrentSystem: Boolean,
    val metricInput: String,
    val feetInput: String,
    val inchesInput: String
) {
    fun switchSystem(system: MeasurementSystem): HeightSettingsForm {
        if (system == measurementSystem) return this
        val resolvedCanonical = if (heightEditedInCurrentSystem) {
            canonicalHeightForSave() ?: canonicalHeightCm
        } else {
            canonicalHeightCm
        }
        return fromCanonical(
            heightCm = resolvedCanonical,
            system = system
        )
    }

    fun updateMetricInput(raw: String): HeightSettingsForm {
        return copy(
            heightEditedInCurrentSystem = true,
            metricInput = raw.filter { it.isDigit() }
        )
    }

    fun updateFeetInput(raw: String): HeightSettingsForm {
        return copy(
            heightEditedInCurrentSystem = true,
            feetInput = raw
        )
    }

    fun updateInchesInput(raw: String): HeightSettingsForm {
        return copy(
            heightEditedInCurrentSystem = true,
            inchesInput = raw
        )
    }

    fun liveErrorMessage(): String? {
        if (!heightEditedInCurrentSystem) return null
        return validationError(requireCompleteInput = false)
    }

    fun isSaveEnabled(): Boolean {
        return canonicalHeightForSave() != null
    }

    fun canonicalHeightForSave(): Int? {
        if (!heightEditedInCurrentSystem) {
            return canonicalHeightCm.takeIf { it in MeasurementConversions.MIN_HEIGHT_CM..MeasurementConversions.MAX_HEIGHT_CM }
        }
        return when (measurementSystem) {
            MeasurementSystem.METRIC -> parseMetricHeight(metricInput)
            MeasurementSystem.IMPERIAL -> MeasurementInput.parseCanonicalHeightCm(feetInput, inchesInput)
        }
    }

    fun saveErrorMessage(): String? {
        if (canonicalHeightForSave() != null) return null
        return when (measurementSystem) {
            MeasurementSystem.METRIC -> METRIC_SAVE_ERROR
            MeasurementSystem.IMPERIAL -> validationError(requireCompleteInput = true)
                ?: IMPERIAL_SAVE_ERROR
        }
    }

    private fun validationError(requireCompleteInput: Boolean): String? {
        return when (measurementSystem) {
            MeasurementSystem.METRIC -> metricValidationError(requireCompleteInput)
            MeasurementSystem.IMPERIAL -> imperialValidationError(requireCompleteInput)
        }
    }

    private fun metricValidationError(requireCompleteInput: Boolean): String? {
        if (metricInput.isEmpty()) {
            return if (requireCompleteInput) METRIC_SAVE_ERROR else null
        }
        return if (parseMetricHeight(metricInput) == null) METRIC_RANGE_ERROR else null
    }

    private fun imperialValidationError(requireCompleteInput: Boolean): String? {
        if (feetInput.isEmpty() && inchesInput.isEmpty()) {
            return if (requireCompleteInput) IMPERIAL_SAVE_ERROR else null
        }
        if (feetInput.isEmpty() || inchesInput.isEmpty()) {
            return if (requireCompleteInput) IMPERIAL_SAVE_ERROR else null
        }
        if (MeasurementInput.parseFeet(feetInput) == null || MeasurementInput.parseInches(inchesInput) == null) {
            return IMPERIAL_INVALID_ERROR
        }
        return if (MeasurementInput.parseCanonicalHeightCm(feetInput, inchesInput) == null) {
            IMPERIAL_RANGE_ERROR
        } else {
            null
        }
    }

    companion object {
        const val METRIC_RANGE_ERROR = "Height must be between 1 and 300 cm"
        const val METRIC_SAVE_ERROR = "Please enter a valid height (1-300 cm)"
        const val IMPERIAL_INVALID_ERROR = "Enter a valid height in feet and inches"
        const val IMPERIAL_RANGE_ERROR = "Converted height must be between 1 and 300 cm"
        const val IMPERIAL_SAVE_ERROR = "Please enter a valid height in feet and inches"

        fun fromCanonical(
            heightCm: Int,
            system: MeasurementSystem
        ): HeightSettingsForm {
            val imperial = MeasurementConversions.centimetresToFeetAndInches(heightCm)
            return HeightSettingsForm(
                measurementSystem = system,
                canonicalHeightCm = heightCm,
                heightEditedInCurrentSystem = false,
                metricInput = heightCm.toString(),
                feetInput = imperial?.feet?.toString().orEmpty(),
                inchesInput = imperial?.let {
                    MeasurementInput.formatDecimalForLocale(
                        value = it.inches,
                        fractionDigits = MeasurementConversions.DISPLAY_FRACTION_DIGITS
                    )
                }.orEmpty()
            )
        }

        fun parseMetricHeight(raw: String): Int? {
            val value = raw.toIntOrNull() ?: return null
            return value.takeIf { it in MeasurementConversions.MIN_HEIGHT_CM..MeasurementConversions.MAX_HEIGHT_CM }
        }
    }
}
