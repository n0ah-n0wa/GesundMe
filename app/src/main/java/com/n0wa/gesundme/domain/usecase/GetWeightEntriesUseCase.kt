package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.flow.Flow

class GetWeightsForPeriodUseCase(
    private val repository: WeightRepository
) {
    operator fun invoke(start: Long, end: Long): Flow<List<WeightEntry>> {
        return repository.getByPeriod(start, end)
    }
}

