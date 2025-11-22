package com.n0wa.gesundme.presentation.util

import com.n0wa.gesundme.domain.model.WeightUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WeightFormatter {
    
    fun formatWeight(weightKg: Float, unit: WeightUnit?): String {
        val weight = when (unit) {
            WeightUnit.LBS -> weightKg * 2.20462f
            WeightUnit.KG, null -> weightKg
        }
        return String.format(Locale.getDefault(), "%.1f %s", weight, unit?.name ?: "KG")
    }

    fun formatWeightChange(changeKg: Float, unit: WeightUnit?): String {
        val change = when (unit) {
            WeightUnit.LBS -> changeKg * 2.20462f
            WeightUnit.KG, null -> changeKg
        }
        val sign = if (change >= 0) "+" else ""
        return String.format(Locale.getDefault(), "%s%.1f %s", sign, change, unit?.name ?: "KG")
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

