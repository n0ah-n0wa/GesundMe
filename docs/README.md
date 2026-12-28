# GesundMe documentation

GesundMe is a single-module Android weight tracker. The Gradle project contains only `:app`. Source inside that module is organized by `app`, `navigation`, `feature`, `core`, `domain`, `data`, and `di` packages.

These documents describe the current implementation. They do not describe planned features such as nutrition, workouts, Health Connect, accounts, or cloud sync.

## Backup and CSV import

- [User guide](backup/user-guide.md) — JSON export and restore, CSV preparation, Merge versus Replace, and unencrypted files.
- [Backup JSON format](backup/README.md) — Draft 2020-12 schema, fixtures, and version 1 unknown-key and future-version semantics.
- [Backup, restore, and CSV import](engineering/backup-restore-and-csv-import.md) — schema versioning, import architecture, CSV semantics, Room transactions, and DataStore partial failure.
- [Manual device checklist](backup/manual-device-checklist.md) — physical-device checks. All listed device items are pending until they are actually run.

In-app file backup is separate from Android Auto Backup. See [privacy and backup](engineering/privacy-and-backup.md).

## Architecture

- [Architecture overview](architecture/overview.md) — system context, diagrams, Hilt wiring, feature and core ownership, and the main runtime flows.
- [Package map](architecture/package-map.md) — package responsibilities, important files, dependency rules, and tests.
- [Architecture decision records](architecture/decisions/README.md) — current implementation decisions and the unresolved backup policy.

## Historical refactoring notes

These files record earlier refactoring work. They are not the current architecture guide.

- [Baseline](refactoring/BASELINE.md)
- [Room schema notes](refactoring/ROOM_SCHEMA.md)
- [Final QA report](refactoring/FINAL_QA_REPORT.md)

## Source of truth

When a document and the code disagree, the code, manifest, Gradle files, tests, and exported Room schema win. Start with:

- [`settings.gradle.kts`](../settings.gradle.kts)
- [`app/src/main/AndroidManifest.xml`](../app/src/main/AndroidManifest.xml)
- [`app/src/main/java/com/n0wa/gesundme/`](../app/src/main/java/com/n0wa/gesundme/)
