package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import javax.inject.Inject

class AddWeightEntryUseCase @Inject constructor(private val repository: WeightRepository) {
    suspend operator fun invoke(entry: WeightEntry) {
        repository.add(entry)
    }
}
