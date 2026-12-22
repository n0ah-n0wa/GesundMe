package com.n0wa.gesundme.feature.weightentry.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

private val wheelItemHeight = 48.dp
private const val WHEEL_VISIBLE_COUNT = 5

@Composable
fun DatePickerDialog(
    selectedDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
) {
    var selection by remember(selectedDateMillis, today, zoneId) {
        mutableStateOf(DateWheelSelection.fromEpochMillis(selectedDateMillis, zoneId, today))
    }
    val canConfirm = !selection.isAfter(today)

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("date_picker_dialog"),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "Select Date",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DateWheelColumn(
                        label = "Day",
                        values = (1..selection.daysInMonth()).map { it.toString() },
                        selectedIndex = selection.day - 1,
                        enabled = true,
                        canGoPrevious = selection.day > 1,
                        canGoNext = selection.toLocalDate().isBefore(today) &&
                            selection.day < selection.daysInMonth(),
                        testTag = "date_wheel_day",
                        onSelectedIndexChange = { index ->
                            selection = selection.withDay(index + 1, today)
                        },
                        modifier = Modifier.weight(0.8f),
                    )
                    DateWheelColumn(
                        label = "Month",
                        values = (1..12).map { DateWheelSelection.monthLabel(it, locale) },
                        selectedIndex = selection.month - 1,
                        enabled = true,
                        canGoPrevious = selection.month > 1,
                        canGoNext = selection.year < today.year || selection.month < today.monthValue,
                        testTag = "date_wheel_month",
                        onSelectedIndexChange = { index ->
                            selection = selection.withMonth(index + 1, today)
                        },
                        modifier = Modifier.weight(1.4f),
                    )
                    DateWheelColumn(
                        label = "Year",
                        values = ((today.year - 100)..today.year).map { it.toString() },
                        selectedIndex = selection.year - (today.year - 100),
                        enabled = true,
                        canGoPrevious = selection.year > today.year - 100,
                        canGoNext = selection.year < today.year,
                        testTag = "date_wheel_year",
                        onSelectedIndexChange = { index ->
                            selection = selection.withYear(today.year - 100 + index, today)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("date_picker_cancel"),
                    ) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            if (canConfirm) {
                                onDateSelected(selection.toStartOfDayMillis(zoneId))
                                onDismiss()
                            }
                        },
                        enabled = canConfirm,
                        modifier = Modifier.testTag("date_picker_confirm"),
                    ) {
                        Text("Confirm")
                    }
                }
            }
        }
    }
}

@Composable
private fun DateWheelColumn(
    label: String,
    values: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    testTag: String,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeIndex = selectedIndex.coerceIn(0, (values.size - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    LaunchedEffect(safeIndex, values.size) {
        if (values.isNotEmpty()) {
            listState.scrollToItem(safeIndex)
        }
    }

    LaunchedEffect(listState, values) {
        snapshotFlow { listState.isScrollInProgress to centeredIndex(listState) }
            .distinctUntilChanged()
            .collect { (scrolling, centered) ->
                if (!scrolling && centered in values.indices && centered != safeIndex) {
                    onSelectedIndexChange(centered)
                }
            }
    }

    Column(
        modifier = modifier.testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { onSelectedIndexChange((safeIndex - 1).coerceAtLeast(0)) },
            enabled = enabled && canGoPrevious,
            modifier = Modifier
                .testTag("${testTag}_previous")
                .semantics { contentDescription = "Previous $label" },
        ) {
            Text("▲")
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(wheelItemHeight * WHEEL_VISIBLE_COUNT),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelItemHeight)
                    .background(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                    ),
            )
            LazyColumn(
                state = listState,
                flingBehavior = flingBehavior,
                contentPadding = PaddingValues(vertical = wheelItemHeight * 2),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(wheelItemHeight * WHEEL_VISIBLE_COUNT)
                    .semantics { contentDescription = "$label wheel" },
            ) {
                itemsIndexed(values) { index, value ->
                    val selected = index == safeIndex
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(wheelItemHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value,
                            textAlign = TextAlign.Center,
                            style = if (selected) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .alpha(if (selected) 1f else 0.55f)
                                .then(
                                    if (selected) {
                                        Modifier.testTag("${testTag}_value")
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }
        TextButton(
            onClick = { onSelectedIndexChange((safeIndex + 1).coerceAtMost(values.lastIndex)) },
            enabled = enabled && canGoNext,
            modifier = Modifier
                .testTag("${testTag}_next")
                .semantics { contentDescription = "Next $label" },
        ) {
            Text("▼")
        }
    }
}

private fun centeredIndex(listState: androidx.compose.foundation.lazy.LazyListState): Int {
    val layoutInfo = listState.layoutInfo
    val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    return layoutInfo.visibleItemsInfo.minByOrNull { item ->
        abs((item.offset + item.size / 2) - viewportCenter)
    }?.index ?: listState.firstVisibleItemIndex
}
