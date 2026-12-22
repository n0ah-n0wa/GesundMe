# ADR-0005: Time and statistics range semantics

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

Statistics depend on which entries belong to a selected period, and on which earlier entries form the comparison period. Those boundaries must be local-calendar aware. Stored timestamps are epoch milliseconds, so the query range has to include an entry saved at the current instant without using a `23:59:59.999` end.

## Decision / current implementation

Period boundaries are calculated by `DateTimeRangeCalculator` with `ClockProvider`. Production time uses `Instant.now()` and `ZoneId.systemDefault()` at evaluation time. Ranges are half-open: `[startInclusive, endExclusive)`.

DAO and repository period queries use the same half-open bounds: `timestamp >= startInclusive AND timestamp < endExclusive`.

### Predefined periods

| Period | Current range | Previous range |
|---|---|---|
| Day | Start of the current local day through now, queried as `[start, now + 1 ms)` | The previous full local calendar day |
| Week | Rolling 7 days ending at now: start is now minus 7 days in the current zone | The same 7-day duration immediately before the current start |
| Month | Rolling 1 calendar month ending at now | The same 1-month duration immediately before the current start |
| 6 months | Rolling 6 calendar months ending at now | The same 6-month duration immediately before the current start |
| Year | Rolling 1 calendar year ending at now | The same 1-year duration immediately before the current start |
| Max | All stored entries, from the epoch through `Long.MAX_VALUE` | None. Max has no previous-period comparison |

Week, month, 6 months, and year are rolling periods ending at the current instant. They are not "this calendar week" or "this calendar month to date".

### Custom range

A custom range uses inclusive local dates. It is converted to `[start of the start date, start of the day after the end date)`.

The previous comparison range has the same number of local calendar days and ends on the day before the custom start. For 5 December through 20 December, the previous range is 19 November through 4 December.

Custom ranges reject an end date before the start date, and an end date after today.

### Statistics formulas

`CalculateStatisticsUseCase` computes every metric in canonical kilograms.

- Empty current range: min, max, average, BMI, weight change, and total change are all `null`. Null means unavailable, not zero.
- Entries are ordered by timestamp, then id.
- Min, max, and average use `weightKg`.
- BMI uses the latest chronological entry in the selected range and the stored height: `latestWeightKg / (heightCm / 100)²`. BMI is null when height is not positive.
- Weight change, labeled in the UI as change versus the previous period, is current average minus previous average. It is null when the previous entry list is null or empty.
- Total change is latest chronological weight minus earliest chronological weight. It is null when the current range has fewer than two entries.

Display conversion of these kilogram results happens later in `WeightFormatter`. Changing Metric/Imperial does not change the kilogram formulas.

### Timezone and daylight saving

Local-day boundaries use `LocalDate.atStartOfDay(zoneId)`. A local day is not always 24 hours. In `America/New_York`, 8 March 2026 is a 23-hour local day and 1 November 2026 is a 25-hour local day. Both still end at the next local midnight.

Rolling week, month, 6-month, and year starts use `ZonedDateTime.minusDays`, `minusMonths`, or `minusYears`, so the subtraction follows the zone rules rather than a fixed millisecond duration.

The previous range ends where the current range starts. The ranges are adjacent and do not overlap.

## Alternatives considered

- Calendar-to-date periods, such as the current month from the first of the month.
- Rolling periods ending at now. This is the current implementation for week, month, 6 months, and year.
- Inclusive end timestamps at `23:59:59.999`.
- Half-open ranges ending at the next local midnight, or at `now + 1 ms` when the range ends at the current instant. This is the current query model.
- Index or insertion-order statistics that ignore timestamps.

## Trade-offs and consequences

- These range rules are acceptable for the MVP because they are deterministic, half-open, and covered by fixed-clock tests, including DST boundaries.
- A Day view at noon includes only entries from local midnight through now. Its comparison range is the whole previous local day, so the two ranges have different lengths.
- Rolling month is not the same as "this month". On 20 December, Month starts one calendar month earlier, not on 1 December.
- Max includes every stored entry and shows no previous-period change.
- `now + 1 ms` includes an entry whose timestamp equals now, because the DAO end bound is exclusive.
- Statistics use `java.time` and `ClockProvider`. Entry validation still combines date and time with `java.util.Calendar.getInstance()` and rejects a timestamp after `System.currentTimeMillis()`. Both are local-time checks, but they are separate implementations.

## Failure modes / limitations

- If the device timezone changes, later range calculations use the new `ZoneId.systemDefault()`. Already stored epoch timestamps do not change. An entry can move to a different local date after a timezone change.
- A stale statistics load must not overwrite a newer range. `StatisticsViewModel` uses `flatMapLatest` so a new selection cancels the previous stream.
- Custom UI rejects future end dates. The calculator also rejects them.

## Revisit conditions

Revisit if the product wants calendar-to-date periods, a previous Day range that is also partial, or a comparison formula other than average minus average. Any change needs updated range tests, including DST cases. Do not change half-open query bounds without updating the DAO contract.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/time/TimeConversions.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/time/TimeConversions.kt)
- [`app/src/main/java/com/n0wa/gesundme/core/time/SystemClockProvider.kt`](../../../app/src/main/java/com/n0wa/gesundme/core/time/SystemClockProvider.kt)
- [`app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt`](../../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCase.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCase.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt)
- [`app/src/main/java/com/n0wa/gesundme/domain/usecase/ValidateWeightEntryUseCase.kt`](../../../app/src/main/java/com/n0wa/gesundme/domain/usecase/ValidateWeightEntryUseCase.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/CustomRangeDatesTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/CustomRangeDatesTest.kt)
