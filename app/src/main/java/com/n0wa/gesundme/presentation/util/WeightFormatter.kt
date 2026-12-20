package com.n0wa.gesundme.presentation.util

import com.n0wa.gesundme.domain.measurement.MeasurementConversions
import com.n0wa.gesundme.domain.measurement.MeasurementInput
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.domain.model.toMeasurementSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WeightFormatter {

    fun formatWeight(
        weightKg: Float,
        settings: UserSettings?,
        locale: Locale = Locale.getDefault()
    ): String {
        return formatWeight(weightKg, settings?.measurementSystem, locale)
    }

    fun formatWeight(
        weightKg: Float,
        unit: WeightUnit?,
        locale: Locale = Locale.getDefault()
    ): String {
        return formatWeight(weightKg, unit?.toMeasurementSystem(), locale)
    }

    fun formatWeight(
        weightKg: Float,
        system: MeasurementSystem?,
        locale: Locale = Locale.getDefault()
    ): String {
        val resolved = system ?: MeasurementSystem.METRIC
        val display = MeasurementConversions.kilogramsToDisplayWeight(weightKg.toDouble(), resolved)
            ?: weightKg.toDouble()
        return "${formatNumber(display, locale)} ${unitLabel(resolved)}"
    }

    fun formatWeightChange(
        changeKg: Float,
        settings: UserSettings?,
        locale: Locale = Locale.getDefault()
    ): String {
        return formatWeightChange(changeKg, settings?.measurementSystem, locale)
    }

    fun formatWeightChange(
        changeKg: Float,
        unit: WeightUnit?,
        locale: Locale = Locale.getDefault()
    ): String {
        return formatWeightChange(changeKg, unit?.toMeasurementSystem(), locale)
    }

    fun formatWeightChange(
        changeKg: Float,
        system: MeasurementSystem?,
        locale: Locale = Locale.getDefault()
    ): String {
        val resolved = system ?: MeasurementSystem.METRIC
        val display = MeasurementConversions.kilogramsDeltaToDisplay(changeKg.toDouble(), resolved)
            ?: changeKg.toDouble()
        val sign = if (display >= 0) "+" else ""
        return "$sign${formatNumber(display, locale)} ${unitLabel(resolved)}"
    }

    fun formatNumber(
        value: Double,
        locale: Locale = Locale.getDefault()
    ): String {
        return MeasurementInput.formatDecimalForLocale(
            value = value,
            fractionDigits = MeasurementConversions.DISPLAY_FRACTION_DIGITS,
            locale = locale
        ) ?: "0.0"
    }

    fun displayWeightValue(weightKg: Float, system: MeasurementSystem?): Float {
        return MeasurementConversions.kilogramsToDisplayWeightFloat(
            weightKg = weightKg,
            system = system ?: MeasurementSystem.METRIC
        )
    }

    fun unitLabel(system: MeasurementSystem?): String {
        return when (system ?: MeasurementSystem.METRIC) {
            MeasurementSystem.METRIC -> "kg"
            MeasurementSystem.IMPERIAL -> "lb"
        }
    }
}

object DateFormatter {

    fun formatDate(timestamp: Long): String {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy 'at' HH:mm", Locale.getDefault())
        return dateFormat.format(Date(timestamp))
    }

    fun formatDateShort(timestamp: Long): String {
        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        return dateFormat.format(Date(timestamp))
    }

    fun formatTime(timestamp: Long): String {
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        return timeFormat.format(Date(timestamp))
    }
}
