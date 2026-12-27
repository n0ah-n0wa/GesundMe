# Manual device checklist for backup and CSV import

This checklist is for a physical Android device. It is not a record that those checks have already passed.

Automated JVM/Robolectric coverage exists for the same behaviours. That coverage is not physical-device evidence. See [testing and CI](../quality/testing-and-ci.md).

Use a debug install on a test device or emulator that you can wipe. Do not use real personal history. Create synthetic files on the device or copy them through the document picker.

## Preconditions

- Install a current debug build.
- Use synthetic weights, dates, and settings only.
- Keep a copy of any exported file before restore tests.
- Record device model, Android version, and build type with the result.

## Performed checks

None of the device items below have been run in this handoff.

Performed elsewhere, and not a substitute for this list:

- Local quality gate on 27 December 2026: `ktlintCheck testDebugUnitTest lintDebug assembleDebug assembleRelease --rerun-tasks`, 511/511 unit tests, lint 0 errors.
- Earlier historical emulator QA from 21 December 2026 covered the pre-backup MVP, not these backup flows.

## Pending device checks

Mark each item `passed`, `failed`, or `blocked`. Leave it pending until it is actually run.

### 1. Export JSON to a chosen SAF provider / Downloads

1. Add two synthetic measurements.
2. Settings → Data & Backup → **Export backup**.
3. Save to Downloads, or another provider you choose.
4. Confirm the suggested name is `gesundme-backup-YYYY-MM-DD.json`.
5. Confirm canceling the picker leaves Settings idle and writes nothing.

Expected: a readable UTF-8 JSON file appears only after a successful save.

### 2. Inspect JSON contents and revalidate

Open the exported file. Confirm:

- `format` is `gesundme-backup`
- `formatVersion` is `1`
- every current measurement is present as `timestampEpochMillis` and `weightKg`
- settings include `measurementSystem`, `heightCm`, `reminderEnabled`, `reminderHour`, `reminderMinute`
- the file does not contain Room `id`, `privacyEnabled`, or `last_notified_local_date`

Then restore that same file through **Restore from backup** and confirm the preview opens. Preview is the in-app validator path.

Optional host check: run `BackupJsonSchemaContractTest` and `BackupValidatorTest` after copying the file over a fixture only if you replace nothing in git.

### 3. Restore into an empty test database

1. Clear app data, or use a fresh install.
2. Restore the exported JSON with Merge.
3. Confirm Home, the entries list, and Statistics show the restored rows without restarting the app.

Expected: history matches the file. Settings stay unchanged unless **Restore settings** is on.

### 4. Merge with overlapping data

1. Keep at least one existing measurement that also exists in the backup.
2. Add one measurement that the backup does not contain.
3. Restore with Merge.

Expected: the unique local row remains, exact duplicates are skipped, and new backup rows are added.

### 5. Replace with confirmation

1. Restore with Replace.
2. Confirm the first tap only opens **Replace weight history?**
3. Cancel once and confirm history is unchanged.
4. Confirm Replace and check that previous rows are gone.

Rollback failure: do not try to crash the app or corrupt storage on a daily-use device. Automated tests already force an insert failure and assert rollback. A device rollback test is recommended only if a safe debug-only injection exists. It does not exist in the current app.

### 6. CSV semicolon + decimal comma + German date

Create:

```csv
datum;gewicht
15.01.2024;84,6
16.01.2024;83,9
```

Import with kg. Expected: two rows at 12:00 local on those dates.

### 7. CSV comma + decimal point + ISO date

Create:

```csv
date,weight
2024-01-15,84.6
2024-01-16,83.9
```

Import with kg. Expected: the same noon-local timestamps as the ISO dates.

### 8. CSV with lb

Create:

```csv
date,weight,unit
2024-01-15,186.5,lb
```

Expected: stored kilograms use `pounds / 2.2046226218`. If the file has no unit column, import stays blocked until kg or lb is chosen.

### 9. Ambiguous date

Create:

```csv
date,weight
03/04/2024,84.6
```

Expected: the app asks for US `MM/dd/yyyy` or day-first `dd/MM/yyyy` and does not guess.

### 10. Invalid rows + explicit valid-only mode

Create a file with one valid row and one invalid row. Expected: preview lists the invalid source row, import stays blocked, and **Import valid rows only** is required before the valid row can be written.

### 11. Several distinct readings on one day

Import two different weights on the same date, or the same timestamp with different weights. Expected: both rows remain. Only timestamp + weight within 0.001 kg is treated as a duplicate.

### 12. Picker cancellation and provider read/write failure

- Cancel export, restore, and CSV pickers. Expected: no error that claims a write happened, and local data is unchanged.
- If a provider can deny access or disappear, retry export/restore against that failure. Expected: a readable error, and no partial silent success.

### 13. Settings restore with privacy lock and notification permission

Run JSON restore with **Restore settings** on:

- Privacy lock currently on: it stays on.
- Privacy lock currently off: it stays off.
- Reminders enabled in the file, permission granted: reminders schedule.
- Reminders enabled, permission denied, reminders previously off: preference stays off and the unavailable message appears.
- Reminders enabled, permission denied, reminders already on: preference stays on, nothing is claimed as scheduled.
- Reminders disabled in the file: reminders cancel.

CSV import must not change settings.

## Result log

| Item | Result | Notes |
|---|---|---|
| 1 Export JSON | pending | |
| 2 Inspect and revalidate JSON | pending | |
| 3 Restore into empty history | pending | |
| 4 Merge overlap | pending | |
| 5 Replace confirmation | pending | |
| 5b Replace rollback on device | pending / not recommended without a safe injection | |
| 6 CSV semicolon, comma decimal, German date | pending | |
| 7 CSV comma, dot decimal, ISO date | pending | |
| 8 CSV lb | pending | |
| 9 Ambiguous date | pending | |
| 10 Invalid rows and valid-only | pending | |
| 11 Distinct same-day readings | pending | |
| 12 Picker cancel / provider failure | pending | |
| 13 Settings restore, privacy, permission | pending | |
