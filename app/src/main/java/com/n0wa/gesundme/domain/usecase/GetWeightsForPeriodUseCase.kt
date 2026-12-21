package com.n0wa.gesundme.domain.usecase

import com.n0wa.gesundme.domain.model.WeightEntry
import com.n0wa.gesundme.domain.repository.WeightRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetWeightsForPeriodUseCase @Inject constructor(private val repository: WeightRepository) {
    operator fun invoke(start: Long, end: Long): Flow<List<WeightEntry>> = repository.getByPeriod(start, end)
}
