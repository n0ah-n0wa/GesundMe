package com.n0wa.gesundme.domain.model

data class WeightEntry(
    val id: Long,
    val timestamp: Long,   // Unix epoch millis
    val weightKg: Float    // stored in kg internally
)

