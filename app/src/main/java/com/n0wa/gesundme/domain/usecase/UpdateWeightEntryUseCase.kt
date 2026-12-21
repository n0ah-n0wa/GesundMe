package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import javax.inject.Inject

class UpdateWeightEntryUseCase @Inject constructor(private val repository: WeightRepository) {
    suspend operator fun invoke(entry: WeightEntry) {
        repository.update(entry)
    }
}
