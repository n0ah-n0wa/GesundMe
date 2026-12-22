# Time, statistics, and charts

This document records the current time, range, statistics, and chart rules. It is an implementation guide, not a generic charting overview.

Related architecture notes: [ADR-0005](../architecture/decisions/ADR-0005-time-and-statistics-range-semantics.md), [ADR-0007](../architecture/decisions/ADR-0007-chart-time-domain-and-axis-scaling.md), [architecture overview](../architecture/overview.md), [data and measurements](data-and-measurements.md).

Chart tests in this repository are JVM and Robolectric tests. They do not record a visual result on a physical device.

## Time model

### Clock

[`ClockProvider`](../../app/src/main/java/com/n0wa/gesundme/core/time/ClockProvider.kt) supplies `instant()`, `zoneId()`, and `epochMillis()`.

Production uses [`SystemClockProvider`](../../app/src/main/java/com/n0wa/gesundme/core/time/SystemClockProvider.kt):

- `instant()` returns `Instant.now()`.
- `zoneId()` returns `ZoneId.systemDefault()` on every call.

Hilt provides that clock as a singleton in [`TimeModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/TimeModule.kt). Tests inject [`FixedClockProvider`](../../app/src/test/java/com/n0wa/gesundme/testing/FixedClockProvider.kt).

The zone is resolved at evaluation time so a later timezone change is visible to the next range calculation. The singleton clock does not cache a zone from construction. [`ClockProvider`](../../app/src/main/java/com/n0wa/gesundme/core/time/ClockProvider.kt) states that production implementations must follow this rule.

### Persistence

Stored weight timestamps are Unix epoch milliseconds. [`TimeConversions`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeConversions.kt) converts those values to and from `Instant`, `LocalDate`, and `LocalDateTime`. Persistence does not store a local date, a zone id, or a formatted string.

### Half-open ranges

[`TimeRange`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt) is `[startInclusive, endExclusive)`.

- `contains(instant)` is true when the instant is not before `startInclusive` and is before `endExclusive`.
- `endExclusive` may equal `startInclusive`. It must not be before `startInclusive`.
- Local-date ranges end at the start of the following local date. They do not end at `23:59:59.999`.

DAO period queries use the same contract:

```sql
timestamp >= :startInclusive AND timestamp < :endExclusive
```

See [`WeightEntryDao.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt). [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt) checks that an entry at `startInclusive` is included and an entry at `endExclusive` is excluded.

### Local date to instant

[`TimeConversions.startOfLocalDate`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeConversions.kt) converts a `LocalDate` with `date.atStartOfDay(zoneId).toInstant()`.

[`TimeRange.ofLocalDates`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt) then builds:

```text
[start of startDateInclusive, start of the day after endDateInclusive)
```

A one-day range for 15 June 2026 in `Europe/Berlin` therefore includes local midnight on 15 June and excludes local midnight on 16 June. [`TimeRangeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt) covers that midnight boundary and an inclusive multi-day span that ends at the following local midnight.

### Ranges that end at now

A range that should include the current instant cannot use `endExclusive = now`, because the DAO end bound is exclusive. [`DateTimeRangeCalculator.endingAtNow`](../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt) uses:

```text
endExclusive = now + 1 ms
```

That includes an entry stored at `now` without a `23:59:59.999` end. [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt) covers the midnight Day case, where `endExclusive` is `midnight + 1 ms`.

### DST and timezone changes

Local-day length is not always 24 hours. [`TimeRangeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt) records:

| Local date | Zone | Duration | End |
|---|---|---|---|
| 8 March 2026 | `America/New_York` | 23 hours | start of 9 March |
| 1 November 2026 | `America/New_York` | 25 hours | start of 2 November |

Both days still end at the next local midnight. [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt) also checks that previous ranges stay adjacent and non-overlapping across those DST dates.

`TimeConversions.startOfLocalDate` uses `LocalDate.atStartOfDay(zoneId)`. In `java.time`, that is the earliest valid local time on that date: usually midnight, or the first valid time after a DST gap that affects the start of the day. An overlapping local time uses the earlier offset. This repository has no dedicated test for a skipped or repeated midnight. The tested DST cases are the 23-hour and 25-hour New York days above.

Rolling Week, Month, 6 Months, and Year starts use `ZonedDateTime.minusDays`, `minusMonths`, or `minusYears`. The subtraction follows zone and calendar rules. It is not a fixed millisecond duration.

If the device timezone changes:

- Later `ClockProvider.zoneId()` calls return the new system zone.
- Already stored epoch timestamps do not change.
- An entry can move to a different local date after that change.
- [`WeightChart`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt) reads `ZoneId.systemDefault()` once with `remember { ZoneId.systemDefault() }`. Axis labels keep that zone until the chart leaves composition. Range queries use `ClockProvider` and pick up the zone on the next calculation.

## Statistics ranges

[`DateTimeRangeCalculator`](../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt) owns the period boundaries. [`StatisticsViewModel`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt) starts on `TimePeriod.MONTH`.

Week, Month, 6 Months, and Year are rolling periods that end at now. They are not "this calendar week" or "this calendar month to date". On 20 December, Month starts one calendar month earlier, not on 1 December.

Previous ranges are immediately adjacent and non-overlapping: the previous `endExclusive` equals the current `startInclusive`.

### Predefined periods

| Period | Current range | Previous range |
|---|---|---|
| Day | `[start of the current local day, now + 1 ms)` | The previous full local calendar day: `[start of yesterday, start of today)` |
| Week | `[now minus 7 local days, now + 1 ms)` | The same 7-day duration immediately before the current start |
| Month | `[now minus 1 calendar month, now + 1 ms)` | The same 1-month duration immediately before the current start |
| 6 Months | `[now minus 6 calendar months, now + 1 ms)` | The same 6-month duration immediately before the current start |
| Year | `[now minus 1 calendar year, now + 1 ms)` | The same 1-year duration immediately before the current start |
| Max | `[Instant.EPOCH, Instant.ofEpochMilli(Long.MAX_VALUE))` | None |

Day at noon therefore includes only entries from local midnight through now. Its comparison range is the whole previous local day, so the two ranges have different lengths. [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt) covers midnight Day, month-end rolling starts, leap day, year end, Max with no previous range, and Week previous duration.

Month-end rolling uses calendar months. On 31 March 2026 at 12:00 in `Europe/Berlin`, Month starts on 28 February 2026 at 12:00. On 31 March 2024, it starts on 29 February 2024.

### Custom range

The UI treats both dates as inclusive local dates. [`CustomDateRangeDialog`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/CustomDateRangeDialog.kt) uses a Material 3 date-range picker. Picker millis are UTC midnight values. [`CustomRangeDates`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/CustomRangeDates.kt) converts those millis with `ZoneOffset.UTC` so the displayed calendar day matches the `LocalDate` later passed to the calculator.

[`DateTimeRangeCalculator.custom`](../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt) converts a valid pair to:

```text
current  = [start of startDate, start of the day after endDate)
previous = the immediately preceding local dates of equal date count
```

The date count is `ChronoUnit.DAYS.between(startDate, endDate) + 1`. For 5 December through 20 December, the previous range is 19 November through 4 December. A one-day custom range for 20 December compares against 19 December.

### Invalid custom-range cases

The dialog and the calculator reject different sets of cases.

| Case | Dialog | Calculator / ViewModel |
|---|---|---|
| Missing start or end date | `Select both a start date and an end date.` Confirm stays disabled | Not submitted |
| End date before start date | `End date must not be before the start date.` | `END_BEFORE_START`; ViewModel message `Custom range end date must not be before the start date` |
| End date after today | `Custom range cannot end in the future.` | `FUTURE_END_DATE`; ViewModel message `Custom range cannot end in the future` |
| Start date after today | Same future message as an end date after today | Not a separate calculator reason. A start after today with end on or after start also makes the end date future |

The picker also makes dates after today unselectable. Cancel leaves the previous period unchanged. Confirm is required before a custom range is applied. See [`StatisticsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsScreenComposeTest.kt) and [`CustomRangeDatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/CustomRangeDatesTest.kt).

## Statistics query and update

```mermaid
sequenceDiagram
    participant Screen as StatisticsScreen
    participant VM as StatisticsViewModel
    participant Calc as DateTimeRangeCalculator
    participant Weights as GetWeightsForPeriodUseCase
    participant Settings as GetUserSettingsUseCase
    participant Stats as CalculateStatisticsUseCase
    participant Chart as WeightChart

    Screen->>VM: selectPeriod or selectCustomRange
    VM->>Calc: predefined or custom
    alt custom range is invalid
        Calc-->>VM: Invalid reason
        VM-->>Screen: errorMessage, no statistics
    else range is valid
        Calc-->>VM: current and previous TimeRange
        VM->>Weights: current half-open epoch bounds
        VM->>Weights: previous half-open epoch bounds, if any
        VM->>Settings: getUserSettings()
        Weights-->>VM: entries
        Settings-->>VM: UserSettings
        VM->>Stats: entries, settings, previous entries or null
        Stats-->>VM: WeightStatistics
        VM-->>Screen: StatisticsUiState
        Screen->>Chart: entries, statistics, settings, selectedRange
    end
```

A new selection increments `refreshId` and uses `flatMapLatest`, so a stale load cannot overwrite a newer range. [`StatisticsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt) covers delayed Month cancellation, rapid period changes, and custom-range replacement.

Max passes `previousPeriodEntries = null` into [`CalculateStatisticsUseCase`](../../app/src/main/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCase.kt). Other periods pass the previous-range list, which may be empty.

The ViewModel sorts displayed entries by timestamp, then id. The DAO returns period rows ordered by timestamp descending; the ViewModel reorders them for the screen and chart.

## Statistics formulas

All formulas run in canonical kilograms. Display conversion happens later in [`WeightFormatter`](../../app/src/main/java/com/n0wa/gesundme/core/design/format/WeightFormatter.kt). Changing Metric/Imperial does not change the kilogram results. BMI uses stored `heightCm`.

Entries are ordered by timestamp, then id, before latest/earliest selection.

| Metric | Formula | Null when |
|---|---|---|
| `minWeight` | minimum `weightKg` in the selected range | selected range is empty |
| `maxWeight` | maximum `weightKg` in the selected range | selected range is empty |
| `averageWeight` | arithmetic mean of selected-range `weightKg` | selected range is empty |
| `bmi` | `latestWeightKg / (heightCm / 100)²` using the latest chronological entry | selected range is empty, or `heightCm` is not positive |
| `weightChange` | selected-range average minus previous-range average | selected range is empty, previous list is null, or previous list is empty |
| `totalChange` | latest chronological `weightKg` minus earliest chronological `weightKg` | selected range has fewer than two entries |

Null means unavailable. The statistics cards show `N/A` for a null metric. They do not show `0`.

Additional rules verified by [`CalculateStatisticsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt):

- BMI uses the latest entry, not the average.
- Unsorted input is ordered before BMI and `totalChange`.
- Same-timestamp entries break the chronological tie by id. The higher id is later.
- Two identical weights still produce `totalChange = 0` when two entries exist.
- A single entry has min, max, average, and BMI, and has no `totalChange`.
- Imperial display settings leave the kilogram statistics unchanged.

The UI labels `weightChange` as "Change vs Previous Period" and `totalChange` as "Total Change".

## Chart implementation

[`WeightChart`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt) renders nothing when `entries` is empty. [`StatisticsScreen`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsScreen.kt) then shows `No data for chart` in a 300 dp card. An empty selected range also shows `No measurements in this period`.

### Elapsed-time X coordinates

[`ChartTimeCoordinates`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinates.kt) builds the chart model:

1. Sort entries by timestamp, then id.
2. Use the earliest timestamp as `baseTimestamp`.
3. Set `elapsedMillis = timestamp - baseTimestamp`.
4. Set `x = elapsedMillis / 86_400_000.0` as `Float` days.
5. Set `y` to the display-unit weight from `WeightFormatter.displayWeightValue`.
6. Keep `entryId`, `timestamp`, and canonical `weightKg` on every point.

X is elapsed time, not list index. Two entries one day apart differ by `1` on X. Two entries four days apart differ by `4`. [`ChartTimeCoordinatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinatesTest.kt) checks that spacing, same-day morning/evening points, multi-month gaps, and that imperial conversion changes Y without changing X.

### Same-time and multiple entries

Multiple entries on the same local day remain separate points when their timestamps differ. Morning and evening entries on 15 June 2026 sit at X `0` and `0.5`.

Duplicate timestamps share the same X. They remain distinct records because each point keeps `entryId` and `timestamp`. Near-identical timestamps one millisecond apart also remain distinct records. Because X is a `Float` day offset, extremely close timestamps can still render at the same X. Selection still uses entry id.

The line chart connects points in chronological order. Duplicate-X points occupy the same horizontal position.

### Y-axis scale

[`ChartYAxisScale`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScale.kt) computes bounds in the active display unit. Metric and imperial charts share the same step rules. The scale includes point Y values and, when present, the display-unit average.

Rules, in order:

1. Drop non-finite values. If none remain, use bounds `0` to `10`.
2. Let `dataRange = dataMax - dataMin`.
3. If `dataRange < 10`, expand around the midpoint to a minimum visual range of `10`. `MIN_VISUAL_RANGE` is `10`.
4. Add padding of 10 percent of the expanded range, and at least `0.5`.
5. If every data value is `>= 0` and the padded minimum is below `0`, clamp the padded minimum to `0`.
6. Choose the tick step:
   - `10` when `dataRange >= 40` or the padded range is `>= 40`
   - `2.5` when `dataRange > 0` and `dataRange <= 4`
   - otherwise `5`
7. Floor the padded minimum and ceil the padded maximum to that step.
8. Keep the axis strictly outside the data minimum and maximum when needed, still clamped at `0` for non-negative data.
9. If the resulting span is still below `10`, raise the maximum to at least `axisMin + 10`, ceiled to the step.

[`ChartYAxisScaleTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt) covers a 92–96 kg range that does not start at zero, a narrow range that stays padded, a wide range that uses step `10`, identical values that keep a usable span, imperial pounds, and non-negative ordinary body-weight ranges.

#### Data-focused axis trade-off

The Y axis follows the visible data. It does not necessarily start at zero. That makes small weight changes easier to read. It can also make those changes look larger than they would on a zero baseline. The minimum visual range of 10 limits that exaggeration for nearly flat data. Users should read the numeric tick labels, not only the slope of the line.

### Locale-aware tick formatting

Y-axis labels use `Locale.getDefault()`:

- A tick within `1e-4` of an integer is formatted as that integer, with no decimal separator.
- Any other tick uses one fraction digit and the locale decimal separator.

[`ChartYAxisScaleTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt) checks `90` in US and German locales, `87.5` in the US, and `87,5` in Germany.

X-axis labels also use `Locale.getDefault()`. Hour labels use the locale short time format. Other granularities use locale-aware month and weekday names. The year is included when the first and last points fall in different years.

### X-axis granularity and thinning

[`ChartXAxisLabels`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabels.kt) places ticks on elapsed-day coordinates. A tick can land on a time with no measurement. The formatter maps that X back to a timestamp and formats a real date or time.

| Selected period | Granularity |
|---|---|
| Day | Hour |
| Week | Weekday and date |
| Month | Day and month |
| 6 Months, Year | Month |
| Max, or Custom (`selectedPeriod = null`) | Adaptive from the plotted span in days |

Custom ranges pass `selectedPeriod = null` because [`ChartCard`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsScreen.kt) sets `selectedPeriod` only for a predefined selection.

Adaptive Max/Custom rules:

| Span in days | Granularity |
|---|---|
| `< 1.5` | Hour |
| `< 10` | Weekday and date |
| `< 45` | Day and month |
| otherwise | Month |

If the span is below `0.0001` days, the axis uses the single first-point timestamp.

Otherwise the generator:

1. Collects aligned candidate timestamps from the first to last point, including the endpoints.
2. Keeps one timestamp per hour, local date, or month bucket, depending on granularity.
3. Keeps a candidate only when its X is within `0.0001` days of `[minX, maxX]`.
4. Falls back to 6 evenly spaced X values when fewer than 2 candidates remain.
5. Thins the list to at most 7 labels. Weekday-date labels prefer up to 7. Other granularities prefer up to 6. Thinning keeps the first and last candidates and samples the interior.

[`ChartXAxisLabelsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabelsTest.kt) covers Day hour labels, Week weekday-date labels, Month day-month labels, Year and Max month labels, short and long Custom spans, year-boundary labels, locale month names, unique labels after thinning, and a single-point date label.

### Average line

The average line is a second Vico series from `minX` to `maxX` at the display-unit average. It is drawn only when `statistics.averageWeight` is non-null and the chart has more than one point. The series uses a lighter primary colour, thickness `2.dp`, and no points. A single-entry chart has no average line.

### Point selection and tooltip

Touch handling uses [`ChartSelection`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelection.kt).

Plot insets in [`WeightChart`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt):

- Chart padding: `16.dp`
- Start inset: padding plus measured start-axis width
- Bottom inset: padding plus measured bottom-axis height
- End and top insets: padding

Selection rules:

1. Ignore the touch when the point list is empty or the container size is not positive.
2. Reject a touch outside the plot rectangle.
3. Choose the nearest point by horizontal pixel distance, then full pixel distance, then timestamp, then id.
4. Keep that point only when the horizontal distance is within `32.dp`. Vertical distance does not reject a selection.
5. A miss clears the current selection.

The tooltip shows `DateFormatter.formatDateShort` and `WeightFormatter.formatWeight`. It prefers a position above the point and is clamped inside the chart with an `8.dp` margin. Tapping the tooltip clears the selection. Dragging updates the selection with the same hit test.

[`ChartSelectionTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelectionTest.kt) covers irregular-point selection, a touch outside the plot, a touch far from every point, plot-relative X mapping, and tooltip clamping. [`WeightChartComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt) covers tap-to-select, tap-another-point, and tap-background clear. Those Compose tests run under Robolectric.

### Selection reset

Selection is stored in `remember(datasetResetKey)`. The reset key is the selected range plus each entry's id, timestamp, and `weightKg`. Changing the range or the dataset therefore drops the tooltip.

`DisposableEffect(datasetResetKey)` also clears selection when the chart leaves composition. Returning to Statistics starts with no tooltip. [`WeightChartComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt) covers reset-key change, dataset replacement, and leave-and-return.

### Scrolling and insets

[`StatisticsScreen`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsScreen.kt) scrolls vertically. Period chips scroll horizontally. The chart card has a fixed height of `300.dp`.

System status, navigation, and bottom-bar insets belong to [`AppRootScaffold`](../../app/src/main/java/com/n0wa/gesundme/navigation/AppRootScaffold.kt). The statistics screen does not re-apply those window insets. Chart touch insets are plot padding and axis measurements, not system-bar insets.

## Known limitations

- Day compares a partial current local day with a full previous local day.
- Rolling Month is not calendar-month-to-date.
- Max has no previous-period comparison.
- Statistics range math uses `java.time` and `ClockProvider`. Entry validation still combines date and time with `java.util.Calendar` and `System.currentTimeMillis()`. Both are local-time checks, and they are separate implementations. See [data and measurements](data-and-measurements.md).
- Chart axis labels cache the system zone at first composition.
- A data-focused Y axis can visually amplify small changes.
- Label density is capped at 7. A long Max range uses month labels.
- Chart selection uses a 32 dp horizontal hit slop after plot insets.
- No physical-device visual validation is recorded for these chart rules.

## Implementation references

- [`ClockProvider.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/ClockProvider.kt)
- [`SystemClockProvider.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/SystemClockProvider.kt)
- [`TimeRange.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeRange.kt)
- [`TimeConversions.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/TimeConversions.kt)
- [`DateTimeRangeCalculator.kt`](../../app/src/main/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculator.kt)
- [`CalculateStatisticsUseCase.kt`](../../app/src/main/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCase.kt)
- [`StatisticsViewModel.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModel.kt)
- [`StatisticsScreen.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/StatisticsScreen.kt)
- [`CustomRangeDates.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/CustomRangeDates.kt)
- [`CustomDateRangeDialog.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/CustomDateRangeDialog.kt)
- [`WeightChart.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt)
- [`ChartTimeCoordinates.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinates.kt)
- [`ChartYAxisScale.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScale.kt)
- [`ChartXAxisLabels.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabels.kt)
- [`ChartSelection.kt`](../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelection.kt)
- [`WeightEntryDao.kt`](../../app/src/main/java/com/n0wa/gesundme/data/local/dao/WeightEntryDao.kt)
- [`AppRootScaffold.kt`](../../app/src/main/java/com/n0wa/gesundme/navigation/AppRootScaffold.kt)
- [`TimeModule.kt`](../../app/src/main/java/com/n0wa/gesundme/di/TimeModule.kt)

## Tests

- [`DateTimeRangeCalculatorTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/DateTimeRangeCalculatorTest.kt)
- [`TimeRangeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/core/time/TimeRangeTest.kt)
- [`CalculateStatisticsUseCaseTest.kt`](../../app/src/test/java/com/n0wa/gesundme/domain/usecase/CalculateStatisticsUseCaseTest.kt)
- [`StatisticsViewModelTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsViewModelTest.kt)
- [`StatisticsScreenComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/StatisticsScreenComposeTest.kt)
- [`CustomRangeDatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/CustomRangeDatesTest.kt)
- [`ChartTimeCoordinatesTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinatesTest.kt)
- [`ChartXAxisLabelsTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabelsTest.kt)
- [`ChartYAxisScaleTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt)
- [`ChartSelectionTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelectionTest.kt)
- [`WeightChartComposeTest.kt`](../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt)
- [`WeightEntryDaoTest.kt`](../../app/src/test/java/com/n0wa/gesundme/data/local/dao/WeightEntryDaoTest.kt)
