# ADR-0004: Local persistence and offline operation

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

The app records weight history and a small set of user settings. The current product has no account, remote API, or sync client. Data must survive process death on the device.

## Decision / current implementation

GesundMe stores data locally and operates without a network dependency.

- Weight entries use Room database `gesundme_database`, version `1`, table `weight_entries`.
- Schema export is enabled. The checked-in schema is `app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json`.
- The database builder does not call `fallbackToDestructiveMigration`.
- `Migration1To2` exists as an unregistered placeholder. Database version remains 1, so no migration runs.
- Settings use Preferences DataStore named `user_settings`.
- Reminder delivery also uses a separate SharedPreferences file, `weight_reminder_delivery`, for the last notified local date. That store is not the settings DataStore. See [ADR-0006](ADR-0006-inexact-daily-reminder-scheduling.md).
- Repository interfaces live in `domain`. Implementations live in `data` and are bound by Hilt.
- There is no backend client, account model, or sync worker in `app/src/main`.

Canonical units are defined in [ADR-0003](ADR-0003-canonical-measurement-storage.md). In-app JSON backup and CSV import move files through the document picker. They are not a sync client. Android backup of this local data is a separate, unresolved policy. See [ADR-0009](ADR-0009-android-backup-and-user-data-privacy.md).

## Alternatives considered

- Local Room and DataStore only. This is the current implementation.
- A backend or cloud sync that replicates entries across devices.
- Storing settings only in SharedPreferences, which the reminder delivery path already uses for one key, but not for user settings.

## Trade-offs and consequences

- Local Room and DataStore are acceptable for the MVP because the product has no account or sync client, and the manifest declares no `INTERNET` permission.
- The app can create, edit, delete, and chart entries without an app-owned network client.
- There is no multi-device history implemented by the app. Uninstalling the app, or a platform backup restore, is outside the app's own sync logic.
- Absence of an `INTERNET` permission does not mean data cannot leave the device. See [ADR-0009](ADR-0009-android-backup-and-user-data-privacy.md).
- Room version 1 means existing databases are opened as version 1. There is no checked-in upgrade path from an older schema because no older exported schema exists.
- DataStore reads legacy `weight_unit` when `measurement_system` is missing, so older preference files can still load.

## Failure modes / limitations

- A future entity change without an exported schema and an explicit migration could make upgrades fail. Destructive fallback is not configured.
- Room and DataStore are not encrypted by the app. The privacy lock only gates the UI. See [ADR-0009](ADR-0009-android-backup-and-user-data-privacy.md).
- `allowBackup` is true, so local data may leave the device through Android backup or device transfer. That is not an app-level sync feature, and it is not disabled by the current XML rules.

## Revisit conditions

Revisit if the product adds accounts, multi-device sync, or a Room schema change. A schema change needs a new exported JSON file, an explicit migration, and a preservation test. Do not add `fallbackToDestructiveMigration` to make an upgrade succeed.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/local/entity/WeightEntryEntity.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/entity/WeightEntryEntity.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt)
- [`app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt`](../../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt)
- [`app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json`](../../../app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json)
- [`app/src/main/java/com/n0wa/gesundme/data/local/migrations/Migration1To2.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/migrations/Migration1To2.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/data/local/RoomPersistenceAuditTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/local/RoomPersistenceAuditTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/data/repository/WeightRepositoryImplTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/repository/WeightRepositoryImplTest.kt)
