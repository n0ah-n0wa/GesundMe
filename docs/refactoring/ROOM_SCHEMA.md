# Room schema history

**Database:** `GesundMeDatabase`  
**Current version:** `1`  
**Export location:** `app/schemas/com.n0wa.gesundme.data.local.db.GesundMeDatabase/`  
**Captured from:** Room 2.6.1 + KSP `2.0.21-1.0.28` compile output, not a hand-written snapshot.

## Version 1 snapshot

`1.json` is the generated schema for the current `WeightEntryEntity`:

- Table: `weight_entries`
- Columns: `id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL`, `timestamp INTEGER NOT NULL`, `weightKg REAL NOT NULL`
- Primary key: `id`, auto-generated
- Index: non-unique `index_weight_entries_timestamp` on `timestamp`

Canonical storage is unchanged: weight remains kilograms in `weightKg`; timestamps remain Unix epoch milliseconds.

`Migration1To2.kt` is an empty package placeholder. It is not referenced by `GesundMeDatabase` or `DatabaseModule`. Database version was not incremented. No destructive migration fallback is configured.

Adding a DAO query does not by itself require a schema version bump.

## Rules for future schema changes

1. Keep `exportSchema = true` and the KSP `room.schemaLocation` pointing at `app/schemas`.
2. After any entity, index, table, or database-version change, compile so Room writes a new generated JSON file such as `2.json`. Never hand-edit or invent a schema snapshot.
3. Commit every generated version file. Do not delete older snapshots.
4. If the entity schema changed, add an explicit migration from the actual previous checked-in schema. Do not increment the version only to add queries.
5. Never use `fallbackToDestructiveMigration()` or any other destructive fallback to make an upgrade succeed.
6. Add migration tests that:
   - create a database from the previous exported schema;
   - insert representative rows with nontrivial IDs, timestamps, and kilogram weights;
   - run the real migration;
   - assert that IDs, timestamps, canonical values, and row counts are preserved.
7. For migration tests, expose `app/schemas` as an androidTest asset directory and use Room `MigrationTestHelper`. Do not validate migrations by uninstalling the app or clearing user data.
8. Keep weight in kilograms and height in centimetres. A display-unit change is not a Room schema change.
