# Testing and CI

This document separates the kinds of verification GesundMe actually has. A passing unit test is not emulator evidence. An emulator pass is not physical-device evidence. A GitHub Actions success is not Play acceptance.

Related notes: [setup and workflow](../development/setup-and-workflow.md), [historical QA report](../refactoring/FINAL_QA_REPORT.md), [CI workflow](../../.github/workflows/ci.yml).

There is no JaCoCo plugin, coverage report task, or coverage threshold in this repository. This document does not state a coverage percentage.

## Verification layers

| Layer | Where it lives | How it runs | What it can prove |
|---|---|---|---|
| Local JVM unit tests | `app/src/test` | `testDebugUnitTest` | Domain rules, ViewModels, mappers, and file audits on the host JVM |
| Robolectric Compose/UI and Android-backed tests | `app/src/test` | `testDebugUnitTest` | Compose semantics, Room, and selected Android APIs without a device |
| Instrumentation tests | `app/src/androidTest` | `connectedDebugAndroidTest` | On-device or emulator execution of the sample context test |
| Manual emulator scenarios | [`FINAL_QA_REPORT.md`](../refactoring/FINAL_QA_REPORT.md) | Human pass on an API 37 emulator, recorded 21 December 2026 | The listed UI flows on that emulator at that time |
| Physical-device testing | Not recorded | Not performed in the QA record | Nothing in the current evidence set |
| GitHub Actions CI | [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml) | Pull requests and pushes to `main` | Formatting, unit tests, lint, and debug/release assembly on Ubuntu |

`app/build.gradle.kts` sets `unitTests.isIncludeAndroidResources = true`, which lets Robolectric load Android resources during `testDebugUnitTest`.

## Test doubles and deterministic time

Unit tests avoid the production database and Android alarm stack where a fake is enough.

| Double | Role |
|---|---|
| [`FakeWeightRepository`](../../app/src/test/java/com/n0wa/gesundme/testing/FakeWeightRepository.kt) | In-memory weight store. Keeps kilograms and epoch millis unchanged. Can delay or fail persistence. |
| [`FakeSettingsRepository`](../../app/src/test/java/com/n0wa/gesundme/testing/FakeSettingsRepository.kt) | In-memory settings. Height stays in centimetres. |
| [`FakeReminderGateway`](../../app/src/test/java/com/n0wa/gesundme/testing/FakeReminderGateway.kt) | Records schedule and cancel calls and a permission flag. |
| [`DelayedWeightRepository`](../../app/src/test/java/com/n0wa/gesundme/testing/DelayedWeightRepository.kt) | Delays period queries so stale statistics loads can be cancelled. |
| [`InMemoryLastNotifiedLocalDateStore`](../../app/src/test/java/com/n0wa/gesundme/core/notification/InMemoryLastNotifiedLocalDateStore.kt) | In-memory last-notified date for reminder delivery tests. |
| [`FixedClockProvider`](../../app/src/test/java/com/n0wa/gesundme/testing/FixedClockProvider.kt) | Supplies a fixed `Instant` and `ZoneId` so range and reminder tests do not depend on the wall clock. |
| [`MainDispatcherRule`](../../app/src/test/java/com/n0wa/gesundme/testing/MainDispatcherRule.kt) | Replaces `Dispatchers.Main` for ViewModel tests. |
| [`TestData`](../../app/src/test/java/com/n0wa/gesundme/testing/TestData.kt) and [`TestTime`](../../app/src/test/java/com/n0wa/gesundme/testing/TestTime.kt) | Shared entries, settings, and timestamps. |

Mockito-Kotlin is used where a use case needs a mocked repository, for example [`AddWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/AddWeightEntryUseCaseTest.kt). Turbine is used for Flow assertions, for example [`FakeWeightRepositoryTest.kt`](../../app/src/test/java/com/n0wa/gesundme/testing/FakeWeightRepositoryTest.kt).

## Inventory by concern

### Canonical storage and measurements

- [`CanonicalStorageCharacterizationTest.kt`](../../app/src/test/java/com/n0wa/gesundme/characterization/CanonicalStorageCharacterizationTest.kt)
- [`MeasurementConversionsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementConversionsTest.kt)
- [`MeasurementInputTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementInputTest.kt)
- [`HeightSettingsFormTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/HeightSettingsFormTest.kt)
- [`WeightFormatterTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/design/format/WeightFormatterTest.kt)

### Weight entries

- [`ValidateWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/ValidateWeightEntryUseCaseTest.kt)
- [`AddWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/AddWeightEntryUseCaseTest.kt)
- [`UpdateWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/UpdateWeightEntryUseCaseTest.kt)
- [`DeleteWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/DeleteWeightEntryUseCaseTest.kt)
- [`AddEditWeightViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt)
- [`DateWheelSelectionTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/component/DateWheelSelectionTest.kt)
- [`DatePickerDialogComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/component/DatePickerDialogComposeTest.kt)
- [`AddEditWeightDateCardComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightDateCardComposeTest.kt)

### Time, statistics, and charts

- [`TimeRangeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt)
- [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt)
- [`CalculateStatisticsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt)
- [`GetWeightsForPeriodUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/GetWeightsForPeriodUseCaseTest.kt)
- [`StatisticsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt)
- [`CustomRangeDatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/CustomRangeDatesTest.kt)
- [`StatisticsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsScreenComposeTest.kt)
- [`ChartTimeCoordinatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinatesTest.kt)
- [`ChartXAxisLabelsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabelsTest.kt)
- [`ChartYAxisScaleTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt)
- [`ChartSelectionTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelectionTest.kt)
- [`WeightChartComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt)

### Settings, reminders, and persistence

- [`GetUserSettingsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/GetUserSettingsUseCaseTest.kt)
- [`UpdateUserSettingsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/UpdateUserSettingsUseCaseTest.kt)
- [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
- [`SettingsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsScreenComposeTest.kt)
- [`UserPreferencesMapperTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt)
- [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt)
- [`WeightRepositoryImplTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/repository/WeightRepositoryImplTest.kt)
- [`RoomPersistenceAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/RoomPersistenceAuditTest.kt)
- [`ReminderOccurrenceCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt)
- [`ReminderSchedulerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt)
- [`ReminderDeliveryHandlerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt)
- [`ReminderReconcilerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt)

### Backup, restore, and CSV import

- [`BackupJsonSchemaContractTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupJsonSchemaContractTest.kt)
- [`BackupJsonCodecTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupJsonCodecTest.kt)
- [`BackupValidatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupValidatorTest.kt)
- [`BackupExportCoordinatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupExportCoordinatorTest.kt)
- [`BackupImportRepositoryTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupImportRepositoryTest.kt)
- [`SettingsRestoreCoordinatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/SettingsRestoreCoordinatorTest.kt)
- [`CsvRecordParserTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/backup/CsvRecordParserTest.kt)
- [`CsvColumnMappingTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/backup/CsvColumnMappingTest.kt)
- [`CsvValueParserTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/backup/CsvValueParserTest.kt)
- [`CsvPreviewBuilderTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/backup/CsvPreviewBuilderTest.kt)
- [`CsvImportRepositoryTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/CsvImportRepositoryTest.kt)
- [`ImportScreensRefreshIntegrationTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/ImportScreensRefreshIntegrationTest.kt)
- [`CrossFeatureImportIntegrationTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/CrossFeatureImportIntegrationTest.kt)
- [`SettingsDataBackupSectionComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsDataBackupSectionComposeTest.kt)

### UI shell, audits, and samples

- [`NavigationInsetsComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/navigation/NavigationInsetsComposeTest.kt)
- [`DesignSystemScreensComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/design/DesignSystemScreensComposeTest.kt)
- [`GesundMeThemeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/design/theme/GesundMeThemeTest.kt)
- [`ViewModelDependenciesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt)
- [`BackupRulesAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/BackupRulesAuditTest.kt)
- [`CiWorkflowAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/CiWorkflowAuditTest.kt)
- [`RepositoryHygieneAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/RepositoryHygieneAuditTest.kt)
- [`ExampleUnitTest.kt`](../../app/src/test/java/com/n0wa/gesundme/ExampleUnitTest.kt)

There is no dedicated `HomeViewModel` or `WeightEntriesListViewModel` behaviour suite for ordinary add/edit/delete. [`ViewModelDependenciesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt) checks constructor wiring for those ViewModels. [`ImportScreensRefreshIntegrationTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/backup/ImportScreensRefreshIntegrationTest.kt) checks that Home, the entries list, and Statistics observe Room after Merge or Replace. Home and entries flows were exercised manually on the emulator in the historical QA report.

### Instrumentation

[`ExampleInstrumentedTest.kt`](../../app/src/androidTest/java/com/n0wa/gesundme/ExampleInstrumentedTest.kt) is the only `androidTest` file. It asserts the application package name. It is a sample smoke test. It is not broad device coverage of weight entry, statistics, reminders, or privacy.

## GitHub Actions

The workflow file is [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml).

Triggers:

- `pull_request`
- `push` to `main`

Permissions: `contents: read`.

Job: `Quality gates` on `ubuntu-latest`, timeout 45 minutes.

Steps, in order:

1. Check out the repository with `actions/checkout@v7.0.1`.
2. Set up JDK 17 with `actions/setup-java@v6.3.0`, distribution `temurin`.
3. Set up the Android SDK with `android-actions/setup-android@v4.0.4`.
4. Set up Gradle and validate the wrapper with `gradle/actions/setup-gradle@v6.5.0`.
5. `chmod +x gradlew`.
6. `./gradlew --no-daemon ktlintCheck`
7. `./gradlew --no-daemon testDebugUnitTest`
8. `./gradlew --no-daemon lintDebug`
9. `./gradlew --no-daemon assembleDebug`
10. `./gradlew --no-daemon assembleRelease`
11. Upload `test-reports` from `app/build/reports/tests/` and `app/build/test-results/`, `if: always()`.
12. Upload `lint-reports` from lint HTML/XML and `app/build/reports/ktlint/`, `if: always()`.

The workflow does not run `connectedDebugAndroidTest`. It does not run a physical device or emulator job.

## Recorded evidence

### Local QA on 21 December 2026

[`FINAL_QA_REPORT.md`](../refactoring/FINAL_QA_REPORT.md) recorded, at 14:55 +01:00 on 21 December 2026:

- `testDebugUnitTest --rerun-tasks`: 244 tests, 0 failures, 0 errors
- `lintDebug`: 0 errors, 66 warnings
- `assembleDebug` succeeded
- `assembleRelease` succeeded and produced an unsigned release APK
- `connectedDebugAndroidTest`: 1 test, 0 failures, on `Medium_Phone_API_37.0(AVD)` running Android 17 / API 37
- Manual emulator scenarios listed in that report
- Physical-device testing: not performed
- Google Play acceptance: not performed

Those counts and device details belong to that capture. This document does not replace them with a new local rerun.

### Historical CI statement

The same report says GitHub CI had not run, because the workflow was uncommitted and the branch had not been pushed. That statement was accurate at the report's capture time. It no longer describes later `main`. The original report is left unchanged.

### Verified GitHub Actions runs

Verified from the GitHub Actions API on 22 December 2026:

| Run | Event | SHA | Result |
|---|---|---|---|
| [50930098232](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50930098232) | `pull_request` for PR #7 | `84da63a5cf10c1562524cfae4db4a78a43e94934` | Success. Every listed step succeeded, including ktlint, unit tests, lint, debug assembly, release assembly, and both artifact uploads. |
| [50936985902](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50936985902) | `push` to `main` after merge of PR #7 | `a0f8f982752dec7e27f0dee9bb2416537e71ad05` | Success. The same listed steps succeeded. |

Later CI activity also exists and is time-qualified:

- [50946625408](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50946625408), pull request, SHA `71ca28f3545a630e434cfb79bccde81c6d983572`, completed successfully.
- [50948094216](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50948094216), push to `main`, SHA `083409d304df90abfa5ec9d4b63e4c42c1e25f86`, was still `in_progress` when this document was written. This document does not call that run successful.

A successful Actions run proves the workflow steps on Ubuntu. It does not prove physical-device behaviour, Play acceptance, or instrumentation coverage beyond what `testDebugUnitTest` executes.

## Test matrix

| Feature / behaviour | Representative suite | Test type | CI / local task | Remaining manual verification |
|---|---|---|---|---|
| Canonical kg / cm / epoch storage | `CanonicalStorageCharacterizationTest`, `MeasurementConversionsTest` | JVM unit | `testDebugUnitTest` | Confirm stored values after a real device upgrade if schema or units change |
| Add / edit / delete entry | `AddEditWeightViewModelTest`, use-case tests | JVM unit | `testDebugUnitTest` | Physical-device create/edit/delete was not recorded |
| Date wheels and future-day clamp | `DateWheelSelectionTest`, `DatePickerDialogComposeTest` | JVM + Robolectric Compose | `testDebugUnitTest` | Emulator check recorded 21 December 2026; physical device not recorded |
| Statistics ranges and formulas | `DateTimeRangeCalculatorTest`, `CalculateStatisticsUseCaseTest`, `StatisticsViewModelTest` | JVM unit | `testDebugUnitTest` | DST and timezone changes on a physical device |
| Custom statistics range | `CustomRangeDatesTest`, `StatisticsScreenComposeTest` | JVM + Robolectric Compose | `testDebugUnitTest` | Physical-device date-picker check |
| Chart axes, selection, tooltip reset | Chart unit tests, `WeightChartComposeTest` | JVM + Robolectric Compose | `testDebugUnitTest` | Physical-device chart interaction; large-font layout |
| Settings units, height, reminders, privacy flag | `SettingsViewModelTest`, `SettingsScreenComposeTest`, `HeightSettingsFormTest` | JVM + Robolectric Compose | `testDebugUnitTest` | Biometric prompt on a physical device was not re-checked in the QA report |
| Reminder schedule and delivery rules | `ReminderSchedulerTest`, `ReminderDeliveryHandlerTest`, `ReminderReconcilerTest` | JVM + Robolectric | `testDebugUnitTest` | Reboot, Doze delay, and notification delivery on a physical device |
| Room schema preservation | `WeightEntryDaoTest`, `RoomPersistenceAuditTest` | Robolectric | `testDebugUnitTest` | Upgrade from a populated production database on a device |
| JSON backup export and restore | `BackupExportCoordinatorTest`, `BackupImportRepositoryTest`, `SettingsRestoreCoordinatorTest` | JVM + Robolectric | `testDebugUnitTest` | Physical-device document picker and restore were not recorded |
| CSV measurement import | `CsvValueParserTest`, `CsvImportRepositoryTest`, CSV Settings tests | JVM + Robolectric | `testDebugUnitTest` | Physical-device CSV picker and Excel exports were not recorded |
| Import refresh and settings coordination | `ImportScreensRefreshIntegrationTest`, `CrossFeatureImportIntegrationTest` | Robolectric | `testDebugUnitTest` | Physical-device screen refresh after import was not recorded |
| Physical-device backup and CSV flows | [Manual device checklist](../backup/manual-device-checklist.md) | Manual | Not run in this handoff | All 13 device items remain pending |
| Insets and scrolling | `NavigationInsetsComposeTest` | Robolectric Compose | `testDebugUnitTest` | Large font scale on a physical device |
| App package smoke test | `ExampleInstrumentedTest` | Instrumentation | Local `connectedDebugAndroidTest` only | Broader on-device UI coverage is still missing |
| Formatting, lint, assemblies | Workflow steps | CI / local Gradle | `ktlintCheck`, `lintDebug`, `assembleDebug`, `assembleRelease` | Signed release and Play acceptance are not configured |

## Local commands

Unix:

```bash
./gradlew ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
./gradlew connectedDebugAndroidTest
```

Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```

`connectedDebugAndroidTest` needs a connected device or emulator. CI does not run it.
