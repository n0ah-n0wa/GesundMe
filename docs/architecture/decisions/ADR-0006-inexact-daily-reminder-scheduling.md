# ADR-0006: Inexact daily reminder scheduling

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

The app can remind the user once per local day to record a weight. The current code uses an inexact alarm window and does not request exact-alarm permission. The repository does not record a product requirement for second-level delivery. The reminder is suppressed when a measurement already exists for the current local day, including a measurement added after the alarm was scheduled.

## Decision / current implementation

Daily reminders use inexact `AlarmManager.setWindow`.

- Alarm type is `RTC_WAKEUP`.
- The requested window starts at the next local occurrence of the configured hour and minute.
- The requested window length is 15 minutes. The scheduler comment notes that Android 12+ requires inexact windows of at least 10 minutes.
- The scheduler does not call `setExact`, `setExactAndAllowWhileIdle`, or `setAlarmClock`.
- The manifest requests `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED`. It does not request `SCHEDULE_EXACT_ALARM` or `USE_EXACT_ALARM`.
- One pending intent is reused: request code `4102`, action `com.n0wa.gesundme.action.WEIGHT_REMINDER`.
- `ReminderReconciler` reschedules or cancels from persisted settings on activity resume, boot, time change, timezone change, date change, and package replacement.
- At delivery, `ReminderDeliveryHandler` re-reads settings. It shows a notification only when reminders are enabled, no weight entry exists in the current local day, that local date has not already been notified, and notifications are allowed. It then schedules the next local occurrence unless reminders are disabled.
- The last notified local date is stored in SharedPreferences file `weight_reminder_delivery`, key `last_notified_local_date`, using `commit()`.
- The 15-minute window is a request, not a delivery SLA. The scheduler comment states that Doze, Battery Saver, and manufacturer battery policy can delay an inexact alarm beyond that window.

The version catalog still lists WorkManager, but the app module does not depend on it, and reminder scheduling does not use `WorkManager`.

## Alternatives considered

- Exact alarms with `setExact` or `setAlarmClock`, which would need exact-alarm permission on newer Android versions.
- Inexact `AlarmManager.setWindow` with a 15-minute requested window. This is the current implementation.
- WorkManager periodic work. The catalog still contains a WorkManager version, but the current reminder path does not use it.
- No reminder feature.

## Trade-offs and consequences

- Inexact scheduling is acceptable for the MVP because the reminder is a daily nudge, the code already tolerates delayed delivery, and the manifest does not request exact-alarm permission.
- The app avoids exact-alarm permission and exact-alarm APIs.
- Delivery can occur later than the selected time, and later than the requested 15-minute window.
- Checking for today's measurement at delivery time handles an entry added after scheduling.
- Reconcile on resume and system time events replaces the pending alarm instead of stacking duplicates, because the pending intent identity is stable.
- If notification permission is missing, reconcile cancels the pending alarm even if the reminder preference remains stored.

## Failure modes / limitations

- The user can receive the notification after the selected time. The implementation does not promise delivery inside 15 minutes.
- A denied notification permission prevents scheduling while the permission remains denied.
- Duplicate broadcasts for the same local date do not notify twice, because of the SharedPreferences last-notified date.
- If reminders are disabled when the alarm fires, the handler returns without scheduling the next occurrence.
- Timezone changes are handled by rescheduling from the new local clock. The selected hour and minute are local wall time, not a fixed UTC instant.

## Revisit conditions

Revisit if the product requires delivery at an exact clock time, or if Android policy makes the current inexact window unsuitable. Any move to exact alarms needs an explicit permission decision and must not be described as the current behavior. Do not reintroduce WorkManager for this reminder unless the scheduling contract is rewritten and tested.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderScheduler.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/AlarmWindowScheduler.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/AlarmWindowScheduler.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandler.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandler.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderReconciler.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderReconciler.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/WeightReminderReceiver.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderRescheduleReceiver.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculator.kt)
- [`app/src/main/AndroidManifest.xml`](../../../app/src/main/AndroidManifest.xml)
- [`app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt`](../../../app/src/main/java/com/n0wa/gesundme/app/MainActivity.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderSchedulerTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderDeliveryHandlerTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/notification/ReminderReconcilerTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/time/ReminderOccurrenceCalculatorTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
