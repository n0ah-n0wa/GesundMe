# GesundMe

[![CI](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml?query=branch%3Amain)

GesundMe is an Android weight tracker built with Kotlin and Jetpack Compose. It records weight history, shows statistics and a chart, and can post a daily reminder.

The app stores its data locally and has no application-managed account, backend, or sync service. Android backup is enabled, so the platform may still copy app data off the device. See [Data, privacy, and backup](#data-privacy-and-backup).

**Status:** MVP, not released. It has not been validated on a physical device or through Google Play. See [Verification status](#verification-status).

## Features

**Weight entries**

- Add, edit, and delete entries for the current time or a past date and time, including several per day
- Browse recent entries on Home and the full history in a list
- Enter weight with a comma or period; non-positive weights and future timestamps are rejected

**Statistics**

- Day, Week, Month, 6 Months, Year, Max, or a custom date range
- Minimum, maximum, average, and first-to-last change for the selected range
- BMI from the latest weight in the range and the stored height
- Change in average weight against the previous period, when that period has entries
- Line chart spaced by elapsed time, with tap or drag selection

**Settings and app lock**

- Metric or imperial display, and height in centimetres or feet and inches
- Optional app lock using biometrics or the device credential, with [limits described below](#data-privacy-and-backup)

**Daily reminder**

- Skipped when the current day already has an entry or notifications are not allowed
- Scheduled as an inexact alarm with a requested 15-minute window. Android may deliver it later.
- Rescheduled after a reboot, an app update, or a date, time, or timezone change

### Deferred features

These are not implemented: nutrition or calorie tracking, workout tracking, Health Connect or wearable sync, accounts, remote APIs, cloud sync, a web dashboard, home-screen widgets, CSV import or export, and social features.

### Screenshots

None are checked in yet. They will be added after physical-device verification.

## Architecture

The project is one Gradle module, `:app`. The boxes below are packages inside it. These boundaries are conventions, not separate modules enforced by the build. The diagram shows the main dependencies.

```mermaid
flowchart TB
    subgraph appModule [":app - single Gradle module"]
        nav["navigation"]
        ui["feature: screens and ViewModels"]
        core["core: time, notification, design, security"]
        data["data: repository implementations"]
        domain["domain: use cases, models, repository interfaces"]
        di["di: Hilt modules"]
    end
    room[("Room")]
    store[("Preferences DataStore")]
    prefs[("SharedPreferences")]

    nav --> ui
    ui --> domain
    ui --> core
    core --> domain
    data --> domain
    di --> data
    di --> core
    di --> domain
    data --> room
    data --> store
    core --> prefs
```

`domain` has no Android framework imports. ViewModels receive use cases through Hilt constructor injection.

Packages: `feature/home`, `feature/weightentry`, `feature/statistics`, `feature/settings`, `feature/entries`, `core/design`, `core/notification`, `core/time`, `core/security`, `domain`, `data`, `di`, `navigation`, `app`.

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
    VM->>Validate: weight, date, time
    Validate-->>VM: Valid or Invalid
    alt Valid
        VM->>UseCase: kilograms and epoch milliseconds
        UseCase->>Repo: add or update
        Repo->>Dao: insert or update
        Dao-->>VM: write finished
        VM-->>Screen: Saved event, then navigate back
    else Invalid
        VM-->>Screen: error message, stay on screen
    end
```

A failed write also keeps the screen open with an error. The [architecture overview](docs/architecture/overview.md) covers statistics refresh and reminder delivery.

## Build

You need Git, Android SDK Platform 36, and JDK 17 to 23. CI uses JDK 17. Gradle 8.13 does not list newer Java versions as [supported for running Gradle](https://docs.gradle.org/8.13/userguide/compatibility.html), so check which JDK Android Studio uses if the build fails to start.

```bash
git clone https://github.com/n0ah-n0wa/GesundMe.git
cd GesundMe
./gradlew assembleDebug
./gradlew assembleRelease
```

In Windows PowerShell, use `.\gradlew.bat` instead of `./gradlew`.

Android Studio normally creates `local.properties` with your SDK path. For command-line builds, create it yourself or set `ANDROID_HOME`. Do not commit `local.properties`.

| Build | Application ID | Output |
|---|---|---|
| Debug | `com.n0wa.gesundme.debug` | Debug-signed `app/build/outputs/apk/debug/app-debug.apk` |
| Release | `com.n0wa.gesundme` | R8-minified, unsigned `app/build/outputs/apk/release/app-release-unsigned.apk` |

The debug APK installs on Android 9 (API 28) or later. No release signing is configured, so the release APK cannot be installed until it is signed.

## Test and lint

```bash
./gradlew testDebugUnitTest   # JVM and Robolectric tests
./gradlew lintDebug           # Android lint
./gradlew ktlintCheck         # formatting check
./gradlew ktlintFormat        # formatting fix
```

There is no coverage report or threshold. The only instrumentation test is a package-name check, run with `connectedDebugAndroidTest` on a device or emulator.

## Verification status

| Layer | What is verified |
|---|---|
| CI | [`ci.yml`](.github/workflows/ci.yml) runs `ktlintCheck`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `assembleRelease` on Ubuntu with JDK 17, for pull requests and pushes to `main`. The badge shows the result for `main`. |
| Emulator | One manual pass on an API 37 emulator, recorded on 21 December 2026 in the [QA report](docs/refactoring/FINAL_QA_REPORT.md). CI does not run an emulator. |
| Physical device | Not validated. This includes reminder delivery, reboot behaviour, and the biometric prompt. |
| Google Play | Not validated. There is no signed release build. |

[Testing and CI](docs/quality/testing-and-ci.md) maps features to test suites and lists the remaining manual checks.

## Data, privacy, and backup

| Store | Name | Contents |
|---|---|---|
| Room, schema version 1 | `gesundme_database` | Weight entries |
| Preferences DataStore | `user_settings` | Height, units, reminder settings, app-lock flag |
| SharedPreferences | `weight_reminder_delivery` | Date of the last reminder notification |

- **Canonical units:** weight is stored in kilograms, height in centimetres, and timestamps in Unix epoch milliseconds. Changing the display units does not rewrite stored values.
- **Network:** the app does not request the `INTERNET` permission.
- **Backup:** `android:allowBackup="true"` is set, and the backup rule files are unmodified samples with no active rules. Weight history and settings are therefore eligible for Android cloud backup and device-to-device transfer. The backup policy is still an owner decision.
- **App lock:** the lock only hides the UI and does not encrypt stored data. It does not ask again each time you return to the app. If the device has no usable biometric or screen lock at launch, the app opens without authentication.

Details: [privacy and backup](docs/engineering/privacy-and-backup.md).

## Tech stack

Versions come from [`libs.versions.toml`](gradle/libs.versions.toml), the [Gradle wrapper](gradle/wrapper/gradle-wrapper.properties), and [`app/build.gradle.kts`](app/build.gradle.kts).

| Area | Version |
|---|---|
| Android | `minSdk` 28, `targetSdk` 36, `compileSdk` 36 |
| Build | Gradle 8.13, Android Gradle Plugin 8.13.2, KSP 2.0.21-1.0.28, ktlint plugin 14.2.0 |
| Language | Kotlin 2.0.21, Java 11 bytecode, Coroutines 1.9.0 |
| UI | Compose BOM 2024.09.00, Material 3, Vico 1.13.0 charts |
| Data and DI | Room 2.6.1, DataStore 1.1.1, Hilt 2.51.1 |
| Authentication | AndroidX Biometric 1.1.0 |

## Documentation

Start with the [documentation index](docs/README.md).

- **Architecture:** [overview](docs/architecture/overview.md), [package map](docs/architecture/package-map.md), [decision records](docs/architecture/decisions/README.md)
- **Engineering:** [data and measurements](docs/engineering/data-and-measurements.md), [time, statistics, and charts](docs/engineering/time-statistics-and-charts.md), [reminders](docs/engineering/reminders.md), [privacy and backup](docs/engineering/privacy-and-backup.md)
- **Development:** [setup and workflow](docs/development/setup-and-workflow.md), [testing and CI](docs/quality/testing-and-ci.md), [contributing](CONTRIBUTING.md)

Files under [`docs/refactoring/`](docs/refactoring/) are historical records, not current guidance.

## License

License: not specified yet. The repository has no `LICENSE` file, and choosing one is an owner decision.

## Author

Dmytro Kyselov ([@n0ah-n0wa](https://github.com/n0ah-n0wa))
