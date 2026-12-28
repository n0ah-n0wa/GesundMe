package com.n0wa.gesundme.data.backup

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.n0wa.gesundme.core.time.DateTimeRangeCalculator
import com.n0wa.gesundme.data.local.db.GesundMeDatabase
import com.n0wa.gesundme.data.local.entity.WeightEntryEntity
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.backup.CsvColumnSelection
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvValueParser
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.backup.ImportPolicy
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.usecase.CalculateStatisticsUseCase
import com.n0wa.gesundme.domain.usecase.DeleteWeightEntryUseCase
import com.n0wa.gesundme.domain.usecase.GetUserSettingsUseCase
import com.n0wa.gesundme.domain.usecase.GetWeightsForPeriodUseCase
import com.n0wa.gesundme.feature.entries.WeightEntriesListViewModel
import com.n0wa.gesundme.feature.home.HomeViewModel
import com.n0wa.gesundme.feature.statistics.StatisticsViewModel
import com.n0wa.gesundme.testing.FakeReminderGateway
import com.n0wa.gesundme.testing.FakeSettingsRepository
import com.n0wa.gesundme.testing.FixedClockProvider
import com.n0wa.gesundme.testing.MainDispatcherRule
import com.n0wa.gesundme.testing.TestData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportScreensRefreshIntegrationTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private lateinit var database: GesundMeDatabase
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, GesundMeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    @Test
    fun `json merge updates home entries and statistics without recreating screens`() = runTest {
        seedExistingHistory()
        val screens = createScreens()
        awaitScreens(screens, expectedCount = 1, expectedMaxKg = 70.0f)
        val file = writeFixture("valid-full.json")

        backupImport().importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            restoreSettings = false,
        )

        awaitScreens(screens, expectedCount = 3, expectedMaxKg = 84.6f, mustContainKg = listOf(70.0f, 84.4f, 84.6f))
        assertEquals(84.4f, screens.home.uiState.value.lastWeightEntry?.weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `json replace updates home entries and statistics without recreating screens`() = runTest {
        seedExistingHistory()
        val screens = createScreens()
        awaitScreens(screens, expectedCount = 1, expectedMaxKg = 70.0f)
        val file = writeFixture("valid-full.json")

        backupImport().importBackup(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            restoreSettings = false,
        )

        awaitScreens(screens, expectedCount = 2, expectedMaxKg = 84.6f, mustContainKg = listOf(84.4f, 84.6f))
        assertTrue(screens.home.uiState.value.recentEntries.none { it.weightKg == 70.0f })
        assertTrue(screens.entries.uiState.value.entries.none { it.weightKg == 70.0f })
        assertTrue(screens.statistics.uiState.value.entries.none { it.weightKg == 70.0f })
        assertTrue(file.delete())
    }

    @Test
    fun `csv merge updates home entries and statistics without recreating screens`() = runTest {
        seedExistingHistory()
        val screens = createScreens()
        awaitScreens(screens, expectedCount = 1, expectedMaxKg = 70.0f)
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")

        csvImport().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Merge,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        )

        awaitScreens(screens, expectedCount = 3, expectedMaxKg = 84.6f, mustContainKg = listOf(70.0f, 83.9f, 84.6f))
        assertEquals(83.9f, screens.home.uiState.value.lastWeightEntry?.weightKg)
        assertTrue(file.delete())
    }

    @Test
    fun `csv replace updates home entries and statistics without recreating screens`() = runTest {
        seedExistingHistory()
        val screens = createScreens()
        awaitScreens(screens, expectedCount = 1, expectedMaxKg = 70.0f)
        val file = writeCsv("date,weight\n2024-01-15,84.6\n2024-01-16,83.9\n")

        csvImport().importCsv(
            sourceUri = Uri.fromFile(file).toString(),
            mode = ImportMode.Replace,
            columnSelection = CsvColumnSelection(defaultUnit = CsvWeightUnit.KG),
        )

        awaitScreens(screens, expectedCount = 2, expectedMaxKg = 84.6f, mustContainKg = listOf(83.9f, 84.6f))
        assertTrue(screens.entries.uiState.value.entries.none { it.weightKg == 70.0f })
        assertTrue(file.delete())
    }

    @Test
    fun `repeating a json merge does not duplicate history on live screens`() = runTest {
        val screens = createScreens()
        awaitScreens(screens, expectedCount = 0, expectedMaxKg = null)
        val file = writeFixture("valid-full.json")
        val sourceUri = Uri.fromFile(file).toString()

        backupImport().importBackup(sourceUri, ImportMode.Merge, restoreSettings = false)
        awaitScreens(screens, expectedCount = 2, expectedMaxKg = 84.6f)
        backupImport().importBackup(sourceUri, ImportMode.Merge, restoreSettings = false)

        awaitScreens(screens, expectedCount = 2, expectedMaxKg = 84.6f, mustContainKg = listOf(84.4f, 84.6f))
        assertTrue(file.delete())
    }

    private suspend fun seedExistingHistory() {
        database.weightDao().insert(
            WeightEntryEntity(id = 3L, timestamp = 1_704_000_000_000L, weightKg = 70.0f),
        )
    }

    private fun createScreens(): LiveScreens {
        val weightRepository = WeightRepositoryImpl(database.weightDao())
        val settingsRepository = FakeSettingsRepository(TestData.userSettings())
        val getWeights = GetWeightsForPeriodUseCase(weightRepository)
        val getSettings = GetUserSettingsUseCase(settingsRepository)
        val clock = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)
        val home = HomeViewModel(getSettings, getWeights)
        val entries = WeightEntriesListViewModel(getWeights, getSettings, DeleteWeightEntryUseCase(weightRepository))
        val statistics = StatisticsViewModel(
            getWeightsForPeriod = getWeights,
            getUserSettings = getSettings,
            calculateStatistics = CalculateStatisticsUseCase(),
            rangeCalculator = DateTimeRangeCalculator(clock),
        )
        viewModelStore.put("home", home)
        viewModelStore.put("entries", entries)
        viewModelStore.put("statistics", statistics)
        statistics.selectPeriod(TimePeriod.MAX)
        return LiveScreens(home, entries, statistics)
    }

    private suspend fun awaitScreens(
        screens: LiveScreens,
        expectedCount: Int,
        expectedMaxKg: Float?,
        mustContainKg: List<Float> = emptyList(),
    ) {
        val home = awaitState(screens.home.uiState) { state ->
            !state.isLoading && state.recentEntries.size == expectedCount
        }
        val entries = awaitState(screens.entries.uiState) { state ->
            !state.isLoading && state.entries.size == expectedCount
        }
        val statistics = awaitState(screens.statistics.uiState) { state ->
            !state.isLoading && state.selectedPeriod == TimePeriod.MAX && state.entries.size == expectedCount
        }
        assertEquals(expectedMaxKg, statistics.statistics?.maxWeight)
        mustContainKg.forEach { weight ->
            assertTrue(home.recentEntries.any { it.weightKg == weight })
            assertTrue(entries.entries.any { it.weightKg == weight })
            assertTrue(statistics.entries.any { it.weightKg == weight })
        }
    }

    private suspend fun <T> awaitState(flow: Flow<T>, predicate: (T) -> Boolean): T = flow.first(predicate)

    private fun backupImport(): BackupImportRepositoryImpl = BackupImportRepositoryImpl(
        documents = ContentResolverBackupDocuments(context.contentResolver),
        codec = BackupJsonCodec(),
        validator = BackupValidator(
            nowEpochMillis = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)::epochMillis,
        ),
        importAdapter = WeightHistoryImportAdapter(database, database.weightDao(), ImportPolicy()),
        settingsRestoreCoordinator = SettingsRestoreCoordinator(
            FakeSettingsRepository(TestData.userSettings()),
            FakeReminderGateway(),
        ),
    )

    private fun csvImport(): CsvImportRepositoryImpl {
        val clock = FixedClockProvider(Instant.parse("2026-06-15T12:00:00Z"), ZoneOffset.UTC)
        return CsvImportRepositoryImpl(
            documents = ContentResolverBackupDocuments(context.contentResolver),
            previewBuilder = CsvPreviewBuilder(
                valueParser = CsvValueParser(nowEpochMillis = clock::epochMillis, zoneId = clock::zoneId),
            ),
            importAdapter = WeightHistoryImportAdapter(database, database.weightDao(), ImportPolicy()),
        )
    }

    private fun writeFixture(name: String): File {
        val file = File(context.cacheDir, name)
        file.writeText(projectFixture(name).readText())
        return file
    }

    private fun writeCsv(contents: String): File {
        val file = File(context.cacheDir, "refresh-import.csv")
        file.writeText(contents)
        return file
    }

    private fun projectFixture(name: String): File {
        val candidates = listOf(
            File("docs/backup/fixtures/$name"),
            File("../docs/backup/fixtures/$name"),
        )
        return candidates.first { it.isFile }
    }

    private data class LiveScreens(val home: HomeViewModel, val entries: WeightEntriesListViewModel, val statistics: StatisticsViewModel)
}
