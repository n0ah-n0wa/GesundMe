# ADR-0002: Feature-oriented package organization

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

The app is one Gradle module. Source is grouped by feature and by shared platform concern rather than by a single `presentation` package. The previous `presentation`, `ui/theme`, and `domain/time` packages are no longer the live layout.

## Decision / current implementation

Production Kotlin lives under `app/src/main/java/com/n0wa/gesundme/`:

| Package | Responsibility |
|---|---|
| `app` | `GesundMeApplication`, `MainActivity` |
| `navigation` | Routes, `NavGraph`, root scaffold and insets |
| `feature/home` | Home screen, state, ViewModel |
| `feature/weightentry` | Add/edit flow, date wheels, time input |
| `feature/statistics` | Period selection, custom range, chart |
| `feature/settings` | Units, height, reminders, privacy |
| `feature/entries` | Full weight-entry list |
| `core/design` | Theme tokens, shared cards, weight formatting |
| `core/notification` | Alarm scheduling, receivers, delivery |
| `core/time` | Clock, half-open ranges, reminder occurrence math |
| `core/security` | Biometric and device-credential prompt |
| `domain` | Models, repository interfaces, use cases, conversions |
| `data` | Room, DataStore, mappers, repository implementations |
| `di` | Hilt modules |

Screens, UI state, and ViewModels for a feature sit in the same feature package. Shared alarm and receiver code lives in `core/notification`, not in a presentation utility package.

## Alternatives considered

- Keep the earlier layer packages: `presentation/screens`, `presentation/viewmodel`, `presentation/util`, `ui/theme`.
- Use the current feature and core packages inside `:app`.
- Move the same packages into Gradle modules. That alternative is covered by [ADR-0001](ADR-0001-single-android-gradle-module.md) and is not the current build.

## Trade-offs and consequences

- This layout is acceptable for the MVP because the app is small enough that package conventions, not Gradle modules, can keep screens next to their ViewModels.
- A reader can find a screen and its ViewModel together.
- Shared code has an explicit home: design, time, notification, and security.
- Nothing in Gradle stops `feature/statistics` from depending on `feature/settings`. The current navigation graph imports feature screens directly.
- Domain and data packages remain shared. Features do not own separate databases.

## Failure modes / limitations

- Package moves do not by themselves preserve behavior. Behavior is covered by the tests listed below and by the feature source.
- Some feature screens still contain large composables. Package ownership is not the same as small components.
- `docs/refactoring/BASELINE.md` describes the older package layout and must not be read as the current tree.

## Revisit conditions

Revisit if a feature needs an independent release cycle, or if cross-feature imports become common enough that package conventions no longer describe the dependency direction. A package split alone does not require Gradle modules.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt`](../../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)
- [`app/src/main/java/com/n0wa/gesundme/navigation/NavGraph.kt`](../../../app/src/main/java/com/n0wa/gesundme/navigation/NavGraph.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/`](../../../app/src/main/java/com/n0wa/gesundme/feature/)
- [`app/src/main/java/com/n0wa/gesundme/core/`](../../../app/src/main/java/com/n0wa/gesundme/core/)
- [`app/src/main/AndroidManifest.xml`](../../../app/src/main/AndroidManifest.xml)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt)
- Feature and core tests under [`app/src/test/java/com/n0wa/gesundme/`](../../../app/src/test/java/com/n0wa/gesundme/)
