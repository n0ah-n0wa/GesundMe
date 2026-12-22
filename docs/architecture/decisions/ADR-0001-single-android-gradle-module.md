# ADR-0001: Single Android Gradle module

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

GesundMe is an offline Android weight tracker. The build has one application module and no library modules. Feature code, domain rules, persistence, and UI all compile inside `:app`.

## Decision / current implementation

The Gradle build includes only `:app`.

- Root project name is `GesundMe`.
- `settings.gradle.kts` contains `include(":app")` and no other modules.
- The namespace and release application id are `com.n0wa.gesundme`. The debug build type adds the suffix `.debug`.
- Shared Gradle versions live in `gradle/libs.versions.toml`. Module-specific Android, Compose, Room, Hilt, and test dependencies are declared in `app/build.gradle.kts`.
- The ktlint plugin is applied at the root and on `:app`.

Package organization inside that module is a separate decision. See [ADR-0002](ADR-0002-feature-oriented-package-organization.md).

## Alternatives considered

These alternatives are realistic for this codebase. The repository does not record that they were formally evaluated.

- Keep a single `:app` module, which is the current build.
- Split Gradle feature modules such as `:feature:statistics` and `:core:notification`, with `:app` only assembling them.
- Introduce a pure Kotlin domain module so domain code cannot depend on Android APIs.

## Trade-offs and consequences

- One module is acceptable for this MVP because every feature ships in one APK and CI can run one set of Gradle tasks: `ktlintCheck`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and `assembleRelease`.
- There is no Gradle boundary that prevents a feature package from importing another feature package. Package discipline is conventional, not enforced by the build.
- Domain classes currently live in the Android module. Some of them, including `ValidateWeightEntryUseCase`, use `java.util.Calendar` and `System.currentTimeMillis`.
- Adding a backend or a second app target would require a new module decision. The current product has neither.

## Failure modes / limitations

- A single module can accumulate unrelated dependencies. The version catalog still lists WorkManager `2.9.1`, but `app/build.gradle.kts` does not depend on it.
- The Kotlin serialization plugin is applied, and no `@Serializable` usage was found in `app/src/main`.
- Module-level isolation cannot be used to keep reminder or chart code out of the application compile.

## Revisit conditions

Revisit this ADR if the project adds a second application, a shared library used outside this app, or a build-time need to compile domain code without the Android SDK. Do not split modules only to match the package layout.

## Implementation references

- [`settings.gradle.kts`](../../../settings.gradle.kts)
- [`build.gradle.kts`](../../../build.gradle.kts)
- [`app/build.gradle.kts`](../../../app/build.gradle.kts)
- [`gradle/libs.versions.toml`](../../../gradle/libs.versions.toml)

## Test references

- [`.github/workflows/ci.yml`](../../../.github/workflows/ci.yml) runs Gradle tasks against the single module.
- [`app/src/test/java/com/n0wa/gesundme/CiWorkflowAuditTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/CiWorkflowAuditTest.kt) checks that the workflow contains those tasks.
