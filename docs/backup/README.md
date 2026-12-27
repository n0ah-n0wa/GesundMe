# GesundMe backup JSON format

This directory is the public interchange contract for in-app backup files. It is independent of the Room schema.

User steps for export, restore, and CSV import: [user guide](user-guide.md). Engineering behavior: [backup, restore, and CSV import](../engineering/backup-restore-and-csv-import.md).

- Schema: [`gesundme-backup-v1.schema.json`](gesundme-backup-v1.schema.json)
- Draft: JSON Schema **Draft 2020-12**
- Current `format`: `gesundme-backup`
- Current `formatVersion`: `1`

Kotlin DTOs live in [`BackupDtos.kt`](../../app/src/main/java/com/n0wa/gesundme/data/backup/BackupDtos.kt). Structural decode lives in [`BackupJsonCodec.kt`](../../app/src/main/java/com/n0wa/gesundme/data/backup/BackupJsonCodec.kt). Semantic checks live in [`BackupValidator.kt`](../../app/src/main/java/com/n0wa/gesundme/data/backup/BackupValidator.kt).

## Required and optional fields

Required top-level keys: `format`, `formatVersion`, `createdAtEpochMillis`, `app`, `data`.

`data.weightEntries` is required. An empty array is valid.

`data.settings` is optional. Measurement-only backups omit it.

Each measurement requires `timestampEpochMillis` and `weightKg`. Settings, when present, require `measurementSystem`, `heightCm`, `reminderEnabled`, `reminderHour`, and `reminderMinute`.

`measurementSystem` is `METRIC` or `IMPERIAL`. Height uses the current 1..300 cm domain range. Reminder hour is 0..23 and minute is 0..59. Weight must be a JSON number greater than 0. The current app has no upper weight bound.

The schema does not include local-only state such as Room row ids, display units, privacy lock, or reminder delivery dates. JSON backups are readable and are not encrypted by the app.

## Unknown keys and future versions

The version 1 schema sets `additionalProperties` to `true`. A producer may add unknown keys.

The Kotlin codec uses `ignoreUnknownKeys = true`. After `format` and `formatVersion` are accepted, unknown keys are ignored and are not written back on a later encode of the decoded DTO.

`formatVersion` other than `1` is rejected. The codec returns `UnsupportedVersion` and does not parse a future document as version 1. A wrong `format` returns `WrongFormat`.

Domain rules that JSON Schema cannot fully express, such as a timestamp before Unix epoch, a future timestamp warning, Float storage overflow, or duplicate identity, remain in the validator.

## Schema and DTO conformance

No JSON Schema runtime library is added. [`BackupJsonSchemaContractTest`](../../app/src/test/java/com/n0wa/gesundme/data/backup/BackupJsonSchemaContractTest.kt) loads this schema and the fixtures, checks Draft 2020-12, compares schema property names with Kotlin `SerialDescriptor` names, and validates fixtures with a test-only Draft 2020-12 subset interpreter.

A version 1 DTO encode must satisfy the schema. Valid fixtures must round-trip through the codec. Valid fixtures must also pass the current `BackupValidator`.

## Examples

The valid fixtures are the version 1 examples. [`valid-full.json`](fixtures/valid-full.json) is a complete backup with measurements and settings. [`valid-without-settings.json`](fixtures/valid-without-settings.json) omits `settings`. [`valid-empty-history.json`](fixtures/valid-empty-history.json) has an empty `weightEntries` array.

## Fixtures

| File | Meaning |
|---|---|
| [`fixtures/valid-full.json`](fixtures/valid-full.json) | Full backup with measurements and settings |
| [`fixtures/valid-without-settings.json`](fixtures/valid-without-settings.json) | Measurements only |
| [`fixtures/valid-empty-history.json`](fixtures/valid-empty-history.json) | Empty history, no settings |
| [`fixtures/invalid-wrong-format.json`](fixtures/invalid-wrong-format.json) | Wrong `format` |
| [`fixtures/invalid-unsupported-version.json`](fixtures/invalid-unsupported-version.json) | Future `formatVersion` |
| [`fixtures/invalid-settings.json`](fixtures/invalid-settings.json) | Settings outside domain bounds |
| [`fixtures/invalid-measurement.json`](fixtures/invalid-measurement.json) | Non-positive weight |

Fixture timestamps `1704067200000` and `1704096000000` are `2024-01-01T00:00:00Z` and `2024-01-01T08:00:00Z`.
