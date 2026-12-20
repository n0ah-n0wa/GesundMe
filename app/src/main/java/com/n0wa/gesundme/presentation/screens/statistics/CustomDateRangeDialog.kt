package com.n0wa.gesundme.presentation.screens.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomDateRangeDialog(
    today: LocalDate,
    initialStartDate: LocalDate?,
    initialEndDate: LocalDate?,
    onConfirm: (LocalDate, LocalDate) -> Unit,
    onCancel: () -> Unit
) {
    val todayUtcMillis = CustomRangeDates.localDateToUtcMillis(today)
    val initialStartMillis = initialStartDate?.let(CustomRangeDates::localDateToUtcMillis)
        ?: todayUtcMillis
    val initialEndMillis = initialEndDate?.let(CustomRangeDates::localDateToUtcMillis)
        ?: todayUtcMillis
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartMillis,
        initialSelectedEndDateMillis = initialEndMillis,
        initialDisplayedMonthMillis = initialStartMillis,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                return utcTimeMillis <= todayUtcMillis
            }

            override fun isSelectableYear(year: Int): Boolean {
                return year <= today.year
            }
        }
    )

    val startDate = pickerState.selectedStartDateMillis?.let(CustomRangeDates::utcMillisToLocalDate)
    val endDate = pickerState.selectedEndDateMillis?.let(CustomRangeDates::utcMillisToLocalDate)
    val validationMessage = CustomRangeDates.validationMessage(startDate, endDate, today)
    val canConfirm = validationMessage == null && startDate != null && endDate != null

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("statistics_custom_range_dialog"),
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                DateRangePicker(
                    state = pickerState,
                    title = {
                        Text(
                            text = "Select date range",
                            modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                        )
                    },
                    showModeToggle = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(460.dp)
                )
                validationMessage?.let { message ->
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("statistics_custom_cancel")
                    ) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = {
                            if (canConfirm) {
                                onConfirm(startDate!!, endDate!!)
                            }
                        },
                        enabled = canConfirm,
                        modifier = Modifier.testTag("statistics_custom_confirm")
                    ) {
                        Text("Confirm")
                    }
                }
            }
        }
    }
}
