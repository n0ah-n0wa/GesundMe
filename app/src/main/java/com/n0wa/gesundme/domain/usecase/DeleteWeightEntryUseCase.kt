package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.repository.WeightRepository
import javax.inject.Inject

class DeleteWeightEntryUseCase @Inject constructor(private val repository: WeightRepository) {
    suspend operator fun invoke(id: Long) {
        repository.delete(id)
    }
}
