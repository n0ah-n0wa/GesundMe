# Package map

GesundMe is one Gradle module, `:app`. The packages below are source boundaries inside `com.n0wa.gesundme`, not separate modules.

## Dependency rules

- `domain` must stay free of Android framework imports. Current `domain` sources have no `android.*` imports.
- `feature` presentation may depend on `domain` and on `core` presentation utilities such as theme, formatting, and shared cards.
- `data` implements `domain` repository contracts.
- Object construction and interface binding belong in `di`.
- `core/notification` and `core/time` may call Android or `java.time` APIs and domain contracts. Reminder eligibility, range math, and statistics formulas do not belong in Composables.
- `navigation` may depend on feature screens. Feature packages should not own the app-wide scaffold.

## `app`

| File | Responsibility |
|---|---|
| [`GesundMeApplication.kt`](../../app/src/main/java/com/n0wa/gesundme/app/GesundMeApplication.kt) | Hilt application class |
| [`MainActivity.kt`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt) | Theme, privacy gate, root scaffold, reminder reconcile on resume |

## `navigation`

| File | Responsibility |
|---|---|
| [`Screen.kt`](../../app/src/main/java/com/n0wa/gesundme/navigation/Screen.kt) | Route strings and add/edit route builder |
| [`NavGraph.kt`](../../app/src/main/java/com/n0wa/gesundme/navigation/NavGraph.kt) | NavHost destinations and refresh flag after save |
| [`AppRootScaffold.kt`](../../app/src/main/java/com/n0wa/gesundme/navigation/AppRootScaffold.kt) | Single owner of system and bottom-bar insets |

Tests: [`NavigationInsetsComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/navigation/NavigationInsetsComposeTest.kt)

## `feature/home`

| File | Responsibility |
|---|---|
| [`HomeScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/home/HomeScreen.kt) | Last weight, recent entries, add and view-all actions |
| [`HomeViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/home/HomeViewModel.kt) | Loads settings and all entries through use cases |
| [`HomeUiState.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/home/HomeUiState.kt) | Home screen state |

## `feature/weightentry`

| File | Responsibility |
|---|---|
| [`AddEditWeightScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightScreen.kt) | Add/edit form; navigates back only after `Saved` |
| [`AddEditWeightViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt) | Validation, kilogram conversion, create or update |
| [`component/DatePickerDialog.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/component/DatePickerDialog.kt) | Simultaneous day, month, and year wheels |
| [`component/DateWheelSelection.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/component/DateWheelSelection.kt) | Day clamping and future-date coercion |
| [`component/TimeInputField.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/component/TimeInputField.kt) | Manual `HH:mm` input |

Tests: [`AddEditWeightViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt), [`DatePickerDialogComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/component/DatePickerDialogComposeTest.kt), [`DateWheelSelectionTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/component/DateWheelSelectionTest.kt)

## `feature/entries`

| File | Responsibility |
|---|---|
| [`WeightEntriesListScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/entries/WeightEntriesListScreen.kt) | Full history, edit navigation, delete confirmation |
| [`WeightEntriesListViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/entries/WeightEntriesListViewModel.kt) | Loads entries and deletes by id |

## `feature/statistics`

| File | Responsibility |
|---|---|
| [`StatisticsScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsScreen.kt) | Period chips, metrics, chart host |
| [`StatisticsViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt) | Range selection, current and previous queries, statistics state |
| [`CustomDateRangeDialog.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/CustomDateRangeDialog.kt) | Custom inclusive date range |
| [`component/WeightChart.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt) | Chart rendering and tooltip selection |
| [`component/chart/ChartTimeCoordinates.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinates.kt) | Elapsed-day X coordinates |
| [`component/chart/ChartYAxisScale.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScale.kt) | Data-focused Y axis |

Tests: [`StatisticsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt), [`StatisticsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsScreenComposeTest.kt), [`WeightChartComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt)

## `feature/settings`

| File | Responsibility |
|---|---|
| [`SettingsScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsScreen.kt) | Units, height, reminders, privacy controls, Data & Backup pickers |
| [`SettingsViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt) | Saves settings, schedules or cancels reminders, and drives backup/CSV UI state |
| [`SettingsUiState.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsUiState.kt) | Settings form state |

Tests: [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt), [`SettingsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsScreenComposeTest.kt), [`SettingsDataBackupSectionComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsDataBackupSectionComposeTest.kt)

## `core/design`

| File | Responsibility |
|---|---|
| [`theme/Theme.kt`](../../app/src/main/java/com/n0wa/gesundme/core/design/theme/Theme.kt) | Light and dark brand theme; dynamic color off by default |
| [`theme/Tokens.kt`](../../app/src/main/java/com/n0wa/gesundme/core/design/theme/Tokens.kt) | Spacing, elevation, shapes, theme defaults |
| [`format/WeightFormatter.kt`](../../app/src/main/java/com/n0wa/gesundme/core/design/format/WeightFormatter.kt) | Display conversion from canonical kilograms |
| [`component/BottomNavigationBar.kt`](../../app/src/main/java/com/n0wa/gesundme/core/design/component/BottomNavigationBar.kt) | Home, Statistics, Settings tabs |

Tests: [`GesundMeThemeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/design/theme/GesundMeThemeTest.kt), [`WeightFormatterTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/design/format/WeightFormatterTest.kt)

## `core/notification`

| File | Responsibility |
|---|---|
| [`ReminderScheduler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt) | Inexact 15-minute `AlarmManager.setWindow` scheduling |
| [`WeightReminderReceiver.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt) | Receives the reminder alarm |
| [`ReminderDeliveryHandler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandler.kt) | Local-day measurement check, duplicate guard, next schedule |
| [`ReminderRescheduleReceiver.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt) | Reschedule after boot, time, timezone, date, or package change |
| [`ReminderReconciler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderReconciler.kt) | Rebuilds or cancels the pending alarm from settings |
| [`NotificationHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/NotificationHelper.kt) | Notification channel and posting |

Tests: [`ReminderSchedulerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt), [`ReminderDeliveryHandlerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt), [`ReminderReconcilerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt)

## `core/time`

| File | Responsibility |
|---|---|
| [`ClockProvider.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/ClockProvider.kt) | Injectable instant and zone |
| [`DateTimeRangeCalculator.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt) | Predefined and custom half-open ranges |
| [`TimeRange.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt) | Half-open instant range |
| [`ReminderOccurrenceCalculator.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt) | Next local reminder time |

Tests: [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt), [`TimeRangeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt), [`ReminderOccurrenceCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt)

## `core/security`

| File | Responsibility |
|---|---|
| [`BiometricAuthHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/security/BiometricAuthHelper.kt) | Biometric or device-credential prompt |

## `domain`

| File | Responsibility |
|---|---|
| [`model/WeightEntry.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/model/WeightEntry.kt) | Canonical weight entry |
| [`model/UserSettings.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/model/UserSettings.kt) | Settings model, including measurement system and legacy weight unit |
| [`repository/WeightRepository.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/repository/WeightRepository.kt) | Weight persistence contract |
| [`repository/SettingsRepository.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/repository/SettingsRepository.kt) | Settings persistence contract |
| [`usecase/CalculateStatisticsUseCase.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCase.kt) | Min, max, average, BMI, period change, total change |
| [`usecase/ValidateWeightEntryUseCase.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/usecase/ValidateWeightEntryUseCase.kt) | Positive weight and non-future timestamp checks |
| [`measurement/MeasurementConversions.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/measurement/MeasurementConversions.kt) | Canonical conversion constants and helpers |
| [`backup/`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/) | CSV parsing, Merge/Replace policy, and duplicate identity |

Tests: [`CalculateStatisticsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt), [`ValidateWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/ValidateWeightEntryUseCaseTest.kt), [`MeasurementConversionsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementConversionsTest.kt), [`CsvValueParserTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/backup/CsvValueParserTest.kt)

## `data`

| File | Responsibility |
|---|---|
| [`local/db/GesundMeDatabase.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt) | Room database, version 1, schema export |
| [`local/dao/WeightEntryDao.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt) | CRUD and half-open period queries |
| [`local/entity/WeightEntryEntity.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/entity/WeightEntryEntity.kt) | `weight_entries` table |
| [`datastore/UserPreferencesDataStore.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt) | Preferences DataStore access |
| [`datastore/UserPreferencesMapper.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt) | Settings read/write and legacy unit migration |
| [`repository/WeightRepositoryImpl.kt`](../../app/src/main/java/com/n0wa/gesundme/data/repository/WeightRepositoryImpl.kt) | Room-backed weight repository |
| [`repository/SettingsRepositoryImpl.kt`](../../app/src/main/java/com/n0wa/gesundme/data/repository/SettingsRepositoryImpl.kt) | DataStore-backed settings repository |
| [`backup/`](../../app/src/main/java/com/n0wa/gesundme/data/backup/) | JSON codec, SAF document I/O, export, restore, CSV import, and the Room import adapter |

Tests: [`RoomPersistenceAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/RoomPersistenceAuditTest.kt), [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt), [`UserPreferencesMapperTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt), [`BackupImportRepositoryTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupImportRepositoryTest.kt)

## `di`

| File | Responsibility |
|---|---|
| [`DatabaseModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt) | Room database and DAO |
| [`RepositoryModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/RepositoryModule.kt) | Repository bindings and reminder collaborators |
| [`BackupModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/BackupModule.kt) | Backup, restore, and CSV import bindings |
| [`TimeModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/TimeModule.kt) | `ClockProvider` |

Tests: [`ViewModelDependenciesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt)
