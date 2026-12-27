# Architecture overview

GesundMe is one Android application module, `:app`. It stores weight history and settings on the device and does not call a backend.

Related decisions: [ADR index](decisions/README.md). Package details: [package map](package-map.md).

## System context and non-goals

The user interacts with one Android app. The app reads and writes local Room, Preferences DataStore, and a small SharedPreferences file used only for reminder delivery. Daily reminders use Android `AlarmManager`. Optional privacy protection uses the platform biometric or device-credential prompt.

Non-goals of the current implementation:

- Nutrition, calorie, or meal tracking
- Workout tracking
- Health Connect or wearable sync
- Accounts, remote APIs, or cloud sync implemented by the app
- A web dashboard
- Exact-alarm scheduling

Android backup is a separate platform behavior. The manifest currently enables backup, and the backup XML files do not define an include or exclude policy. See [ADR-0009](decisions/ADR-0009-android-backup-and-user-data-privacy.md).

Settings can also export a JSON backup, restore that JSON, and import CSV measurements through the document picker. Those files are not encrypted by the app and are not an app-owned cloud sync. See [backup, restore, and CSV import](../engineering/backup-restore-and-csv-import.md).

## High-level architecture

```mermaid
flowchart TB
    user[User]
    ui[Compose screens]
    vm[Feature ViewModels]
    domain[Domain use cases and models]
    data[Data repositories]
    room[(Room gesundme_database)]
    store[(DataStore user_settings)]
    alarms[AlarmManager and notifications]

    user --> ui
    ui --> vm
    vm --> domain
    domain --> data
    data --> room
    data --> store
    vm --> alarms
```

`MainActivity` sits above this flow. It applies `GesundMeTheme`, optionally runs the privacy gate, then hosts navigation and the root scaffold.

## Package boundaries

```mermaid
flowchart LR
    appPkg[app]
    nav[navigation]
    feature[feature]
    core[core]
    domain[domain]
    data[data]
    di[di]

    appPkg --> nav
    appPkg --> core
    nav --> feature
    feature --> domain
    feature --> core
    data --> domain
    di --> data
    di --> core
    di --> domain
```

Dependency direction in the current code:

- `feature` screens and ViewModels call `domain` use cases and `core` helpers.
- `data` implements `domain` repository interfaces.
- `di` constructs Room, DataStore, repositories, the clock, and reminder collaborators.
- `navigation` depends on feature screens.
- `domain` has no `android.*` imports. It is not a separate Gradle module.

## Persistence

```mermaid
flowchart TB
    weightRepo[WeightRepositoryImpl]
    settingsRepo[SettingsRepositoryImpl]
    reminderStore[SharedPreferencesLastNotifiedLocalDateStore]
    dao[WeightEntryDao]
    room[(Room weight_entries)]
    prefs[(DataStore user_settings)]
    lastNotified[(SharedPreferences weight_reminder_delivery)]

    weightRepo --> dao
    dao --> room
    settingsRepo --> prefs
    reminderStore --> lastNotified
```

| Store | Name | Contents |
|---|---|---|
| Room | `gesundme_database` | `weight_entries`: id, timestamp epoch millis, `weightKg` |
| Preferences DataStore | `user_settings` | measurement system, legacy weight unit, height cm, reminder settings, privacy flag |
| SharedPreferences | `weight_reminder_delivery` | `last_notified_local_date` |

Weight is stored in kilograms. Height is stored in centimetres. See [ADR-0003](decisions/ADR-0003-canonical-measurement-storage.md).

## Hilt composition

`GesundMeApplication` is the Hilt application class. `MainActivity`, `WeightReminderReceiver`, and `ReminderRescheduleReceiver` are `@AndroidEntryPoint`.

ViewModels use `@HiltViewModel` and `@Inject` constructors. Each ViewModel receives the use cases or collaborators it needs. There is no shared `UseCases` container.

`di` modules:

- `DatabaseModule` builds the Room database and provides `WeightEntryDao`.
- `RepositoryModule` binds repository implementations and provides DataStore, alarm scheduling, reminder delivery, and the last-notified store.
- `TimeModule` provides `SystemClockProvider`.

## Feature ownership

| Feature | Owns | Does not own |
|---|---|---|
| `feature/home` | Last weight, recent entries, navigation to add or full list | Persistence rules |
| `feature/weightentry` | Add/edit form, date wheels, time input, save lifecycle | Canonical unit definitions |
| `feature/entries` | Full history, edit navigation, delete confirmation | Statistics formulas |
| `feature/statistics` | Period selection, custom range, metrics, chart | Alarm scheduling |
| `feature/settings` | Measurement system, height, reminders, privacy toggle, Data & Backup actions | Notification posting, document I/O internals |

## Core ownership

| Core package | Owns |
|---|---|
| `core/design` | Theme, tokens, shared cards, bottom bar, weight formatting |
| `core/notification` | Inexact alarm scheduling, receivers, delivery handler, notification helper |
| `core/time` | Clock, half-open ranges, statistics period calculator, next reminder occurrence |
| `core/security` | Biometric and device-credential availability and prompt |

## Domain and data boundary

`domain` defines models, repository interfaces, use cases, and measurement conversion. `data` implements those repositories with Room and DataStore and maps entities to domain models.

Period reads are half-open: `timestamp >= startInclusive AND timestamp < endExclusive`.

## Navigation and insets

Routes are defined in `navigation/Screen.kt`:

- `main`
- `add_edit_weight/{entryId}`
- `statistics`
- `settings`
- `weight_entries_list`

Bottom navigation is shown only for `main`, `statistics`, and `settings`. `AppRootScaffold` applies system-bar and bottom-bar insets once. Detail screens use zero content window insets so they do not apply those insets again.

After a successful save, `AddEditWeightScreen` navigates back. `NavGraph` sets a `refresh` flag on the previous back-stack entry so Home or the entries list can reload.

## Create or edit a weight entry

```mermaid
sequenceDiagram
    participant Screen as AddEditWeightScreen
    participant VM as AddEditWeightViewModel
    participant Validate as ValidateWeightEntryUseCase
    participant Convert as MeasurementConversions
    participant UseCase as AddWeightEntryUseCase or UpdateWeightEntryUseCase
    participant Repo as WeightRepositoryImpl
    participant Dao as WeightEntryDao
    participant Nav as NavGraph

    Screen->>VM: saveEntry()
    VM->>Validate: invoke(weight, date, time)
    Validate-->>VM: Valid or Invalid
    VM->>Convert: display weight to kilograms
    VM->>Validate: combineDateTime()
    alt create
        VM->>UseCase: addWeightEntry(entry)
    else edit
        VM->>UseCase: updateWeightEntry(entry)
    end
    UseCase->>Repo: add or update
    Repo->>Dao: insert or update
    Dao-->>VM: persistence finished
    VM-->>Screen: Saved event
    Screen->>Nav: onBackClick()
```

The screen does not navigate back until `Saved` is emitted. A failed save leaves an error on the screen.

## Statistics refresh

```mermaid
sequenceDiagram
    participant Screen as StatisticsScreen
    participant VM as StatisticsViewModel
    participant Calc as DateTimeRangeCalculator
    participant Weights as GetWeightsForPeriodUseCase
    participant Settings as GetUserSettingsUseCase
    participant Stats as CalculateStatisticsUseCase
    participant Chart as WeightChart

    Screen->>VM: selectPeriod or selectCustomRange
    VM->>Calc: predefined or custom
    Calc-->>VM: current and previous TimeRange
    VM->>Weights: current half-open range
    VM->>Weights: previous half-open range
    VM->>Settings: getUserSettings()
    Weights-->>VM: entries
    Settings-->>VM: UserSettings
    VM->>Stats: entries, settings, previous entries
    Stats-->>VM: WeightStatistics
    VM-->>Screen: StatisticsUiState
    Screen->>Chart: entries, statistics, settings
```

A new range selection cancels the previous collection through `flatMapLatest`. Max has no previous range. Statistics formulas are defined in [ADR-0005](decisions/ADR-0005-time-and-statistics-range-semantics.md).

## Reminder delivery

```mermaid
sequenceDiagram
    participant Alarm as AlarmManager
    participant Receiver as WeightReminderReceiver
    participant Handler as ReminderDeliveryHandler
    participant Settings as SettingsRepository
    participant Weights as WeightRepository
    participant Store as LastNotifiedLocalDateStore
    participant Notify as NotificationHelper
    participant Scheduler as ReminderScheduler

    Alarm->>Receiver: WEIGHT_REMINDER broadcast
    Receiver->>Handler: deliver()
    Handler->>Settings: getSettings()
    Handler->>Weights: existsInRange(current local day)
    Handler->>Store: lastNotified()
    alt should notify
        Handler->>Notify: showNotification()
        Handler->>Store: markNotified(today)
    end
    Handler->>Scheduler: scheduleDailyReminder()
```

Scheduling uses `AlarmManager.setWindow` with a requested 15-minute window. Delivery is not guaranteed inside that window. See [ADR-0006](decisions/ADR-0006-inexact-daily-reminder-scheduling.md).

## Single-module trade-off

Keeping one module is acceptable while the app remains one offline client with a small feature set. A multi-module split would become worth considering if a second app target appears, if domain code must compile without the Android SDK, or if feature teams need independent build boundaries. Matching a textbook diagram is not a reason to split modules. See [ADR-0001](decisions/ADR-0001-single-android-gradle-module.md).

## Constraints for future changes

- Keep `:app` as the only Gradle module unless a revisit condition in ADR-0001 is met.
- Keep weight in kilograms, height in centimetres, and timestamps in epoch milliseconds.
- Keep period queries half-open.
- Keep reminder scheduling on inexact `AlarmManager.setWindow` unless an explicit exact-alarm decision is made.
- Do not put statistics, conversion, or reminder eligibility rules into Composables.
- Do not add `fallbackToDestructiveMigration`.
- Do not describe backup as local-only until the owner decides the backup policy.
