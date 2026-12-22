# ADR-0008: ViewModel state and dependency injection

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

Each screen needs UI state, and that state is loaded from use cases and repositories. The app uses Hilt. A previous design passed a shared `UseCases` container into ViewModels. The current code injects the dependencies each ViewModel actually uses.

## Decision / current implementation

- ViewModels are `@HiltViewModel` classes with `@Inject` constructors.
- Each ViewModel receives explicit use cases or collaborators. Examples: `HomeViewModel` receives `GetUserSettingsUseCase` and `GetWeightsForPeriodUseCase`. `StatisticsViewModel` receives the period use case, settings use case, statistics calculator, and `DateTimeRangeCalculator`. `SettingsViewModel` also receives `ReminderGateway` so it can check notification permission and schedule or cancel reminders.
- There is no `UseCaseModule` and no shared `UseCases` container in the current source.
- UI state is exposed as `StateFlow`. Screens collect that state. They do not own repository calls.
- Hilt modules bind repositories and provide Room, DataStore, clock, and reminder collaborators.
- `StatisticsViewModel` keeps the selected range in a `MutableStateFlow` and uses `flatMapLatest`, so a new range cancels the previous collection.
- Save on the add/edit screen emits a `Saved` event only after the repository call succeeds. Navigation back happens from that event.

## Alternatives considered

- Inject one shared `UseCases` object into every ViewModel.
- Inject the specific use cases each ViewModel needs. This is the current implementation.
- Let composables call repositories directly, without ViewModels.

## Trade-offs and consequences

- Explicit constructor injection is acceptable for the MVP because each screen has a small dependency set and Hilt already owns the graph.
- Constructor signatures show what a screen depends on.
- Adding a use case to one screen does not change every other ViewModel constructor.
- Hilt still owns object lifetime. Repositories and the database are singletons.
- Screens remain responsible for collecting state and sending user events. They are not free of UI logic.

## Failure modes / limitations

- A ViewModel that catches a repository exception publishes an error string. The exact user-facing text is screen-specific.
- `MainActivity` creates `SettingsViewModel` through Hilt to decide whether the privacy gate should run. That is outside the feature screen that edits settings.
- Chart tooltip selection is Compose state inside `WeightChart`, not ViewModel state. It is cleared when the chart leaves composition.

## Revisit conditions

Revisit if a screen needs state that must survive process death beyond what the current ViewModels save, or if a new feature would otherwise receive dependencies it does not use. Do not restore a shared `UseCases` container without updating the ViewModel dependency test.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/feature/home/HomeViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/home/HomeViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/entries/WeightEntriesListViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/entries/WeightEntriesListViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/di/RepositoryModule.kt`](../../../app/src/main/java/com/n0wa/gesundme/di/RepositoryModule.kt)
- [`app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt`](../../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt)
- [`app/src/main/java/com/n0wa/gesundme/di/TimeModule.kt`](../../../app/src/main/java/com/n0wa/gesundme/di/TimeModule.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/ViewModelDependenciesTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
