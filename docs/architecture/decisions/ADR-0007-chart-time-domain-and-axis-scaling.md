# ADR-0007: Chart time domain and axis scaling

## Status

Current implementation documented; historical decision provenance unknown.

## Date / documentation baseline

Documented against `main` at `a0f8f982752dec7e27f0dee9bb2416537e71ad05` on 22 December 2026. No earlier decision date is recorded in the repository.

## Context

The statistics chart shows weight over time. The current code spaces points by elapsed time rather than list index, and it scales the Y axis from the visible data rather than from zero. The repository does not record a formal review of those choices. Touch selection resolves to an entry id.

## Decision / current implementation

The chart uses elapsed time on X and a data-focused Y axis.

### X coordinates

- Entries are ordered by timestamp, then id.
- X is elapsed days since the first entry timestamp: `(timestamp - baseTimestamp) / 86_400_000`.
- The relative day value is stored as `Float`. Epoch milliseconds stay on the point as `Long` values so selection can still identify the entry if two X values collide.
- Axis ticks are times on that domain, not entry indices. A tick can land on a date with no measurement. The label is formatted from the timestamp that corresponds to that X.

### Sparse X labels

- Labels are thinned to at most 7. Weekday-date labels prefer up to 7; other granularities prefer up to 6.
- Granularity depends on the selected period: Day uses hours, Week uses weekday and date, Month uses day and month, 6 months and Year use month. Max, or a missing period, chooses granularity from the span in days.
- The year is included when the first and last points fall in different years.

### Y axis

Y values are display-unit weights, not raw kilograms, so metric and imperial charts use the same tick rules.

The axis is data-focused. It is not forced to a zero baseline.

- If the data range is smaller than 10 display units, the range is expanded around the midpoint to a minimum visual range of 10.
- Padding is 10 percent of the expanded range, and at least 0.5.
- If all data values are non-negative, the padded minimum is not allowed to go below 0.
- Tick step is 10 when the data range or padded range is at least 40, 2.5 when the data range is greater than 0 and at most 4, otherwise 5.
- Axis bounds are expanded to the chosen step and kept strictly outside the data minimum and maximum when needed.

### Selection

- Touch is mapped through the plot area after axis insets.
- Selection resolves to an entry id. The nearest point is chosen by horizontal pixel distance, then full pixel distance, then timestamp, then id. The touch must also fall within a 32 dp horizontal hit slop of that point.
- The tooltip shows the entry date and the display-unit weight.
- Selection clears when the touch misses, when the dataset or selected range changes, and when the chart leaves composition.

## Alternatives considered

- X as list index `0, 1, 2, ...`. That was the earlier chart model described by the refactoring audit. The current code uses elapsed time.
- X as raw epoch milliseconds converted to `Float`. The current code uses relative days to avoid that precision loss.
- A Y axis that always starts at zero.
- A data-focused Y axis with a minimum visual range. This is the current implementation.

## Trade-offs and consequences

- Elapsed-time X coordinates and a data-focused Y axis are acceptable for the MVP because the chart is a weight-trend view, not a clinical zero-based plot, and the axis rules are unit-tested.
- Gaps between dates are visible. Two entries on the same day sit close together; entries weeks apart sit farther apart.
- A data-focused Y axis makes small changes easier to see. It can also make a small change look larger than it would on a zero baseline. The minimum visual range of 10 limits that exaggeration for nearly flat data.
- Sparse labels keep the axis readable on a phone. Not every entry gets a label.
- Because X is a `Float` day offset, extremely close timestamps can share a rendered X. Selection still keeps entry id and timestamp.

## Failure modes / limitations

- Touch selection depends on plot-area insets and a 32 dp horizontal hit slop. A touch outside the plot, or farther than that slop from the nearest point, clears the selection.
- An empty entry list renders no chart.
- Label density is capped. A long Max range uses month labels and can hide day-level detail.
- The chart does not persist the selected point. Returning to Statistics starts with no tooltip.

## Revisit conditions

Revisit if the product wants a zero baseline, a fixed Y range, a label on every point, or selection that snaps by time rather than by nearest point. Any change needs chart coordinate, label, scale, and selection tests. Do not switch X back to list index without changing those tests.

## Implementation references

- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinates.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinates.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabels.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabels.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScale.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScale.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelection.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelection.kt)
- [`app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt`](../../../app/src/main/java/com/n0wa/gesundme/feature/statistics/component/WeightChart.kt)

## Test references

- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinatesTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartTimeCoordinatesTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabelsTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartXAxisLabelsTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartYAxisScaleTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelectionTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/chart/ChartSelectionTest.kt)
- [`app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt`](../../../app/src/test/java/com/n0wa/gesundme/feature/statistics/component/WeightChartComposeTest.kt)
