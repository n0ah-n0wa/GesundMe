# Reminders

This document is the technical reference for the daily weight reminder. It describes the current implementation only.

Related architecture notes: [ADR-0006](../architecture/decisions/ADR-0006-inexact-daily-reminder-scheduling.md), [architecture overview](../architecture/overview.md), [data and measurements](data-and-measurements.md), [time, statistics, and charts](time-statistics-and-charts.md).

The 15-minute alarm window is a scheduling request. It is not a delivery guarantee.

JSON settings restore can enable, disable, schedule, or cancel reminders through `ReminderGateway`. It does not copy `last_notified_local_date`. See [backup, restore, and CSV import](backup-restore-and-csv-import.md).

## Lifecycle

### 1. Enable reminders and request notification permission

[`SettingsScreen`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsScreen.kt) owns the Daily Reminders switch.

On Android 13 (API 33) and later, turning the switch on checks [`PermissionHelper.hasNotificationPermission`](../../app/src/main/java/com/n0wa/gesundme/core/notification/PermissionHelper.kt). If `POST_NOTIFICATIONS` is not granted, the screen launches the runtime permission request and does not yet change the reminder switch state.

- Grant: the pending enabled value is applied through `SettingsViewModel.updateReminderEnabled`.
- Deny: `reportReminderPermissionDenied` restores the persisted enabled flag and shows `Reminders are unavailable until notification permission is granted...`.

On Android 12 and earlier, `PermissionHelper` treats notification permission as granted. The runtime `POST_NOTIFICATIONS` request is not used.

The switch and time picker update UI state only. Persistence and alarm changes happen on Save.

### 2. Persist settings

[`SettingsViewModel.saveSettings`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt) writes reminder fields through `UpdateUserSettingsUseCase` into DataStore:

| Field | Default | Meaning |
|---|---|---|
| `reminder_enabled` | `false` | User preference |
| `reminder_hour` | `9` | Local wall-clock hour |
| `reminder_minute` | `0` | Local wall-clock minute |

If the user is enabling reminders for the first time and permission is still missing, Save stores `reminderEnabled = false`, cancels any pending alarm, and shows the unavailable message. [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt) covers that path.

If reminders were already persisted as enabled and permission was later revoked, load keeps the stored preference and marks reminders unavailable. Save of unrelated settings does not reschedule.

When reminder enabled state, hour, or minute changed:

- enabled and permission granted: `ReminderGateway.scheduleDailyReminder`
- otherwise: `ReminderGateway.cancelReminder`

### 3. Reconcile from persisted settings

[`ReminderReconciler.reconcile`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderReconciler.kt) reads the current settings snapshot:

1. If reminders are disabled, cancel the pending alarm.
2. If [`ReminderGateway.hasNotificationPermission`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderGateway.kt) is false, cancel the pending alarm.
3. Otherwise schedule the next occurrence from the persisted hour and minute.

Reconcile checks runtime permission only. It does not call `NotificationManager.areNotificationsEnabled()` and does not inspect the notification channel.

Call sites:

- [`GesundMeApplication.onCreate`](../../app/src/main/java/com/n0wa/gesundme/app/GesundMeApplication.kt)
- [`MainActivity.onResume`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)
- [`ReminderRescheduleReceiver`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt)

Repeated reconcile calls reuse one `PendingIntent` identity, so they replace the existing alarm. [`ReminderReconcilerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt) covers enabled reschedule, disabled cancel, and repeated app-start reconcile.

### 4. Calculate the next local occurrence

[`ReminderScheduler.scheduleDailyReminder`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt) asks [`ReminderOccurrenceCalculator.nextOccurrence`](../../app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt) for the next instant.

Rules:

- Hour must be `0..23`. Minute must be `0..59`.
- Interpret hour and minute in `ClockProvider.zoneId()`.
- Build today's local date at that wall-clock time.
- If that instant is strictly after now, use it.
- Otherwise use the next local calendar date at the same wall-clock time.
- The result is always strictly after now.

The calculator does not add a fixed 24 hours. [`ReminderOccurrenceCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt) covers a still-future time today, a time that has already arrived, zone-local interpretation, and DST:

| Handled at | Next occurrence | Elapsed |
|---|---|---|
| 7 March 2026 09:00 `America/New_York` | 8 March 2026 09:00 | 23 hours |
| 31 October 2026 09:00 `America/New_York` | 1 November 2026 09:00 | 25 hours |

If today's configured time has already arrived or passed, including the exact configured instant, the next occurrence is tomorrow.

### 5. Schedule an inexact window

[`AndroidAlarmWindowScheduler`](../../app/src/main/java/com/n0wa/gesundme/core/notification/AlarmWindowScheduler.kt) calls `AlarmManager.setWindow`.

| Parameter | Value |
|---|---|
| Type | `AlarmManager.RTC_WAKEUP` |
| Window start | next occurrence epoch millis |
| Window length | `15 * 60 * 1000` ms |
| PendingIntent | broadcast to `WeightReminderReceiver`, request code `4102`, action `com.n0wa.gesundme.action.WEIGHT_REMINDER` |
| Flags | `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE` |

The intent extras `reminder_hour` and `reminder_minute` are stored on the pending intent. Delivery does not read those extras. [`ReminderDeliveryHandler`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandler.kt) re-reads persisted settings.

The scheduler comment states that Android 12+ requires inexact windows of at least 10 minutes, so the 15-minute request stays at or above that minimum. [`ReminderScheduler.MIN_ALLOWED_WINDOW_MILLIS`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt) is 10 minutes. [`ReminderSchedulerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt) asserts the scheduled window is `RTC_WAKEUP`, starts at the next local occurrence, lasts 15 minutes, and is at least that minimum.

The scheduler never calls `setExact()`, `setExactAndAllowWhileIdle()`, or `setAlarmClock()`. The manifest requests `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`. It does not request `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM`. See [`AndroidManifest.xml`](../../app/src/main/AndroidManifest.xml).

Cancel rebuilds a pending intent with the same request code and action, then calls `AlarmManager.cancel`.

### 6. Receive the alarm

[`WeightReminderReceiver`](../../app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt) is not exported. It ignores intents whose action is not `ReminderScheduler.ACTION`.

On a matching broadcast it calls `goAsync()`, runs `ReminderDeliveryHandler.deliver()` on `Dispatchers.IO`, and finishes the pending result in `finally`. The receiver does not launch UI.

### 7. Deliver or skip, then schedule the next occurrence

`ReminderDeliveryHandler.deliver()` holds a mutex and then:

1. Reads current settings. If reminders are disabled, return without notifying and without scheduling the next occurrence.
2. Resolve today's local date from `ClockProvider`.
3. Build the current local day with `TimeRange.currentLocalDay(clock)`: `[start of today, start of tomorrow)`.
4. Ask `WeightRepository.existsInRange` whether any entry exists in that half-open day.
5. Compare `LastNotifiedLocalDateStore.lastNotified()` with today.
6. Ask `NotificationAvailability.canShowReminder()`.
7. If there is no measurement today, today has not already been notified, and notifications can be shown: `showReminder()`, then `markNotified(today)`.
8. Schedule the next local occurrence from the persisted hour and minute, unless step 1 returned early.

A measurement added after the alarm was scheduled still suppresses today's notification. A skipped alert still schedules tomorrow, unless reminders are disabled. [`ReminderDeliveryHandlerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt) covers disabled reminders, unavailable notifications, an existing measurement, a missing measurement, duplicate delivery on the same local date, date rollover, and a measurement added after an earlier delivery.

### 8. Reschedule after system events

[`ReminderRescheduleReceiver`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt) is exported and listens for:

- `android.intent.action.BOOT_COMPLETED`
- `android.intent.action.TIME_SET`
- `android.intent.action.TIMEZONE_CHANGED`
- `android.intent.action.DATE_CHANGED`
- `android.intent.action.MY_PACKAGE_REPLACED`

The receiver does not branch on the action. Every received broadcast runs `ReminderReconciler.reconcile()` through `goAsync()` on `Dispatchers.IO`. Disabled reminders stay unscheduled because reconcile cancels them.

## Delivery sequence

```mermaid
sequenceDiagram
    participant User as SettingsScreen
    participant VM as SettingsViewModel
    participant Store as Settings DataStore
    participant Reconcile as ReminderReconciler
    participant Calc as ReminderOccurrenceCalculator
    participant Alarm as AlarmManager
    participant Receiver as WeightReminderReceiver
    participant Handler as ReminderDeliveryHandler
    participant Weights as WeightRepository
    participant Last as LastNotifiedLocalDateStore
    participant Notify as NotificationHelper

    User->>VM: enable reminders, grant POST_NOTIFICATIONS if required, Save
    VM->>Store: persist enabled, hour, minute
    VM->>Calc: next local occurrence
    Calc-->>VM: window start
    VM->>Alarm: setWindow RTC_WAKEUP, 15 minutes
    Note over Reconcile,Alarm: Application start, activity resume, boot, time, timezone, date, and package replace also reconcile
    Alarm->>Receiver: WEIGHT_REMINDER
    Receiver->>Handler: deliver() via goAsync
    Handler->>Store: re-read settings
    Handler->>Weights: existsInRange(current local day)
    Handler->>Last: lastNotified()
    alt notify
        Handler->>Notify: showNotification()
        Handler->>Last: markNotified(today)
    end
    Handler->>Alarm: setWindow for the next local occurrence
```

## Triggers

| Trigger | Receiver or caller | Action | Expected effect |
|---|---|---|---|
| User saves enabled reminders with permission | [`SettingsViewModel`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt) | Persist settings, then `scheduleDailyReminder` | One inexact window for the next local occurrence |
| User saves disabled reminders | `SettingsViewModel` | Persist settings, then `cancelReminder` | Pending alarm cancelled |
| User saves enabled reminders without permission on first enable | `SettingsViewModel` | Persist `reminderEnabled = false` and cancel | No active reminder |
| Process start | [`GesundMeApplication`](../../app/src/main/java/com/n0wa/gesundme/app/GesundMeApplication.kt) | Create notification channel, then `reconcile()` | Restore or cancel from persisted settings |
| Activity resume | [`MainActivity.onResume`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt) | `reconcile()` on every foreground transition | Replace or cancel the pending alarm from current settings and permission |
| Alarm fires | [`WeightReminderReceiver`](../../app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt) | `deliver()` | Maybe notify, then schedule the next occurrence unless reminders are disabled |
| Boot, time set, timezone change, date change, package replace | [`ReminderRescheduleReceiver`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt) | `reconcile()` | Restore the next local occurrence, or cancel if disabled or permission is missing |

## Timing and platform behaviour

### Requested window

The requested window starts at the next local occurrence and lasts 15 minutes. [`ReminderScheduler`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt) documents that Doze, Battery Saver, and manufacturer battery policy can delay an inexact alarm beyond that window. The window is a request, not a hard maximum, and not a delivery SLA.

### Why exact-alarm permission is absent

The current scheduler uses only inexact `setWindow`. Exact-alarm APIs are not called, so the manifest does not declare `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM`. The reminder is a daily nudge. The selected hour and minute are the requested local start, not a promised delivery instant.

### DST and timezone

Occurrence calculation and the "already measured today" check use local calendar dates and `ClockProvider.zoneId()`, which production resolves with `ZoneId.systemDefault()` at evaluation time. A timezone change is handled by `TIMEZONE_CHANGED` reconcile, which rebuilds the next occurrence from the new local clock. Stored reminder hour and minute stay local wall-clock values.

`DATE_CHANGED` and `TIME_SET` also reconcile. They do not themselves post a notification.

## Last notified local date

Duplicate suppression uses [`SharedPreferencesLastNotifiedLocalDateStore`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt):

| Item | Value |
|---|---|
| File | `weight_reminder_delivery` |
| Mode | `MODE_PRIVATE` |
| Key | `last_notified_local_date` |
| Value | `LocalDate.toString()`, ISO-8601 date |
| Write | `commit()` |

`lastNotified()` parses the stored string with `LocalDate.parse`. A missing or invalid value is treated as absent. The date is written only after a notification is shown. A suppressed reminder, including one skipped because a measurement already exists, does not update this store.

This value is separate from DataStore reminder settings. See [data and measurements](data-and-measurements.md).

## Permission, app notifications, and channel

These three checks are distinct.

| Layer | Where it is checked | What the code does |
|---|---|---|
| Runtime permission `POST_NOTIFICATIONS` | `PermissionHelper` on API 33+; treated as granted below API 33 | Settings enable flow, Save, and `ReminderReconciler` use this check. Missing permission cancels scheduling. |
| App-level notifications | `NotificationManager.areNotificationsEnabled()` | Used only by [`AndroidNotificationAvailability.canShowReminder`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt) at delivery time, after the permission check. |
| Channel-level enablement | Not checked | `AndroidNotificationAvailability` does not call `getNotificationChannel` and does not read channel importance. |

[`NotificationHelper`](../../app/src/main/java/com/n0wa/gesundme/core/notification/NotificationHelper.kt) creates channel `weight_reminder_channel` named `Weight Reminders` with `IMPORTANCE_DEFAULT` on API 26+. Channel creation runs in `GesundMeApplication.onCreate` and again immediately before `notify`. The posted notification uses id `1`, default priority, auto-cancel, and a content intent that opens `MainActivity`. Title and text come from `notification_title` and `notification_text`.

If permission is missing or app-level notifications are disabled, delivery skips the alert and still schedules the next occurrence. The handler does not record the last-notified date in that case.

Known gap: a user can leave app-level notifications enabled and disable or silence `weight_reminder_channel`. The current availability check would still return true. The later `notify` call may then be dropped or shown according to platform channel policy. This document does not claim that channel-level availability is handled.

Reconcile also does not inspect `areNotificationsEnabled()`. If the user disables app notifications without revoking `POST_NOTIFICATIONS`, reconcile can still keep an alarm scheduled. Delivery then skips the alert through `AndroidNotificationAvailability`.

## Known timing edge cases

These items come from reading the current code. They are not reports of a failure observed on a physical device.

### Resume reconcile after the configured time

Confirmed behaviour:

- [`MainActivity.onResume`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt) calls `reminderReconciler.reconcile()` on every foreground transition.
- Reconcile always schedules the next occurrence when reminders are enabled and permission is granted.
- [`ReminderOccurrenceCalculator.nextOccurrence`](../../app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt) returns tomorrow when today's configured instant is not strictly after now.
- A new `setWindow` with the same pending-intent identity replaces the previous alarm.

Static-review risk: an inexact alarm may still be pending inside or after the requested window, for example shortly after 09:00 if delivery has not yet run. If the user opens the app at that moment, `onResume` reconcile can replace today's pending alarm with tomorrow's occurrence. Today's reminder would then be skipped unless some other path delivers it first.

The same replacement can happen on process start, because `GesundMeApplication.onCreate` also reconciles.

No current test covers "pending alarm after the configured time, then reconcile". A recommended test is:

1. Fix the clock before the configured time and schedule the reminder.
2. Advance the clock to a few minutes after the configured time without running `ReminderDeliveryHandler`.
3. Call `ReminderReconciler.reconcile()`.
4. Assert whether the pending window still starts at today's occurrence or has moved to tomorrow.

Until that test exists, treat skipped delivery after a post-time resume as a code-review risk, not as a confirmed device result.

### Other timing cases

- If the alarm fires at the configured instant, the next occurrence is tomorrow because `nextOccurrence` requires a strictly future instant.
- If reminders are disabled when the alarm fires, the handler returns without scheduling the next occurrence. A later enable-and-save, or a later reconcile, is what restores scheduling.
- `WeightReminderReceiver` ignores the hour and minute extras. A stale extra cannot override persisted settings.
- Inexact delivery can occur after the requested 15-minute window. The "already measured today" check uses the local day at delivery time, not the original window start.

## Implementation references

- [`SettingsScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsScreen.kt)
- [`SettingsViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/settings/SettingsViewModel.kt)
- [`PermissionHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/PermissionHelper.kt)
- [`ReminderReconciler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderReconciler.kt)
- [`ReminderGateway.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderGateway.kt)
- [`ReminderScheduler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt)
- [`AlarmWindowScheduler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/AlarmWindowScheduler.kt)
- [`ReminderOccurrenceCalculator.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt)
- [`WeightReminderReceiver.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt)
- [`ReminderDeliveryHandler.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandler.kt)
- [`ReminderDeliveryAndroid.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt)
- [`NotificationHelper.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/NotificationHelper.kt)
- [`ReminderRescheduleReceiver.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt)
- [`MainActivity.kt`](../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)
- [`GesundMeApplication.kt`](../../app/src/main/java/com/n0wa/gesundme/app/GesundMeApplication.kt)
- [`RepositoryModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/RepositoryModule.kt)
- [`AndroidManifest.xml`](../../app/src/main/AndroidManifest.xml)

## Tests

- [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
- [`ReminderReconcilerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt)
- [`ReminderSchedulerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt)
- [`ReminderOccurrenceCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt)
- [`ReminderDeliveryHandlerTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt)
