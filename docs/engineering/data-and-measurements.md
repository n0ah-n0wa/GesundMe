# Data and measurements

This document describes how GesundMe stores weight, height, timestamps, and settings. Display units are a presentation choice. They are not a second storage format.

Related architecture notes: [ADR-0003](../architecture/decisions/ADR-0003-canonical-measurement-storage.md), [ADR-0004](../architecture/decisions/ADR-0004-local-persistence-and-offline-operation.md).

## Canonical invariants

| Value | Canonical storage | Display |
|---|---|---|
| Weight | kilograms, IEEE-754 `Float`, Room `REAL` | kilograms or pounds, 1 decimal place |
| Height | integer centimetres | centimetres, or feet and inches |
| Timestamp | Unix epoch milliseconds | local date and time |

Changing Metric/Imperial must not rewrite stored weight entries or canonical height. The settings form and the weight-entry editor convert only for display, unless the user edits the value.

## Persisted fields

| Field | Type | Canonical unit or meaning | Source | Conversion or validation |
|---|---|---|---|---|
| `weight_entries.id` | INTEGER, autoincrement primary key | Row identity | [`WeightEntryEntity.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/entity/WeightEntryEntity.kt) | `0` means a new row on insert |
| `weight_entries.timestamp` | INTEGER | Unix epoch milliseconds | same | Combined from selected local date and `HH:mm`; future timestamps are rejected |
| `weight_entries.weightKg` | REAL | kilograms | same | Must be finite and greater than 0 |
| `height_cm` | DataStore int | centimetres | [`UserPreferencesMapper.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt) | Integer 1 through 300; default 170 if missing |
| `measurement_system` | DataStore string | `METRIC` or `IMPERIAL` | same | Invalid or missing values fall back to legacy `weight_unit` |
| `weight_unit` | DataStore string | legacy mirror of the measurement system | same | Written as `KG` or `LBS`; not an independent setting |
| `reminder_enabled` | DataStore boolean | reminder preference | same | Default `false` |
| `reminder_hour` | DataStore int | local hour | same | Default `9` |
| `reminder_minute` | DataStore int | local minute | same | Default `0` |
| `privacy_enabled` | DataStore boolean | app-lock preference | same | Default `false` |
| `last_notified_local_date` | SharedPreferences string | ISO local date | [`ReminderDeliveryAndroid.kt`](../../app/src/main/java/com/n0wa/gesundme/core/notification/ReminderDeliveryAndroid.kt) | Parsed with `LocalDate.parse`; invalid values are treated as absent |

## Weight entry model and mapping

[`WeightEntry`](../../app/src/main/java/com/n0wa/gesundme/domain/model/WeightEntry.kt) has `id`, `timestamp`, and `weightKg`.

[`WeightEntryMapper.kt`](../../app/src/main/java/com/n0wa/gesundme/data/mapper/WeightEntryMapper.kt) copies those three fields in both directions. It does not convert units.

## Room schema

[`GesundMeDatabase`](../../app/src/main/java/com/n0wa/gesundme/data/local/db/GesundMeDatabase.kt) is version `1` with `exportSchema = true`.

Generated schema: [`app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json`](../../app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/1.json)

- Table: `weight_entries`
- Columns: `id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL`, `timestamp INTEGER NOT NULL`, `weightKg REAL NOT NULL`
- Index: non-unique `index_weight_entries_timestamp` on `timestamp`
- Identity hash: `4e89482f5fd8878404e73ff65de77207`

The database file name is `gesundme_database`. [`DatabaseModule`](../../app/src/main/java/com/n0wa/gesundme/di/DatabaseModule.kt) builds it with `Room.databaseBuilder` and does not call `fallbackToDestructiveMigration`.

[`Migration1To2`](../../app/src/main/java/com/n0wa/gesundme/data/local/migrations/Migration1To2.kt) is a placeholder object. It is not registered with Room. The schema is still version 1, so no migration runs.

## DAO queries

[`WeightEntryDao`](../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt):

- `insert` uses `OnConflictStrategy.REPLACE` and returns the row id.
- `update` and `delete` operate on an entity. `delete(id)` deletes by id.
- `getAll` returns entries ordered by `timestamp DESC`.
- `getById` returns one entry or null.
- `getByPeriod(startInclusive, endExclusive)` returns rows where `timestamp >= startInclusive AND timestamp < endExclusive`, ordered by `timestamp DESC`.
- `existsInRange(startInclusive, endExclusive)` uses the same half-open bounds.

A timestamp equal to `endExclusive` is outside the range. Period calculation is documented separately from this storage contract; the DAO only applies the bounds it is given.

## Repositories

| Contract | Implementation |
|---|---|
| [`WeightRepository`](../../app/src/main/java/com/n0wa/gesundme/domain/repository/WeightRepository.kt) | [`WeightRepositoryImpl`](../../app/src/main/java/com/n0wa/gesundme/data/repository/WeightRepositoryImpl.kt) |
| [`SettingsRepository`](../../app/src/main/java/com/n0wa/gesundme/domain/repository/SettingsRepository.kt) | [`SettingsRepositoryImpl`](../../app/src/main/java/com/n0wa/gesundme/data/repository/SettingsRepositoryImpl.kt) |

`WeightRepositoryImpl` maps entities to domain models and passes half-open bounds through to the DAO. `SettingsRepositoryImpl` reads and writes through `UserPreferencesDataStore`.

## DataStore keys and compatibility

Preferences DataStore name: `user_settings`. See [`UserPreferencesDataStore.kt`](../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesDataStore.kt).

`measurement_system` and `weight_unit` are synchronized. They are not independent settings.

Read order in `UserPreferencesMapper`:

1. If `measurement_system` is `METRIC` or `IMPERIAL`, use it.
2. Otherwise infer from legacy `weight_unit`: `LBS` means imperial; `KG`, missing, or any other value means metric.

On read, `UserSettings.weightUnit` is derived from the resolved measurement system.

On write, the mapper stores `measurementSystem.name` and also writes `weight_unit` as `KG` or `LBS` from that same system. It writes `settings.measurementSystem`, not a separately chosen `weightUnit`. Height is stored as `height_cm` without conversion or rounding.

The mapper comment says the legacy key is retained as a downgrade path for older builds that read only `weight_unit`.

## Last-notified local date

Reminder delivery stores the last notified local date in SharedPreferences file `weight_reminder_delivery`, key `last_notified_local_date`. Writes use `commit()`. This store is separate from `user_settings`.

## Conversion constants and rounding

From [`MeasurementConversions.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/measurement/MeasurementConversions.kt):

- `POUNDS_PER_KILOGRAM = 2.2046226218`
- `CENTIMETRES_PER_INCH = 2.54`
- `INCHES_PER_FOOT = 12`
- Height bounds: `1` through `300` cm
- Display fraction digits: `1`

Weight conversion:

- Kilograms to pounds: `kilograms * 2.2046226218`
- Pounds to kilograms: `pounds / 2.2046226218`
- Metric display returns kilograms unchanged
- Only finite values greater than 0 are accepted for weight conversion
- Signed kilogram deltas may be zero or negative; non-finite deltas are rejected

Input parsing in [`MeasurementInput.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/measurement/MeasurementInput.kt):

- `,` and `.` are both accepted as the decimal separator
- More than one decimal separator is rejected
- Display formatting uses 1 decimal place
- Locale formatting uses `,` only when the locale decimal separator is `,`; otherwise it uses `.`

## Why display-unit changes must not rewrite storage

A stored kilogram value can display as a one-decimal pound value. Converting that rounded display value back to kilograms can produce a different `Float`. If a unit switch wrote the rounded display value back, history would drift without a real measurement change.

The settings height form keeps `canonicalHeightCm` when the user switches systems and has not edited height. The weight editor reformats the original kilograms when the measurement system changes and the user has not edited the weight field.

## Unchanged imperial edits keep the original Float

When editing an entry, [`AddEditWeightViewModel`](../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt) remembers `editingCanonicalWeightKg`.

On save:

1. Format the original kilograms in the current display system to 1 decimal place.
2. Parse both the entered text and that formatted display value.
3. If the two parsed display numbers are equal, save the original `Float` kilograms.
4. If the user changed the displayed value, convert the new display value to kilograms once and store that result as `Float`.

This is what lets an unchanged imperial edit keep the original canonical kilograms.

## Height feet, inches, and validation

Imperial display converts centimetres to total inches, then normalizes so inches are in `[0, 12)`. Example from the code comment: 5 ft 14 in becomes 6 ft 2 in. Zero feet and zero inches is rejected.

A deliberate imperial height save:

1. Parses feet as an integer `>= 0` and inches as a decimal `>= 0`.
2. Normalizes inches into feet.
3. Converts total inches to centimetres with `* 2.54`.
4. Rounds to the nearest integer with `kotlin.math.round`.
5. Accepts the result only if it is between 1 and 300 cm.

Metric height input keeps digits only and must parse as an integer from 1 through 300.

If height was not edited in the current system, save reuses the existing canonical centimetres, provided that value is still in range.

## Schema evolution rules

The Room schema is still version 1. `Migration1To2` is not a registered migration.

For a future schema change:

1. Keep `exportSchema = true` and the KSP schema location at `app/schemas`.
2. Let Room generate the next JSON snapshot. Do not hand-edit schema files.
3. Keep older snapshots.
4. Add an explicit migration from the previous checked-in schema if the entity schema changed.
5. Do not use `fallbackToDestructiveMigration` or any other destructive fallback.
6. Add a preservation test that opens the previous schema, inserts representative rows, runs the real migration, and checks ids, timestamps, kilogram values, and row counts.
7. A display-unit change is not a Room schema change.

[`docs/refactoring/ROOM_SCHEMA.md`](../refactoring/ROOM_SCHEMA.md) describes the same version-1 rules. It still calls `Migration1To2.kt` an empty package placeholder. The current file is a documented placeholder object, still unregistered.

## Tests

- [`CanonicalStorageCharacterizationTest.kt`](../../app/src/test/java/com/n0wa/gesundme/characterization/CanonicalStorageCharacterizationTest.kt)
- [`MeasurementConversionsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementConversionsTest.kt)
- [`MeasurementInputTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementInputTest.kt)
- [`HeightSettingsFormTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/measurement/HeightSettingsFormTest.kt)
- [`AddEditWeightViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt)
- [`SettingsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
- [`UserPreferencesMapperTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapperTest.kt)
- [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt)
- [`RoomPersistenceAuditTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/RoomPersistenceAuditTest.kt)
- [`WeightRepositoryImplTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/repository/WeightRepositoryImplTest.kt)

Imported JSON and CSV measurements are written through the Room import adapter. Canonical kilograms and epoch milliseconds stay the storage format. See [backup, restore, and CSV import](backup-restore-and-csv-import.md).

This document does not claim that Room, DataStore, or SharedPreferences are encrypted. In-app JSON backups are also unencrypted. Android backup policy is unresolved and is recorded in [ADR-0009](../architecture/decisions/ADR-0009-android-backup-and-user-data-privacy.md).
