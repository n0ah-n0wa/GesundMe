# GesundMe final QA report

**Task:** Prompt 6.6 — Final regression and device QA  
**Recorded:** 21 December 2026, 14:55 +01:00  
**Operator note:** No new product functionality was added in this task. Nothing was committed, pushed, or merged.

## Repository identity

| Item | Value |
|---|---|
| Branch | `refactor/gesundme-stability-and-ux` |
| HEAD SHA | `347a358b86b56e018c84a8ac7380c6333f1fa371` |
| HEAD subject | `feat(ui): modernize date picker and GesundMe design system` |
| Refactoring baseline | `32a2d15fd273806e70c9c3f837994777f1e3d7f2` (`Add privacy protection and fix notifications`) |
| `origin/main` | `170987d2af431bfb4590babfd2c8a472bf706bbe` (`Merge pull request #5`) |
| Working tree | Dirty. Phase 6 work is uncommitted: package move, DI, persistence audit tests, hygiene, README, ktlint, CI workflow, and this report. |

Committed checkpoints on this branch:

1. `3c14a9f` `test(baseline): capture app and database safety state`
2. `cf8d423` `fix(measurements): preserve canonical values across unit systems`
3. `9d22441` `feat(statistics): add deterministic and custom date ranges`
4. `2333bd6` `fix(statistics): correct chart axes, selection, and scrolling`
5. `c69447c` `feat(reminders): schedule inexact daily weight reminders`
6. `347a358` `feat(ui): modernize date picker and GesundMe design system`

`origin/main` already contains merge commits for checkpoints 1–4. Checkpoint 5 and all Phase 6 work are not on `origin/main`.

## Commands run and actual results

Environment:

- Windows 10.0.26300
- JDK 17.0.21 (`C:\Users\dmytr\AppData\Local\GesundMeToolchain\jdk\jdk-17.0.21.1+2`)
- Android SDK `C:\Users\dmytr\AppData\Local\Android\Sdk`
- Gradle wrapper 8.13, AGP 8.13.2

| Command | Result |
|---|---|
| `.\gradlew.bat --no-daemon ktlintCheck` | BUILD SUCCESSFUL. Tasks UP-TO-DATE from the previous successful check. |
| `.\gradlew.bat --no-daemon testDebugUnitTest` | BUILD SUCCESSFUL, UP-TO-DATE. |
| `.\gradlew.bat --no-daemon testDebugUnitTest --rerun-tasks` | BUILD SUCCESSFUL. **244 tests, 0 failures, 0 errors.** Fresh XML timestamp 21 Dec 2026 14:46:59. |
| `.\gradlew.bat --no-daemon lintDebug` | BUILD SUCCESSFUL. **0 errors, 66 warnings.** |
| `.\gradlew.bat --no-daemon assembleDebug` | BUILD SUCCESSFUL. `app/build/outputs/apk/debug/app-debug.apk` |
| `.\gradlew.bat --no-daemon assembleRelease` | BUILD SUCCESSFUL. Unsigned `app-release-unsigned.apk` after R8 minify. |
| `.\gradlew.bat --no-daemon connectedDebugAndroidTest` | BUILD SUCCESSFUL. **1 test, 0 failures** on `Medium_Phone_API_37.0(AVD) - 17`. |

GitHub Actions: `.github/workflows/ci.yml` exists in the working tree and is uncommitted. **GitHub CI was not run.** This branch was not pushed, so there is no remote CI result to call green.

## Device / emulator / API versions

| Target | Result |
|---|---|
| Emulator | Medium Phone API 37.0 AVD, `emulator-5554` |
| Android version | 17 |
| API level | 37 |
| ABI / model | `x86_64` / `sdk_gphone64_x86_64` |
| Physical device | Not tested |
| Google Play acceptance | Not tested |

The debug APK was installed on the emulator and exercised manually. Instrumented coverage on device is currently the sample `ExampleInstrumentedTest.useAppContext` only.

## Manual emulator scenarios checked

These were performed on the API 37 emulator after installing the debug APK:

1. **Home empty state.** Home showed “No entries yet”, Add Weight, and bottom navigation for Home / Statistics / Settings. Bottom navigation did not cover the Add Weight button.
2. **Create entry.** Add Weight accepted `81.2`, kept today’s date, saved, and returned to Home showing `81.2 kg` at `Dec 21, 2026 at 14:50`.
3. **Date wheels.** The picker showed Day, Month, and Year together. Day 22 and 23 were visible. Confirming after selecting day 22 left the form date at `Dec 21, 2026`.
4. **Edit entry.** Edit loaded `81.2`, saved `80.5`, and the entries list showed `80.5 kg`.
5. **Canonical storage.** After the edit, the Room WAL contained IEEE-754 double `80.5`, matching kilogram storage rather than a pounds rewrite.
6. **Statistics.** Month view showed Min/Max/Average `80.5 kg` and BMI `27.9`. With default height 170 cm, `80.5 / 1.70^2 ≈ 27.85`, displayed as 27.9. Previous-period and total change were `N/A` for a single entry.
7. **Custom range.** Custom opened a date-range dialog. `Tuesday, December 22, 2026` was present and `enabled=false`.
8. **Chart.** After scrolling Statistics, a node with content description `Weight chart` was visible above the bottom of the scroll area. Tapping the chart showed tooltip text `Dec 21, 2026` and `80.5 kg`.
9. **Metric / Imperial.** Settings Metric showed height `170` cm. Switching to Imperial showed `5` ft and `6.9` in, matching 170 cm. Switching back restored metric labels. This display switch was not saved.
10. **Reminders.** Enabling Daily Reminders requested notification permission. After Allow, Reminder Time `09:00` appeared. Save Settings showed `Settings successfully saved`. `dumpsys alarm` then showed an inexact `RTC_WAKEUP` alarm for `com.n0wa.gesundme` at `2026-12-22 09:00:00` with `window=+15m0s0ms`.
11. **Delete.** Entries list delete asked for confirmation. After `Yes, delete`, the list showed `No weight entries yet`.

Not manually re-checked on the emulator: large font scale, privacy lock / biometric prompt, notification suppression when a measurement already exists, reboot reschedule, and tooltip reset by leaving Statistics. Those behaviors are covered by unit/Compose tests listed below.

## Automated verification of required behaviors

| Area | Evidence |
|---|---|
| Save lifecycle | `AddEditWeightViewModelTest`: Saved is emitted only after persistence; failed save shows an error; duplicate taps do not insert twice. Emulator create/edit returned only after the new value appeared. |
| Canonical KG/CM | `CanonicalStorageCharacterizationTest`, `MeasurementConversionsTest`, `AddEditWeightViewModelTest`, `SettingsViewModelTest`. Conversion constants live in `MeasurementConversions`. Emulator stored `80.5` kg. |
| Statistics ranges/formulas | `DateTimeRangeCalculatorTest`, `CalculateStatisticsUseCaseTest`, `StatisticsViewModelTest`. |
| Custom range | `CustomRangeDatesTest`, `StatisticsScreenComposeTest`, `DateTimeRangeCalculatorTest`. Emulator future end dates were disabled. |
| Chart axes/selection/tooltip reset | `ChartTimeCoordinatesTest`, `ChartXAxisLabelsTest`, `ChartYAxisScaleTest`, `ChartSelectionTest`, `WeightChartComposeTest`. Emulator tap showed the selected entry tooltip. |
| Scrolling/insets | `NavigationInsetsComposeTest`. Emulator Home and Statistics content remained above bottom navigation; chart was reachable by scrolling. |
| Date wheels | `DateWheelSelectionTest`, `DatePickerDialogComposeTest`. Emulator showed simultaneous wheels and kept today after a future-day confirm attempt. |
| Metric/Imperial height | `HeightSettingsFormTest`, `SettingsViewModelTest`, `SettingsScreenComposeTest`. Emulator Imperial displayed 5 ft 6.9 in for 170 cm. |
| Reminders | `ReminderSchedulerTest`, `ReminderDeliveryHandlerTest`, `ReminderReconcilerTest`, `ReminderOccurrenceCalculatorTest`. Emulator scheduled a 15-minute inexact window. |
| Room preservation | Database version remains 1, `exportSchema = true`, schema `app/schemas/.../1.json`. `RoomPersistenceAuditTest` opens that schema and preserves representative IDs/timestamps/kg values. No `fallbackToDestructiveMigration`. No schema version bump, so there is no 1→2 migration to run. |
| DataStore compatibility | `UserPreferencesMapperTest` covers legacy `weight_unit`, new `measurement_system`, height, reminder, and privacy keys. |

## Exact-alarm check

Manifest permissions are only `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`.

No `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM` in the manifest. Production scheduling uses `AlarmManager.setWindow()`. The strings `setExact()`, `setExactAndAllowWhileIdle()`, and `setAlarmClock()` appear only in a comment stating they are never called.

Emulator alarm dump: `RTC_WAKEUP`, `window=+15m0s0ms`, no exact-alarm flags.

## Diff review

Reviewed committed changes since `32a2d15` and the uncommitted Phase 6 tree.

Intentional work includes measurement conversion, statistics ranges, chart rewrite, inexact reminders, date wheels, design tokens, feature/core package move, explicit ViewModel injection, repository hygiene, README, ktlint, and CI.

Notes from the review:

- Conversion constants are centralized in `MeasurementConversions` (`2.2046226218`, `2.54`).
- Remaining `TODO` is the Android Studio sample comment in `data_extraction_rules.xml`.
- No `Log.` / `println` debug logging found in app sources.
- Some Compose spacing still uses literal `dp` values instead of `GesundMeSpacing`. This is leftover UI dimension churn, not a storage or reminder defect.
- `ChartXAxisItemPlacer` still overrides a deprecated Vico member; compiler warning only.
- Uncommitted ktlint formatting touched many Kotlin files. That is formatter compliance, not a behavior change.
- `docs/refactoring/ROOM_SCHEMA.md` still describes `Migration1To2.kt` as an empty package placeholder. The file now contains a documented unused placeholder object. Database version is still 1.

## P0 audit status

| ID | Status | Verification |
|---|---|---|
| AUD-01 LBS stored as KG | Resolved | Unit tests + emulator kg storage |
| AUD-02 / AUD-07 save-then-navigate race | Resolved | ViewModel tests + emulator save returned with persisted value |
| AUD-03 stale statistics Flow | Resolved | `StatisticsViewModelTest` cancellation/stale-range tests |
| AUD-04 period boundary math | Resolved | `DateTimeRangeCalculatorTest` |
| AUD-05 reminder ignores existing measurement | Resolved | `ReminderDeliveryHandlerTest` |
| AUD-06 WorkManager wall-clock drift | Resolved | WorkManager reminder worker removed; inexact `setWindow` scheduler |
| AUD-08 chart X = index | Resolved | Time-coordinate chart tests |
| AUD-09 / AUD-10 axis labels | Resolved | Y/X axis tests |
| AUD-13 insets / fixed chart spacer | Resolved | `NavigationInsetsComposeTest` + emulator scrolling |

P1 items implemented in this refactor include custom range, date wheels, Metric/Imperial height, explicit DI, feature packages, schema export, CI workflow, README, and repository hygiene. Backup include/exclude policy remains an open product decision.

## Known limitations

- Reminders use inexact `AlarmManager.setWindow()` with a requested 15-minute window. Doze, Battery Saver, and OEM battery policy can delay delivery beyond that window. The window is a request, not a guarantee.
- GitHub Actions has not executed, because the workflow is uncommitted and this task did not push.
- Phase 6 is not committed. HEAD is still checkpoint 5.
- Instrumented tests on device are limited to the sample context test. Broader UI flows were checked manually on one emulator.
- Lint reports 66 warnings and 0 errors.
- `allowBackup="true"` with unmodified sample backup/data-extraction XML. Whether history and settings belong in cloud backup is still undecided.
- README documents the 15-minute inexact window, but does not mention Doze/Battery Saver delay.
- No physical-device QA and no Play Console testing were performed.
- Nutrition, calories, workouts, and Health Connect remain unimplemented, as specified.

## Unresolved issues and recommended follow-up

1. Commit Phase 6 on `refactor/gesundme-stability-and-ux` after reviewing the uncommitted diff. Do not commit `IMPLEMENTATION_PROMPTS.md`, `AUDIT_REPORT.md`, `TECHNICAL_SPECIFICATION.md`, APKs, or local IDE files.
2. Push the branch and confirm GitHub Actions is green for `ktlintCheck`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `assembleRelease`.
3. Repeat the owner device checklist on a physical phone: create/edit/delete, unit switching, chart tooltip reset, large-font scrolling, reminder permission, and data preservation after upgrade from a build that already has history.
4. Decide backup policy and replace the sample backup XML if cloud backup of health data is not intended.
5. Add the Doze/Battery Saver reminder limitation to README.
6. Refresh `docs/refactoring/ROOM_SCHEMA.md` so it matches the current `Migration1To2.kt` placeholder.
7. Optionally reduce remaining lint warnings and leftover literal `dp` values. Do not treat that as a release blocker unless a warning is later promoted to error.

## Conclusion

Local unit tests, lint, debug/release builds, connected sample instrumentation, and an API 37 emulator pass support the refactored weight, statistics, chart, settings, and reminder flows. Canonical kilogram/centimetre storage and version-1 Room preservation are backed by tests and an on-emulator database read. GitHub CI is not yet green because it has not been run. Physical-device and Play acceptance testing were not performed.

---

## Addendum — 22 December 2026, 02:52 +01:00

This addendum records later merge and CI facts. It does not rewrite the historical report above. The original capture remains 21 December 2026, 14:55 +01:00. The original branch, dirty working tree, uncommitted workflow, and "GitHub CI was not run" statements describe that pre-merge state. They were accurate at capture time.

The original local results are unchanged: 244 unit tests passing after a forced rerun, lint 0 errors and 66 warnings, successful debug and unsigned release assemblies, and the API 37 emulator details recorded above.

### Refactor merge

Verified on 22 December 2026:

- Final refactor commit: `84da63a5cf10c1562524cfae4db4a78a43e94934` (`chore(refactor): complete architecture cleanup, CI, and final QA`)
- [PR #7](https://github.com/n0ah-n0wa/GesundMe/pull/7) was merged at 2026-12-22T00:38:30Z
- Merge commit on `main`: `a0f8f982752dec7e27f0dee9bb2416537e71ad05`

### GitHub Actions after the refactor merge

These runs were verified from the GitHub Actions API. A successful Actions build is not physical-device validation.

| Run | Event | SHA | Result |
|---|---|---|---|
| [50930098232](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50930098232) | `pull_request` | `84da63a5cf10c1562524cfae4db4a78a43e94934` | Success. Formatting, unit tests, Android lint, debug assembly, and release assembly steps succeeded. |
| [50936985902](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50936985902) | `push` to `main` | `a0f8f982752dec7e27f0dee9bb2416537e71ad05` | Success. Formatting, unit tests, Android lint, debug assembly, and release assembly steps succeeded. |

### Later repository state at addendum time

Current local HEAD differs from the PR #7 merge baseline:

- Local branch: `refactor/gesundme-stability-and-ux`
- Local HEAD: `2768e1d7c361a86341fd9e2357d68d040a3f4047` (`docs(engineering): document persistence, time, reminders, and privacy`)
- GitHub `main` at addendum time: `083409d304df90abfa5ec9d4b63e4c42c1e25f86` (`Merge pull request #8 from n0ah-n0wa/refactor/gesundme-stability-and-ux`)
- [PR #8](https://github.com/n0ah-n0wa/GesundMe/pull/8) was merged at 2026-12-22T01:48:58Z from head `71ca28f3545a630e434cfb79bccde81c6d983572`

Later CI verified at addendum time:

| Run | Event | SHA | Result |
|---|---|---|---|
| [50946625408](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50946625408) | `pull_request` | `71ca28f3545a630e434cfb79bccde81c6d983572` | Success |
| [50948094216](https://github.com/n0ah-n0wa/GesundMe/actions/runs/50948094216) | `push` to `main` | `083409d304df90abfa5ec9d4b63e4c42c1e25f86` | In progress. Formatting, unit tests, lint, and debug assembly had succeeded; release assembly was still running. This addendum does not call that run successful. |

Local HEAD `2768e1d` is a later documentation commit on the refactor branch. No GitHub Actions run for that SHA was present in the verified run list at addendum time.

### Device and Play status

At the time of this addendum, the owner had not supplied later evidence of physical-device testing or Google Play acceptance testing. Those remained unperformed. The historical emulator record above is unchanged.
