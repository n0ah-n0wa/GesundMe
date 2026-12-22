# GesundMe

GesundMe is an Android weight tracker built with Kotlin and Jetpack Compose. It records weight history, shows statistics, and can send a daily reminder. The app has no application-managed account, backend, or sync service.

[![CI](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml/badge.svg)](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml)

## At a glance

| Fact | Current value |
|---|---|
| Platform | Android app, `minSdk` 28 |
| Language / UI | Kotlin 2.0.21, Jetpack Compose, Material 3 |
| Modules | One Gradle module, `:app` |
| Design | Local-first storage in Room, Preferences DataStore, and a reminder SharedPreferences file |
| Canonical units | Weight in kilograms, height in centimetres, timestamps in Unix epoch milliseconds |

The app can run without an app-owned network client. Android Auto Backup is currently enabled, so platform backup or device transfer may still copy app data. See [Privacy and backup](#data-handling-privacy-and-backup).

## Features

### Weight entries

- Add a weight for the current time or a past date and time
- Edit or delete an existing entry
- Browse recent entries on Home and the full history list
- Keep multiple entries on the same day
- Reject non-positive weights and future timestamps
- Enter weight with a comma or period decimal separator

### Statistics

- Periods: Day, Week, Month, 6 Months, Year, Max, and a custom date range
- Minimum, maximum, average, BMI from stored height, change versus the previous period, and total change
- Line chart with elapsed-time spacing, an average line when more than one entry is present, and tap or drag selection

### Settings and privacy

- Metric or imperial display; stored values stay in kilograms and centimetres
- Height in centimetres, or feet and inches
- Optional app lock using biometric or device-credential authentication
- Settings stored in Preferences DataStore

The app lock gates the UI. It does not encrypt the database.

### Reminders

- Daily reminder scheduled with inexact `AlarmManager.setWindow`
- Requested delivery window of 15 minutes; this is a request, not a delivery guarantee
- Reschedule after reboot, time, timezone, date change, and app update
- Notification permission request on Android 13+
- No exact-alarm permission

## Deferred features

These are not implemented:

- Nutrition, calorie, or meal tracking
- Workout or exercise tracking
- Health Connect or wearable sync
- Accounts, remote APIs, cloud sync, or a web dashboard
- Home-screen widgets, CSV import/export, and social features

## Screenshots

No application screenshots are checked in. Screenshots will be added after physical-device verification.

## Architecture

GesundMe is one Gradle module. The boxes below are packages inside `:app`, not separate modules. `domain` has no Android framework imports.

```mermaid
flowchart TB
    subgraph appModule [":app single Gradle module"]
        ui[feature screens and ViewModels]
        nav[navigation]
        domain[domain use cases and models]
        data[data repositories]
        core[core time notification design security]
        di[di Hilt modules]
        room[(Room)]
        store[(DataStore)]
        prefs[(SharedPreferences)]
    end

    nav --> ui
    ui --> domain
    ui --> core
    data --> domain
    di --> data
    di --> core
    di --> domain
    data --> room
    data --> store
    core --> prefs
```

ViewModels receive use cases through Hilt constructor injection. Details: [architecture overview](docs/architecture/overview.md), [package map](docs/architecture/package-map.md), [ADR index](docs/architecture/decisions/README.md).

Packages: `feature/home`, `feature/weightentry`, `feature/statistics`, `feature/settings`, `feature/entries`, `core/design`, `core/notification`, `core/time`, `core/security`, `domain`, `data`, `di`, `navigation`.

### Saving a weight entry

```mermaid
sequenceDiagram
    participant Screen as AddEditWeightScreen
    participant VM as AddEditWeightViewModel
    participant Validate as ValidateWeightEntryUseCase
    participant UseCase as Add or Update use case
    participant Repo as WeightRepository
    participant Dao as WeightEntryDao

    Screen->>VM: saveEntry()
    VM->>Validate: validate weight, date, time
    Validate-->>VM: Valid or Invalid
    VM->>UseCase: persist canonical kilograms and epoch millis
    UseCase->>Repo: add or update
    Repo->>Dao: insert or update
    Dao-->>VM: persistence finished
    VM-->>Screen: Saved
```

The screen navigates back only after `Saved`. Other flows, including statistics refresh and reminder delivery, are in the [architecture overview](docs/architecture/overview.md).

## Engineering notes

- Canonical storage and Room version 1: [data and measurements](docs/engineering/data-and-measurements.md), [ADR-0003](docs/architecture/decisions/ADR-0003-canonical-measurement-storage.md)
- Half-open time ranges, statistics formulas, and chart axes: [time, statistics, and charts](docs/engineering/time-statistics-and-charts.md)
- Inexact reminders: [reminders](docs/engineering/reminders.md), [ADR-0006](docs/architecture/decisions/ADR-0006-inexact-daily-reminder-scheduling.md)
- Backup policy is still an owner decision: [privacy and backup](docs/engineering/privacy-and-backup.md), [ADR-0009](docs/architecture/decisions/ADR-0009-android-backup-and-user-data-privacy.md)

## Tech stack

Versions come from [`gradle/libs.versions.toml`](gradle/libs.versions.toml) and [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties).

| Component | Version |
|---|---|
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 8.13.2 |
| Gradle wrapper | 8.13 |
| Compose BOM | 2024.09.00 |
| Hilt | 2.51.1 |
| Room | 2.6.1 |
| DataStore | 1.1.1 |
| Coroutines | 1.9.0 |
| Vico | 1.13.0 |
| AndroidX Biometric | 1.1.0 |
| KSP | 2.0.21-1.0.28 |
| ktlint Gradle plugin | 14.2.0 |

| Android / toolchain | Value |
|---|---|
| `minSdk` | 28 |
| `targetSdk` | 36 |
| `compileSdk` | 36 |
| Java/Kotlin bytecode target | 11 |
| JDK used to run the build | 17 or later |

## Build

Prerequisites: Git, JDK 17 or later, Android SDK Platform 36.

```bash
git clone https://github.com/n0ah-n0wa/GesundMe.git
cd GesundMe
```

Open the project in Android Studio and let Gradle sync. If `local.properties` is missing, create it with your SDK path. Do not commit that file.

Unix:

```bash
./gradlew assembleDebug
./gradlew assembleRelease
```

Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
```

Debug builds are debuggable. Release builds enable R8 minify and resource shrinking. There is no signing configuration, so `assembleRelease` produces an unsigned APK.

Install on a device or emulator running API 28 or later, or use Android Studio Run.

## Test, lint, and format

Unix:

```bash
./gradlew ktlintCheck
./gradlew ktlintFormat
./gradlew testDebugUnitTest
./gradlew lintDebug
```

Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck
.\gradlew.bat ktlintFormat
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

`testDebugUnitTest` runs JVM unit tests and Robolectric tests under `app/src/test`. There is no JaCoCo coverage gate. Instrumentation tests under `app/src/androidTest` are a sample package-name check and are not run by CI. See [testing and CI](docs/quality/testing-and-ci.md).

## Continuous integration

[`.github/workflows/ci.yml`](.github/workflows/ci.yml) runs on pull requests and pushes to `main`. The job uses JDK 17, sets up the Android SDK, validates the Gradle wrapper, then runs:

```bash
./gradlew --no-daemon ktlintCheck
./gradlew --no-daemon testDebugUnitTest
./gradlew --no-daemon lintDebug
./gradlew --no-daemon assembleDebug
./gradlew --no-daemon assembleRelease
```

Unit-test, lint, and ktlint reports are uploaded as artifacts. The workflow does not run `connectedDebugAndroidTest`.

## Data handling, privacy, and backup

| Store | Name | Contents |
|---|---|---|
| Room | `gesundme_database` | Weight entries |
| Preferences DataStore | `user_settings` | Height, units, reminders, privacy flag |
| SharedPreferences | `weight_reminder_delivery` | Last notified local date |

The app has no account, backend, or sync client. The optional privacy lock asks for biometric or device-credential authentication before showing the UI. It does not encrypt Room, DataStore, or SharedPreferences.

The manifest sets `android:allowBackup="true"`. The backup XML files are still the Android Studio samples and contain no effective include or exclude rules. Local-first app design does not disable Android cloud backup or device-to-device transfer. Backup policy is an owner decision. See [privacy and backup](docs/engineering/privacy-and-backup.md).

## Documentation

Start at [`docs/README.md`](docs/README.md).

- [Architecture overview](docs/architecture/overview.md)
- [Package map](docs/architecture/package-map.md)
- [ADR index](docs/architecture/decisions/README.md)
- [Setup and workflow](docs/development/setup-and-workflow.md)
- [Testing and CI](docs/quality/testing-and-ci.md)
- [Data and measurements](docs/engineering/data-and-measurements.md)
- [Time, statistics, and charts](docs/engineering/time-statistics-and-charts.md)
- [Reminders](docs/engineering/reminders.md)
- [Privacy and backup](docs/engineering/privacy-and-backup.md)

Historical refactoring notes remain under [`docs/refactoring/`](docs/refactoring/). They are not the current architecture guide.

## Contributing and license

See [`CONTRIBUTING.md`](CONTRIBUTING.md) and [setup and workflow](docs/development/setup-and-workflow.md). Keep changes focused, add tests for behaviour changes, and preserve canonical kilograms, centimetres, and epoch-millisecond timestamps.

License: not specified yet. Owner decision required. The repository has no `LICENSE` file.

## Author

Dmytro Kyselov · [@n0ah-n0wa](https://github.com/n0ah-n0wa)

Charts use [Vico](https://github.com/patrykandpatrick/vico). Persistence and UI use Android Jetpack libraries.
