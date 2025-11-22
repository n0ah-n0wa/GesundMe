package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository

class UpdateWeightEntryUseCase(
    private val repository: WeightRepository
) {
    suspend operator fun invoke(entry: WeightEntry) {
        repository.update(entry)
    }
}

