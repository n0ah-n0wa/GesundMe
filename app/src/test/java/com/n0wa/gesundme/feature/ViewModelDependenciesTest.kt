package com.n0wa.gesundme.feature

import com.n0wa.gesundme.core.notification.ReminderGateway
import com.n0wa.gesundme.core.time.DateTimeRangeCalculator
import com.n0wa.gesundme.domain.repository.BackupExportRepository
import com.n0wa.gesundme.domain.repository.BackupImportRepository
import com.n0wa.gesundme.domain.repository.BackupPreviewRepository
import com.n0wa.gesundme.domain.repository.CsvImportRepository
import com.n0wa.gesundme.domain.repository.CsvPreviewRepository
import com.n0wa.gesundme.domain.usecase.AddWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.domain.usecase.UpdateUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.UpdateWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.ValidateWeightEntryUseCase
import com.n0wa.gesundme.feature.entries.WeightEntriesListViewModel
import com.n0wa.gesundme.feature.home.HomeViewModel
import com.n0wa.gesundme.feature.settings.SettingsViewModel
import com.n0wa.gesundme.feature.statistics.StatisticsViewModel
import com.n0wa.gesundme.feature.weightentry.AddEditWeightViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ViewModelDependenciesTest {

    @Test
    fun `main view model depends only on settings and period queries`() {
        assertEquals(
            listOf(
                GetUserSettingsUseCase::class.java,
                GetWeightsForPeriodUseCase::class.java,
            ),
            constructorTypes(HomeViewModel::class.java),
        )
    }

    @Test
    fun `statistics view model depends only on statistics queries and range calculation`() {
        assertEquals(
            listOf(
                GetWeightsForPeriodUseCase::class.java,
                GetUserSettingsUseCase::class.java,
                CalculateStatisticsUseCase::class.java,
                DateTimeRangeCalculator::class.java,
            ),
            constructorTypes(StatisticsViewModel::class.java),
        )
    }

    @Test
    fun `add edit view model depends only on entry write validation and lookup use cases`() {
        assertEquals(
            listOf(
                GetUserSettingsUseCase::class.java,
                GetWeightsForPeriodUseCase::class.java,
                ValidateWeightEntryUseCase::class.java,
                AddWeightEntryUseCase::class.java,
                UpdateWeightEntryUseCase::class.java,
            ),
            constructorTypes(AddEditWeightViewModel::class.java),
        )
    }

    @Test
    fun `entries list view model depends only on list settings and delete use cases`() {
        assertEquals(
            listOf(
                GetWeightsForPeriodUseCase::class.java,
                GetUserSettingsUseCase::class.java,
                DeleteWeightEntryUseCase::class.java,
            ),
            constructorTypes(WeightEntriesListViewModel::class.java),
        )
    }

    @Test
    fun `settings view model depends only on settings use cases reminder gateway and backup export`() {
        assertEquals(
            listOf(
                GetUserSettingsUseCase::class.java,
                UpdateUserSettingsUseCase::class.java,
                ReminderGateway::class.java,
                BackupExportRepository::class.java,
                BackupPreviewRepository::class.java,
                BackupImportRepository::class.java,
                CsvPreviewRepository::class.java,
                CsvImportRepository::class.java,
            ),
            constructorTypes(SettingsViewModel::class.java),
        )
    }

    @Test
    fun `no view model constructor accepts the broad UseCases container`() {
        val viewModels = listOf(
            HomeViewModel::class.java,
            StatisticsViewModel::class.java,
            AddEditWeightViewModel::class.java,
            WeightEntriesListViewModel::class.java,
            SettingsViewModel::class.java,
        )
        viewModels.forEach { viewModel ->
            assertFalse(
                constructorTypes(viewModel).any { it.simpleName == "UseCases" },
            )
        }
    }

    private fun constructorTypes(type: Class<*>): List<Class<*>> = type.declaredConstructors
        .maxBy { it.parameterCount }
        .parameterTypes
        .toList()
}
