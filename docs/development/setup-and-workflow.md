# Setup and workflow

This document describes how to build, test, and change GesundMe from the current repository. It does not describe a release-signing or store-publishing process, because none is configured.

Related notes: [package map](../architecture/package-map.md), [data and measurements](../engineering/data-and-measurements.md), [CI workflow](../../.github/workflows/ci.yml).

## Prerequisites

| Requirement | Current value | Source |
|---|---|---|
| JDK used to run Gradle | 17 or later | AGP 8.13 requires JDK 17. CI uses Temurin 17. |
| Android Gradle Plugin | 8.13.2 | [`gradle/libs.versions.toml`](../../gradle/libs.versions.toml) |
| Gradle wrapper | 8.13 | [`gradle/wrapper/gradle-wrapper.properties`](../../gradle/wrapper/gradle-wrapper.properties) |
| Compile SDK | 36 | [`app/build.gradle.kts`](../../app/build.gradle.kts) `compileSdk { version = release(36) }` |
| Target SDK | 36 | same |
| Min SDK | 28 | same |
| Java/Kotlin bytecode target | 11 | `JavaVersion.VERSION_11` and `jvmTarget = "11"` |

The JDK that runs the build is not the bytecode target. Use JDK 17 or later to start Gradle. The compiled app still targets Java 11 bytecode.

Install Android SDK Platform 36. A device or emulator must be API 28 or later.

## Android Studio and `local.properties`

1. Clone the repository and open the project root in Android Studio.
2. Let Gradle sync. Android Studio normally writes `local.properties` with the SDK path.
3. If that file is missing, create it in the repository root. Do not commit it. [`.gitignore`](../../.gitignore) already ignores `local.properties`.

Unix example:

```properties
sdk.dir=/Users/<user>/Library/Android/sdk
```

Windows example:

```properties
sdk.dir=C\:\\Users\\<user>\\AppData\\Local\\Android\\Sdk
```

`JAVA_HOME` should point at JDK 17 or later when you run the wrapper from a terminal.

## Gradle commands

Use the wrapper. Do not rely on a system Gradle install.

Unix:

```bash
./gradlew ktlintCheck
./gradlew ktlintFormat
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew connectedDebugAndroidTest
```

Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck
.\gradlew.bat ktlintFormat
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
.\gradlew.bat assembleRelease
.\gradlew.bat connectedDebugAndroidTest
```

| Task | Purpose |
|---|---|
| `ktlintCheck` | Fail on Kotlin formatting violations |
| `ktlintFormat` | Apply ktlint formatting locally |
| `testDebugUnitTest` | JVM unit tests and Robolectric tests under `app/src/test` |
| `lintDebug` | Android lint for the debug variant |
| `assembleDebug` | Debug APK at `app/build/outputs/apk/debug/app-debug.apk`, application ID `com.n0wa.gesundme.debug` |
| `assembleRelease` | Release APK with R8 minify and resource shrinking |
| `connectedDebugAndroidTest` | Instrumentation tests on a connected device or emulator |

CI runs `ktlintCheck`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `assembleRelease`. It does not run `connectedDebugAndroidTest`. See [`.github/workflows/ci.yml`](../../.github/workflows/ci.yml).

There is no JaCoCo coverage gate.

## Release builds and signing

[`app/build.gradle.kts`](../../app/build.gradle.kts) enables minify and resource shrinking for `release`. It does not define a `signingConfig`, keystore path, or signing environment variables.

`assembleRelease` therefore produces an unsigned release APK. The historical QA report recorded `app-release-unsigned.apk`. Signing, Play upload, and store listing are release-readiness tasks. They are not part of the current build.

## Package organization and dependency rules

GesundMe is one Gradle module, `:app`. Packages under `com.n0wa.gesundme` are:

- `app`, `navigation`
- `feature/home`, `feature/weightentry`, `feature/statistics`, `feature/settings`, `feature/entries`
- `core/design`, `core/notification`, `core/time`, `core/security`
- `domain`, `data`, `di`

Dependency rules from the [package map](../architecture/package-map.md):

- `domain` stays free of Android framework imports.
- `feature` may depend on `domain` and on `core` presentation utilities.
- `data` implements `domain` repository contracts.
- Object construction belongs in `di`.
- Reminder eligibility, range math, and statistics formulas do not belong in Composables.
- `navigation` may depend on feature screens. Feature packages do not own the app-wide scaffold.

Canonical storage remains kilograms, centimetres, and Unix epoch milliseconds. See [data and measurements](../engineering/data-and-measurements.md).

## Testing patterns

Most automated tests live in `app/src/test` and run with `testDebugUnitTest`.

| Pattern | Where it appears |
|---|---|
| JUnit 4 | Default test framework |
| Mockito-Kotlin | Use-case tests such as [`AddWeightEntryUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/AddWeightEntryUseCaseTest.kt) |
| Turbine | Flow assertions such as [`FakeWeightRepositoryTest.kt`](../../app/src/test/java/com/n0wa/gesundme/testing/FakeWeightRepositoryTest.kt) |
| Robolectric | Room, scheduler, and Compose tests, for example [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt) |
| Compose UI test APIs | [`StatisticsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsScreenComposeTest.kt) uses `createComposeRule` under Robolectric |
| Shared fakes and clocks | `app/src/test/java/com/n0wa/gesundme/testing/` |

`app/src/androidTest` currently contains the sample [`ExampleInstrumentedTest.kt`](../../app/src/androidTest/java/com/n0wa/gesundme/ExampleInstrumentedTest.kt). `connectedDebugAndroidTest` needs a connected device or emulator.

Kotlin style is `official` in [`gradle.properties`](../../gradle.properties). Formatting is enforced by ktlint, with project settings in [`.editorconfig`](../../.editorconfig).

## Git and pull requests

Evidenced conventions:

- Default branch is `main`.
- CI runs on pull requests and on pushes to `main`.
- Recent commits use prefixes such as `docs(...)`, `feat(...)`, `fix(...)`, and `chore(...)`.
- The root [`README.md`](../../README.md) asks for a feature branch, focused changes, tests for behaviour changes, and a pull request against the default branch.

Proposed lightweight convention, not a checked-in repository rule:

- Branch from `main`.
- Use a short prefix such as `docs/`, `fix/`, or `feat/`.
- Open a pull request against `main`.
- Run the local quality checks in [`CONTRIBUTING.md`](../../CONTRIBUTING.md) before requesting review.

There is no pull-request template and no `CODEOWNERS` file.

## Files that must stay local

Do not commit:

- `local.properties` or any SDK path
- keystores, signing passwords, or `*.jks` files
- `build/`, `.gradle/`, and other generated output
- local IDE state outside the shared `.idea/codeStyles` and `.idea/inspectionProfiles` exceptions in [`.gitignore`](../../.gitignore)

## License

**License not yet specified.** The repository has no `LICENSE` file. **Owner decision required** before adding a license, code of conduct, or security disclosure policy.

## Local quality checks

Unix:

```bash
./gradlew ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Windows PowerShell:

```powershell
.\gradlew.bat ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Those are the same Gradle gates CI runs.
