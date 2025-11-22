package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.repository.WeightRepository

class DeleteWeightEntryUseCase(
    private val repository: WeightRepository
) {
    suspend operator fun invoke(id: Long) {
        repository.delete(id)
    }
}

