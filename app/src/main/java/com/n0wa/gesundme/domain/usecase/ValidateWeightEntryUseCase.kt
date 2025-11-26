package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry

sealed class ValidationResult {
    data object Valid : ValidationResult()
    data class Invalid(val message: String) : ValidationResult()
}

class ValidateWeightEntryUseCase {
    operator fun invoke(
        weight: String,
        dateMillis: Long,
        timeMillis: Long
    ): ValidationResult {
        // Validate weight (normalize comma to period for decimal separator)
        val normalizedWeight = weight.replace(',', '.')
        val weightValue = normalizedWeight.toFloatOrNull()
        if (weightValue == null || weightValue <= 0) {
            return ValidationResult.Invalid("Weight must be greater than 0")
        }

        // Combine date and time
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = dateMillis
            val timeCalendar = java.util.Calendar.getInstance().apply {
                timeInMillis = timeMillis
            }
            set(java.util.Calendar.HOUR_OF_DAY, timeCalendar.get(java.util.Calendar.HOUR_OF_DAY))
            set(java.util.Calendar.MINUTE, timeCalendar.get(java.util.Calendar.MINUTE))
            set(java.util.Calendar.SECOND, timeCalendar.get(java.util.Calendar.SECOND))
            set(java.util.Calendar.MILLISECOND, 0)
        }
        
        val timestamp = calendar.timeInMillis
        
        // Validate timestamp is not in the future
        if (timestamp > System.currentTimeMillis()) {
            return ValidationResult.Invalid("Date and time cannot be in the future")
        }

        return ValidationResult.Valid
    }

    fun combineDateTime(dateMillis: Long, timeMillis: Long): Long {
        val calendar = java.util.Calendar.getInstance().apply {
            timeInMillis = dateMillis
            val timeCalendar = java.util.Calendar.getInstance().apply {
                timeInMillis = timeMillis
            }
            set(java.util.Calendar.HOUR_OF_DAY, timeCalendar.get(java.util.Calendar.HOUR_OF_DAY))
            set(java.util.Calendar.MINUTE, timeCalendar.get(java.util.Calendar.MINUTE))
            set(java.util.Calendar.SECOND, timeCalendar.get(java.util.Calendar.SECOND))
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    fun parseWeight(weight: String): Float? {
        // Normalize comma to period for decimal separator (supports both formats)
        val normalizedWeight = weight.replace(',', '.')
        return normalizedWeight.toFloatOrNull()?.takeIf { it > 0 }
    }
}

