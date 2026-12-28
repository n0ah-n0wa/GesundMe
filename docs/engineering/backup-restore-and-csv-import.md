# Backup, restore, and CSV import

This document describes the current in-app file backup, JSON restore, and CSV measurement import. It does not describe Android Auto Backup. Platform backup remains a separate, unresolved policy in [privacy and backup](privacy-and-backup.md) and [ADR-0009](../architecture/decisions/ADR-0009-android-backup-and-user-data-privacy.md).

User steps: [backup and CSV import](../backup/user-guide.md). Public JSON contract: [backup JSON format](../backup/README.md). Device checks: [manual device checklist](../backup/manual-device-checklist.md).

## Architecture

Feature screens call domain repository contracts. Android `Uri` values stay in the data layer; ViewModels pass the URI as a string. Document pickers live in `SettingsScreen`, not in the ViewModel.

| Concern | Owner |
|---|---|
| JSON DTOs, codec, semantic validation | `data/backup` |
| CSV tokenizer, mapping, value parsing, preview | `domain/backup` |
| Merge/Replace policy and duplicate identity | `domain/backup` |
| SAF read/write, 10 MiB cap, UTF-8 | `BackupDocumentIo`, `ContentResolverBackupDocuments` |
| JSON export snapshot and encode | `BackupExportCoordinator` |
| JSON preview, read-only | `BackupPreviewRepositoryImpl` |
| JSON/CSV write of measurements | `WeightHistoryImportAdapter` |
| Portable settings restore | `SettingsRestoreCoordinator` |
| Hilt wiring | `BackupModule` |

Preview never writes Room or DataStore. Confirmed JSON import and CSV import re-read the selected document, revalidate, then write. Opening a preview imports nothing.

Document I/O uses `ContentResolver` streams, closes them with `use`, checks the 10 MiB limit while reading, and does not log file names, JSON, CSV rows, or weights. The app does not request storage permissions and does not keep a persistent URI grant.

## JSON schema version 1

Public contract:

- `format`: `gesundme-backup`
- `formatVersion`: `1`
- Required top-level keys: `format`, `formatVersion`, `createdAtEpochMillis`, `app`, `data`
- `data.weightEntries` is required and may be empty
- `data.settings` is optional

Each measurement requires `timestampEpochMillis` and `weightKg`. Settings, when present, require `measurementSystem`, `heightCm`, `reminderEnabled`, `reminderHour`, and `reminderMinute`.

The JSON schema is [`docs/backup/gesundme-backup-v1.schema.json`](../backup/gesundme-backup-v1.schema.json), Draft 2020-12. Unknown keys are allowed. After `format` and `formatVersion` are accepted, the Kotlin codec uses `ignoreUnknownKeys = true`. A later encode of the decoded DTO does not write those unknown keys back.

`formatVersion` other than `1` is rejected as `UnsupportedVersion`. A future document is not parsed as version 1.

Export writes pretty-printed UTF-8. Decode accepts a leading UTF-8 BOM. The codec is not lenient. Domain rules run after a successful decode.

The public DTO is not the Room entity. Export omits Room `id`, `weightUnit`, `privacyEnabled`, and reminder delivery state.

### Semantic validation

[`BackupValidator`](../../app/src/main/java/com/n0wa/gesundme/data/backup/BackupValidator.kt) does not read Room or DataStore.

- Weight must be finite and greater than 0 kg. There is no upper bound. The value must remain finite and greater than 0 after conversion to Room `Float`.
- Timestamp `< 0` is an error. Current queries start at Unix epoch.
- A future JSON timestamp is a warning. The original instant is kept.
- Height must be 1 through 300 cm.
- Reminder hour is 0 through 23 and minute is 0 through 59.
- `measurementSystem` must be `METRIC` or `IMPERIAL`.
- In-file duplicates are warnings. Import policy later decides whether they are skipped.

Any validation error blocks mutation. Warnings do not.

## Included and excluded fields

JSON export includes measurements and portable settings.

Restore may write those portable settings only when the user enables **Restore settings**. Defaults stay off.

Always kept on the current device:

- `privacyEnabled`
- `last_notified_local_date`
- notification permission and channel state
- biometric or device-credential state

CSV import never writes settings.

## Duplicate identity

[`MeasurementDuplicateIdentity`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/MeasurementDuplicateIdentity.kt) is the single identity used by JSON validation, CSV preview, and `ImportPolicy`.

Two readings are duplicates only when they share a timestamp and `|Δ weightKg| <= 0.001`. The tolerance is compared with `BigDecimal` because `0.001` is not an exact IEEE-754 value. A shared calendar date alone is not a duplicate. Different readings on one day are kept.

## Merge and Replace

[`ImportPolicy`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/ImportPolicy.kt) never writes.

- Merge is the default. Existing rows stay. Input duplicates and existing duplicates are skipped.
- Replace deletes current history, then inserts each unique incoming measurement once.
- Input-file duplicates are not inserted twice in either mode.

[`WeightHistoryImportAdapter`](../../app/src/main/java/com/n0wa/gesundme/data/backup/WeightHistoryImportAdapter.kt) is the shared Room writer. Inside one Room transaction it snapshots current rows, previews the policy, clears history on Replace, and inserts the unique set. A later insert failure rolls the clear back with the inserts.

Home, the entries list, and Statistics observe existing Room `Flow` queries. A committed import becomes visible without restarting the app.

## CSV parsing

CSV parsing is pure Kotlin in `domain/backup`. There is no CSV library.

### Records and delimiters

[`CsvRecordParser`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/CsvRecordParser.kt) accepts comma, semicolon, or tab. Quoted fields, escaped quotes, and a delimiter inside quotes are supported. Blank lines are skipped. Remaining records keep original 1-based line numbers. A parse failure returns no records. If more than one delimiter produces a consistent multi-column parse, the preview asks for a delimiter.

### Columns and units

Header aliases are normalized by trimming, lowercasing, and replacing spaces or underscores.

- Date: `date`, `measurement_date`, `measured_at`, `datum`
- Weight: `weight`, `weight_kg`, `weight_lbs`, `weight_lb`, `gewicht`
- Unit: `unit`, `weight_unit`, `measurement_unit`
- Time: `time`, `measurement_time`

A unique alias can be selected automatically. Multiple matching columns wait for the user. `weight_kg` hints kilograms. `weight_lb` / `weight_lbs` hint pounds. A missing unit column still blocks until the user selects kg or lb. A generic `weight` header does not assume kilograms.

If a unit column is present, each row must use a recognized unit: `kg`, `kgs`, `kilogram`, `lb`, `lbs`, `pound`, `pounds`. An unknown unit is a row error with the source line. Pounds convert with `POUNDS_PER_KILOGRAM = 2.2046226218` before storage.

### Dates, time, and decimals

[`CsvValueParser`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/CsvValueParser.kt) uses the injected clock and zone.

- ISO `yyyy-MM-dd`
- German `dd.MM.yyyy`
- US `MM/dd/yyyy` when selected or unambiguous
- Day-first `dd/MM/yyyy` when selected or unambiguous
- Ambiguous slash dates such as `03/04/2024` wait for the user

A date-only value becomes 12:00 local. A time column uses strict `HH:mm`, `HH:mm:ss`, `H:mm`, or `H:mm:ss`. A DST gap is a row error. A DST overlap uses the earlier offset.

CSV rejects dates before 1970-01-01 and dates after today. Today's date-only noon is allowed even if noon is still in the future. A date-and-time value after now is rejected.

Decimal dots or commas are accepted. Mixed separators wait for the user. Separators are never rewritten by guesswork.

### Preview counters and valid-only

[`CsvPreviewBuilder`](../../app/src/main/java/com/n0wa/gesundme/domain/backup/CsvPreviewBuilder.kt) counts source rows as valid + invalid + in-file duplicates. The first duplicate is kept. Later duplicates are counted separately. Existing database duplicates are not queried at preview time; the adapter rechecks them inside the write transaction.

If invalid rows exist, import requires an explicit valid-only choice. All-invalid files cannot be imported. Confirmed CSV import re-parses with the confirmed mapping, formats, and valid-only flag, then calls `WeightHistoryImportAdapter`.

## Settings restore and reminders

[`SettingsRestoreCoordinator`](../../app/src/main/java/com/n0wa/gesundme/data/backup/SettingsRestoreCoordinator.kt) writes portable fields through `SettingsRepository` and reconciles reminders through `ReminderGateway`. It never requests permission.

- Enabled plus permission: persist enabled and schedule
- Enabled, no permission, reminders previously off: persist disabled, cancel, report unavailable
- Enabled, no permission, reminders already on: keep the preference, cancel, report that nothing was scheduled
- Disabled: persist disabled and cancel

`privacyEnabled` is copied from the current device settings, not from the backup.

## Room and DataStore are not one transaction

JSON restore writes measurements first. Settings restore is a later DataStore write. If that write fails after Room commit, the outcome is partial success: `Weight history was imported, but settings were not restored.`

The UI keeps the committed summary and offers **Retry settings restore**. That retry re-reads and validates the file, then restores settings only. It does not call `WeightHistoryImportAdapter` again and does not present Replace as uncommitted.

A database failure rolls Room back and does not restore settings.

## Examples that the current validator accepts

These fixtures are the checked-in version 1 examples. Schema and validator tests load them from `docs/backup/fixtures/`.

[`valid-full.json`](../backup/fixtures/valid-full.json):

```json
{
  "format": "gesundme-backup",
  "formatVersion": 1,
  "createdAtEpochMillis": 1704067200000,
  "app": {
    "applicationId": "com.n0wa.gesundme",
    "versionName": "1.0",
    "versionCode": 1
  },
  "data": {
    "weightEntries": [
      {
        "timestampEpochMillis": 1704067200000,
        "weightKg": 84.6
      },
      {
        "timestampEpochMillis": 1704096000000,
        "weightKg": 84.4
      }
    ],
    "settings": {
      "measurementSystem": "METRIC",
      "heightCm": 186,
      "reminderEnabled": false,
      "reminderHour": 9,
      "reminderMinute": 0
    }
  }
}
```

[`valid-without-settings.json`](../backup/fixtures/valid-without-settings.json) and [`valid-empty-history.json`](../backup/fixtures/valid-empty-history.json) are also valid. Invalid fixtures cover a wrong format, an unsupported version, out-of-range settings, and a non-positive weight.

A live export of a Room `Float` can emit a widened JSON number such as `84.5999984741211` for `84.6`. The schema accepts that number. Restore converts it back to the stored `Float`.

## What this implementation does not do

- No app-level encryption of backup files
- No automatic upload to Google Drive or any other cloud
- No CSV export
- No change to `AndroidManifest.xml`, `backup_rules.xml`, or `data_extraction_rules.xml`
- No claim that in-app JSON files are part of Android Auto Backup

## Tests

- Schema and fixtures: `BackupJsonSchemaContractTest`, `BackupJsonCodecTest`, `BackupValidatorTest`
- Export and document I/O: `BackupExportCoordinatorTest`, `BackupDocumentIoTest`
- JSON restore: `BackupImportRepositoryTest`, `SettingsRestoreCoordinatorTest`
- CSV: `CsvRecordParserTest`, `CsvColumnMappingTest`, `CsvValueParserTest`, `CsvPreviewBuilderTest`, `CsvImportRepositoryTest`
- Cross-feature refresh: `ImportScreensRefreshIntegrationTest`, `CrossFeatureImportIntegrationTest`
