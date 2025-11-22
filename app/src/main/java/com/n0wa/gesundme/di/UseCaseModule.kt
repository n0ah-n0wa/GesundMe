package com.n0wa.gesundme.di

import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

data class UseCases(
    val addWeightEntry: AddWeightEntryUseCase,
    val updateWeightEntry: UpdateWeightEntryUseCase,
    val deleteWeightEntry: DeleteWeightEntryUseCase,
    val getWeightsForPeriod: GetWeightsForPeriodUseCase,
    val calculateStatistics: CalculateStatisticsUseCase,
    val getUserSettings: GetUserSettingsUseCase,
    val updateUserSettings: UpdateUserSettingsUseCase,
    val validateWeightEntry: ValidateWeightEntryUseCase
)

@Module
@InstallIn(SingletonComponent::class)
object UseCaseModule {

    @Provides
    @Singleton
    fun provideUseCases(
        weightRepository: WeightRepository,
        settingsRepository: SettingsRepository
    ): UseCases {
        return UseCases(
            addWeightEntry = AddWeightEntryUseCase(weightRepository),
            updateWeightEntry = UpdateWeightEntryUseCase(weightRepository),
            deleteWeightEntry = DeleteWeightEntryUseCase(weightRepository),
            getWeightsForPeriod = GetWeightsForPeriodUseCase(weightRepository),
            calculateStatistics = CalculateStatisticsUseCase(),
            getUserSettings = GetUserSettingsUseCase(settingsRepository),
            updateUserSettings = UpdateUserSettingsUseCase(settingsRepository),
            validateWeightEntry = ValidateWeightEntryUseCase()
        )
    }
}

