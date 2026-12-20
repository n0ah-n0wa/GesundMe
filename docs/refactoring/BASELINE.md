# GesundMe baseline

**Task:** Prompt 0.1 — Verify repository state and establish a reproducible baseline  
**Recorded:** 20 December 2026, 13:57 +01:00  
**Operator note:** Application source code was not modified. Local user/app data was not touched.

## Repository identity

| Item | Value |
|---|---|
| Remote | `https://github.com/n0ah-n0wa/GesundMe.git` |
| Branch | `main` (tracks `origin/main`) |
| HEAD SHA | `32a2d15fd273806e70c9c3f837994777f1e3d7f2` |
| HEAD subject | `Add privacy protection and fix notifications` |
| HEAD author/date | Dmytro Kyselov, 2025-12-28 11:53:56 +0100 |
| Audited baseline SHA | `32a2d15fd273806e70c9c3f837994777f1e3d7f2` |
| HEAD vs audited SHA | Identical. Committed tree matches the audit. |

## Working tree

The working tree is **not clean**. No files were discarded, stashed, restored, or overwritten.

Uncommitted local state at inspection time:

| Path | State | Notes |
|---|---|---|
| `.gitignore` | modified | Adds `IMPLEMENTATION_PROMPTS.md` |
| `AUDIT_REPORT.md` | untracked | Refactoring document, kept uncommitted by owner decision |
| `TECHNICAL_SPECIFICATION.md` | untracked | Refactoring document, kept uncommitted by owner decision |
| `IMPLEMENTATION_PROMPTS.md` | present, gitignored | Refactoring document, kept uncommitted by owner decision |

HEAD remains the application baseline. The extra files are documentation, not production source.

Tracked file count: **120**.  
Workspace files excluding `.git`: **123** (tracked files plus the three refactoring documents).

## Comparison with `AUDIT_REPORT.md`

No committed application files were added, removed, or renamed relative to the audited SHA.

Confirmed still present, matching the audit:

- Single Gradle module `:app`
- Package layout `data` / `domain` / `presentation` / `ui/theme`
- Kotlin 2.0.21, AGP 8.13.2, Gradle wrapper 8.13, compile/target SDK 36, min SDK 28
- Room 2.6.1, database version 1, `exportSchema = true`, empty `Migration1To2.kt`
- No checked-in Room schema JSON under `app/schemas/`
- Preferences keys `weight_unit`, `height_cm`, `reminder_enabled`, `reminder_hour`, `reminder_minute`, `privacy_enabled`
- Manifest permissions `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`
- Tracked `.idea/`, `.kotlin/errors/`, `build_error.txt`, `build_errors.txt`, `build_output.txt`
- No `.github/workflows/` directory

Non-material observations:

- The audit’s “about 184 elements” is higher than the 120 tracked files. The live tree still matches the audited commit; the count difference is explained by counting directories/listing items rather than by later commits.
- `CalculateStatisticsUseCase` is declared in `GetWeightStatisticsUseCase.kt`. There is no separate `CalculateStatisticsUseCase.kt` and no `GetWeightStatisticsUseCase` class.
- Tracked `build_error.txt`, `build_errors.txt`, and `build_output.txt` contain historical PowerShell Gradle failures (`What went wrong: 25`). They are not current build evidence.

The live committed repository does not differ materially from the audit/specification.

## Environment used for this baseline

| Item | Actual value |
|---|---|
| OS | Windows 10.0.26300 |
| Shell | PowerShell |
| `git` on `PATH` | No. Invoked as `C:\Program Files\Git\cmd\git.exe` |
| JDK actually used | **None.** `JAVA_HOME` unset; `java` not on `PATH`; no JDK found in standard install locations |
| Project IDE JDK hint | `.idea/misc.xml` requests `jbr-21`; Gradle still targets JVM 11 |
| Gradle wrapper declared | 8.13 (`gradle/wrapper/gradle-wrapper.properties`) |
| Gradle actually started | **No** |
| AGP declared | 8.13.2 (`gradle/libs.versions.toml`) |
| Kotlin declared | 2.0.21 |
| KSP declared | 2.0.21-1.0.28 |
| compileSdk / targetSdk / minSdk declared | 36 / 36 / 28 |
| Android SDK | **Not found.** `ANDROID_HOME` / `ANDROID_SDK_ROOT` unset; `local.properties` missing; default SDK path absent |
| Emulator / device | None detected |
| Android Studio | Not found in default locations |

Declared toolchain versions come from project files. They were not confirmed by a successful Gradle execution in this environment.

## Commands executed

Working directory: `C:\Workspace\GesundMe`  
Windows wrapper: `gradlew.bat`

| Command | Result | Exit |
|---|---|---|
| Git inspection (`status`, `rev-parse HEAD`, `ls-files`, remotes) | Ran | 0 |
| `gradlew.bat --no-daemon --version` | **Could not run** | 9009 |
| `gradlew.bat --no-daemon testDebugUnitTest` | **Could not run** | 9009 |
| `gradlew.bat --no-daemon lintDebug` | **Could not run** | 9009 |
| `gradlew.bat --no-daemon assembleDebug` | **Could not run** | 9009 |
| `connectedDebugAndroidTest` | Not run; no emulator/device/SDK | — |

None of the unit-test, lint, or assemble tasks started. No command is reported as passed.

### Root-cause excerpt

All four Gradle wrapper invocations printed the same error and did not start a JVM:

```text
ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation.
```

Exit code `9009` is the Windows wrapper abort before Gradle. This is an environment blocker, not a demonstrated application compile/test failure.

## GitHub Actions / CI

- Local tree: no `.github/` directory and no workflow files.
- Remote API `GET /repos/n0ah-n0wa/GesundMe/actions/workflows`: `total_count: 0`.
- Current CI state: **no workflows configured**. CI was not created in this task.

## Current test inventory

Static inventory only. Tests were not executed.

### Unit tests (`app/src/test`) — 8 files, 29 `@Test` methods

| File | Tests |
|---|---|
| `ExampleUnitTest.kt` | 1 (`addition_isCorrect`) |
| `domain/usecase/AddWeightEntryUseCaseTest.kt` | 2 |
| `domain/usecase/UpdateWeightEntryUseCaseTest.kt` | 2 |
| `domain/usecase/DeleteWeightEntryUseCaseTest.kt` | 2 |
| `domain/usecase/GetWeightsForPeriodUseCaseTest.kt` | 3 |
| `domain/usecase/GetUserSettingsUseCaseTest.kt` | 3 |
| `domain/usecase/UpdateUserSettingsUseCaseTest.kt` | 3 |
| `domain/usecase/CalculateStatisticsUseCaseTest.kt` | 13 |

### Instrumented tests (`app/src/androidTest`) — 1 file, 1 `@Test` method

| File | Tests |
|---|---|
| `ExampleInstrumentedTest.kt` | 1 (`useAppContext`) |

### Production use cases without dedicated tests

- `ValidateWeightEntryUseCase`
- `GetWeightEntriesUseCase`
- File `GetWeightStatisticsUseCase.kt` is covered only insofar as it currently contains `CalculateStatisticsUseCase`

There are no ViewModel, Room DAO, DataStore, reminder, conversion, Compose UI, or migration tests in the current tree.

## Known blockers

1. Working tree is dirty because of owner-kept refactoring documents and a `.gitignore` edit. Prompt 0.1 required that those changes not be discarded.
2. Current branch is `main`. Later implementation must use a dedicated refactoring branch. This task did not create a branch or commit.
3. JDK is not installed or not discoverable, so Gradle cannot start.
4. Android SDK / `local.properties` are missing, so even with a JDK, Android compile/lint/assemble would still be blocked until the SDK is configured.
5. No emulator or device is available for instrumented tests.
6. `git` is not on `PATH` in this shell.

## Acceptance summary

- Production source code was not changed.
- This file distinguishes commands that ran from commands that could not run.
- The Gradle failure includes the full wrapper error, not only an exit code.
- No local user data or app data was changed.
- Next prompt was not started.
