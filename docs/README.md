# GesundMe documentation

GesundMe is a single-module Android weight tracker. The Gradle project contains only `:app`. Source inside that module is organized by `app`, `navigation`, `feature`, `core`, `domain`, `data`, and `di` packages.

These documents describe the current implementation. They do not describe planned features such as nutrition, workouts, Health Connect, accounts, or cloud sync.

## Backup format

- [Backup JSON format](backup/README.md) — Draft 2020-12 schema, fixtures, and version 1 unknown-key and future-version semantics.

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
