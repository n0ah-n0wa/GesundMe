# GesundMe

<div align="center">

**A local Android weight tracker built with Jetpack Compose**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-blue.svg)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-9%2B-green.svg)](https://www.android.com/)
[![Compose](https://img.shields.io/badge/Compose-2024.09.00-orange.svg)](https://developer.android.com/jetpack/compose)
[![CI](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml/badge.svg)](https://github.com/n0ah-n0wa/GesundMe/actions/workflows/ci.yml)

</div>

---

## Introduction

**GesundMe** is an offline Android app for recording body weight, reviewing history, and viewing statistics. Data stays on the device in Room and Preferences DataStore. There is no account, backend, or cloud sync.

The app is a single Gradle module (`:app`) organized by feature, with a domain layer for business rules and a data layer for persistence.

### Highlights

- Jetpack Compose and Material 3 UI with a fixed GesundMe color palette
- Weight history stored locally with Room
- Metric and imperial display, with canonical storage in kilograms and centimetres
- Daily reminders scheduled with inexact `AlarmManager.setWindow()`
- Unit, ViewModel, and Compose tests for the current feature set

---

## Current features

### Weight entries

- Add a weight entry for the current time or a past date and time
- Edit weight, date, and time of an existing entry
- Delete an entry after confirmation
- Browse the full history and a recent-entries preview on Home
- Multiple entries per day
- Validation that rejects non-positive weights and future timestamps
- Day / month / year wheel date picker with month-length and leap-year clamping
- Manual time entry in `HH:mm` form
- Comma or period as the decimal separator (`81,2` or `81.2`)

### Statistics and charts

- Periods: Day, Week, Month (default), 6 Months, Year, Max, and a custom start/end range
- Minimum, maximum, average, BMI from stored height, change versus the previous period, and total change
- Interactive Vico chart with min/max markers, average line, and tap/drag selection
- Chart values follow the selected weight unit

### Settings and privacy

- Metric or imperial measurement system
- Height in centimetres, or feet and inches, stored internally as centimetres
- Daily reminder enablement and time
- Optional app lock using biometric or device-credential authentication
- Settings persisted in Preferences DataStore

### Reminders

- Daily reminder using inexact `AlarmManager.setWindow()` with a 15-minute window
- Reschedule after reboot, time/time-zone/date changes, and app updates
- Notification permission request on Android 13+
- No exact-alarm permission

### Navigation and presentation

- Bottom navigation for Home, Statistics, and Settings
- System bar inset handling
- Light and dark themes using the GesundMe palette; dynamic wallpaper colors are off by default

---

## Deferred features

These are **not implemented**. They may be considered later, but they are outside the current app:

- Nutrition, calorie, or meal tracking
- Workout or exercise tracking
- Health Connect or wearable sync
- Cloud sync, accounts, remote APIs, or a web dashboard
- Home-screen widgets, CSV import/export, and social features

---

## Architecture

GesundMe keeps Clean Architecture boundaries inside one Android module:

```
UI (Compose + ViewModels)
        │
        ▼
Domain (use cases, models, repository interfaces)
        │
        ▼
Data (Room, DataStore, repository implementations)
```

ViewModels receive explicit use cases through Hilt constructor injection. There is no shared `UseCases` container.

### Package layout

```
app/src/main/java/com/n0wa/gesundme/
├── app/                      Application and MainActivity
├── navigation/               Routes, NavGraph, root scaffold
├── feature/home/             Home screen and ViewModel
├── feature/weightentry/      Add/edit entry, date wheels, time input
├── feature/statistics/       Periods, custom range, chart
├── feature/settings/         Units, height, reminders, privacy
├── feature/entries/          Full weight-entry list
├── core/design/              Theme tokens, cards, formatters
├── core/notification/        Reminder scheduling and delivery
├── core/time/                Clock, ranges, reminder occurrence math
├── core/security/            Biometric / device-credential helper
├── domain/                   Models, repository interfaces, use cases
├── data/                     Room, DataStore, mappers, repositories
└── di/                       Hilt modules (database, repositories, time)
```

Canonical storage:

- Weight: `Float` kilograms
- Height: `Int` centimetres
- Timestamps: Unix epoch milliseconds

Room schema export is enabled. The checked-in schema is `app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json`. Database version remains 1.

---

## Tech stack

| Category | Technology | Version |
| --- | --- | --- |
| Language | Kotlin | 2.0.21 |
| Android Gradle Plugin | AGP | 8.13.2 |
| Gradle wrapper | Gradle | 8.13 |
| UI | Jetpack Compose BOM | 2024.09.00 |
| Design | Material 3 | via Compose BOM |
| DI | Hilt | 2.51.1 |
| Database | Room | 2.6.1 |
| Preferences | DataStore | 1.1.1 |
| Async | Coroutines + Flow | 1.9.0 |
| Charts | Vico | 1.13.0 |
| Auth | AndroidX Biometric | 1.1.0 |
| Annotation processing | KSP | 2.0.21-1.0.28 |

### Testing libraries

- JUnit 4
- Mockito and Mockito Kotlin
- Turbine
- Robolectric
- Compose UI Test

### Android requirements

- Min SDK: 28 (Android 9.0)
- Target SDK: 36
- Compile SDK: 36
- Java/Kotlin bytecode target: 11
- JDK used to run the build: 17 or later (required by AGP 8.13)

---

## Build instructions

### Prerequisites

- Android Studio with Android SDK API 36
- JDK 17 or later
- Git

### Setup

1. Clone the repository:

   ```bash
   git clone https://github.com/n0ah-n0wa/GesundMe.git
   cd GesundMe
   ```

2. Open the project in Android Studio and let Gradle sync. Create `local.properties` with your SDK path if Android Studio does not write it automatically:

   ```properties
   sdk.dir=/path/to/Android/sdk
   ```

3. Build a debug APK:

   ```bash
   ./gradlew assembleDebug
   ```

   On Windows PowerShell:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

4. Install on a device or emulator running API 28 or later, or use Android Studio Run.

### Build variants

- **Debug**: debuggable build
- **Release**: R8 minify and resource shrinking enabled

```bash
./gradlew assembleRelease
```

### Tests, formatting and lint

```bash
./gradlew ktlintCheck
./gradlew testDebugUnitTest
./gradlew lintDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

To apply automatic Kotlin formatting locally:

```bash
./gradlew ktlintFormat
```

There is no JaCoCo coverage gate in this repository. Test results come from the Gradle unit-test, ktlint, and lint tasks above.

### Continuous integration

GitHub Actions workflow `.github/workflows/ci.yml` runs on pull requests and pushes to `main`. The job uses JDK 17, validates the Gradle wrapper, and runs these blocking checks:

```bash
./gradlew --no-daemon ktlintCheck
./gradlew --no-daemon testDebugUnitTest
./gradlew --no-daemon lintDebug
./gradlew --no-daemon assembleDebug
./gradlew --no-daemon assembleRelease
```

Unit-test, Android lint, and ktlint reports are uploaded as workflow artifacts.

---

## Screenshots

Screenshots are not checked in yet.

### Home

_Last recorded weight, recent entries, and actions to add an entry or open the full list._

### Add/Edit weight

_Weight field, day/month/year date wheels, and time input. Past dates are allowed; future timestamps are rejected._

### Statistics

_Period chips including Custom, summary metrics, and the interactive weight chart._

### Settings

_Measurement system, height, daily reminder, and optional app lock._

---

## Project structure

```
app/
├── schemas/                         Room schema export
├── src/main/java/com/n0wa/gesundme/ Feature, core, domain, and data packages
├── src/main/res/                    Resources, launcher icons, backup XML
├── src/test/                        JVM unit and Compose tests
└── build.gradle.kts
gradle/libs.versions.toml            Version catalog
```

Launcher icons live under `app/src/main/res/mipmap-*` and `app/src/main/ic_launcher-playstore.png`.

---

## Contributing

1. Fork the repository
2. Create a feature branch
3. Keep changes focused and add or update tests for behavior changes
4. Open a pull request against the default branch

Follow Kotlin official style (`kotlin.code.style=official`). Keep weight in kilograms, height in centimetres, and timestamps in epoch milliseconds.

---

## Author

**Dmytro Kyselov**

- GitHub: [@n0ah-n0wa](https://github.com/n0ah-n0wa)

---

## Acknowledgments

- [Vico](https://github.com/patrykandpatrick/vico) for Compose charts
- Android Jetpack for Compose, Room, DataStore, and related libraries
