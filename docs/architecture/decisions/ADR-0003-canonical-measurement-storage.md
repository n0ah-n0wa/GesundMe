# ADR-0003: Canonical measurement storage

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

The UI can show weight in kilograms or pounds and height in centimetres or feet and inches. Stored history must keep one meaning when the display system changes. BMI and statistics are calculated from stored values, not from the current display unit.

## Decision / current implementation

Canonical storage is independent of the selected display system.

- Weight is stored as kilograms in `WeightEntry.weightKg` and `WeightEntryEntity.weightKg`. Room affinity is `REAL`.
- Height is stored as integer centimetres in `UserSettings.heightCm` and DataStore key `height_cm`. Accepted height is 1 through 300 cm.
- Timestamps are Unix epoch milliseconds. See [ADR-0005](ADR-0005-time-and-statistics-range-semantics.md).
- `MeasurementSystem` is the display and input system. `METRIC` displays kilograms and centimetres. `IMPERIAL` displays pounds and feet/inches.
- Conversion constants and helpers live in `MeasurementConversions`: `2.2046226218` pounds per kilogram, `2.54` centimetres per inch, 12 inches per foot, and 1 display decimal place.
- Display conversion happens at the input and presentation boundary. `WeightFormatter` converts kilograms for display. `AddEditWeightViewModel` converts a changed displayed weight to kilograms once before save.
- Saving an unchanged displayed edit keeps the original kilograms, so one-decimal rounding cannot rewrite storage.
- Switching Metric/Imperial does not rewrite stored entries or canonical height.
- `UserSettings` still has `weightUnit`, but the mapper derives it from `measurementSystem` on read and writes `measurementSystem.toWeightUnit()`. The authoritative display preference is `measurement_system`.

BMI uses canonical kilograms and centimetres: latest weight in the selected range divided by `(heightCm / 100)²`. Changing only the display system does not change BMI. See [ADR-0005](ADR-0005-time-and-statistics-range-semantics.md).

## Alternatives considered

- Store the number the user typed, plus the unit that was selected at entry time.
- Store kilograms and centimetres, and convert only for display and input. This is the current implementation.
- Store pounds and inches as the canonical units.

## Trade-offs and consequences

- Canonical kilograms and centimetres are acceptable for the MVP because the only stored measurements are weight and height, and the UI already converts at the display boundary.
- History remains comparable after a unit switch.
- Every screen that shows weight must convert from kilograms. A missed conversion would display the stored number under the wrong unit label.
- `Float` storage and one-decimal display mean the displayed value can differ slightly from the stored kilogram value. The edit path avoids rewriting storage when the displayed value is unchanged.
- Imperial height display rounds inches to one decimal. Saving a changed imperial height converts feet and inches back to integer centimetres.

## Failure modes / limitations

- A future screen that writes the display number directly into `weightKg` would corrupt history. The current add/edit path converts first.
- Height outside 1–300 cm is rejected by the settings form. Invalid or non-positive stored height makes BMI unavailable.
- Legacy DataStore key `weight_unit` is still written. An older build that reads only that key would see `KG` or `LBS`, not the newer `measurement_system` key.

## Revisit conditions

Revisit if the product adds a third unit system, stores body measurements other than weight and height, or needs more precision than `Float` kilograms. Do not change canonical units without a data migration and tests that existing rows keep their meaning.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/domain/measurement/MeasurementConversions.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/measurement/MeasurementConversions.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/model/WeightEntry.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/model/WeightEntry.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/model/UserSettings.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/model/UserSettings.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/model/MeasurementSystem.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/model/MeasurementSystem.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/datastore/UserPreferencesMapper.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/design/format/WeightFormatter.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/design/format/WeightFormatter.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/measurement/HeightSettingsForm.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/measurement/HeightSettingsForm.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/characterization/CanonicalStorageCharacterizationTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/characterization/CanonicalStorageCharacterizationTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementConversionsTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/domain/measurement/MeasurementConversionsTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/domain/measurement/HeightSettingsFormTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/domain/measurement/HeightSettingsFormTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/weightentry/AddEditWeightViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/settings/SettingsViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt)
