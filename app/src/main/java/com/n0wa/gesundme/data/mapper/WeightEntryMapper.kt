package com.n0wa.gesundme.data.mapper

import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.domain.model.WeightEntry

fun WeightEntry.toEntity(): WeightEntryEntity {
    return WeightEntryEntity(
        id = id,
        timestamp = timestamp,
        weightKg = weightKg
    )
}

fun WeightEntryEntity.toDomain(): WeightEntry {
    return WeightEntry(
        id = id,
        timestamp = timestamp,
        weightKg = weightKg
    )
}

