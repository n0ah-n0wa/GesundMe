package com.n0wa.gesundme.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.Calendar

enum class DatePickerStep {
    YEAR,
    MONTH,
    DAY
}

@Composable
fun DatePickerDialog(
    selectedDateMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val calendar = Calendar.getInstance().apply {
        timeInMillis = selectedDateMillis
    }
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val currentMonth = Calendar.getInstance().get(Calendar.MONTH)
    val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    
    var selectedYear by remember { mutableIntStateOf(calendar.get(Calendar.YEAR)) }
    var selectedMonth by remember { mutableIntStateOf(calendar.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(calendar.get(Calendar.DAY_OF_MONTH)) }
    var currentStep by remember { mutableStateOf(DatePickerStep.YEAR) }
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Text(
                    text = when (currentStep) {
                        DatePickerStep.YEAR -> "Select Year"
                        DatePickerStep.MONTH -> "Select Month"
                        DatePickerStep.DAY -> "Select Day"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                // Content based on step
                when (currentStep) {
                    DatePickerStep.YEAR -> {
                        YearSelector(
                            selectedYear = selectedYear,
                            currentYear = currentYear,
                            onYearSelected = { year ->
                                selectedYear = year
                                currentStep = DatePickerStep.MONTH
                            }
                        )
                    }
                    DatePickerStep.MONTH -> {
                        MonthSelector(
                            selectedMonth = selectedMonth,
                            selectedYear = selectedYear,
                            currentYear = currentYear,
                            currentMonth = currentMonth,
                            onMonthSelected = { month ->
                                selectedMonth = month
                                currentStep = DatePickerStep.DAY
                            },
                            onBack = { currentStep = DatePickerStep.YEAR }
                        )
                    }
                    DatePickerStep.DAY -> {
                        DaySelector(
                            selectedDay = selectedDay,
                            selectedMonth = selectedMonth,
                            selectedYear = selectedYear,
                            currentYear = currentYear,
                            currentMonth = currentMonth,
                            currentDay = currentDay,
                            onDaySelected = { day ->
                                selectedDay = day
                                val finalCalendar = Calendar.getInstance().apply {
                                    set(selectedYear, selectedMonth, selectedDay, 0, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onDateSelected(finalCalendar.timeInMillis)
                                onDismiss()
                            },
                            onBack = { currentStep = DatePickerStep.MONTH }
                        )
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Cancel button
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun YearSelector(
    selectedYear: Int,
    currentYear: Int,
    onYearSelected: (Int) -> Unit
) {
    // Show years from current year going back 100 years
    val years = (currentYear downTo currentYear - 100).toList()
    
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        items(years) { year ->
            YearItem(
                year = year,
                isSelected = year == selectedYear,
                onClick = { onYearSelected(year) }
            )
        }
    }
}

@Composable
private fun YearItem(
    year: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = year.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun MonthSelector(
    selectedMonth: Int,
    selectedYear: Int,
    currentYear: Int,
    currentMonth: Int,
    onMonthSelected: (Int) -> Unit,
    onBack: () -> Unit
) {
    Column {
        // Back button
        TextButton(onClick = onBack) {
            Text("← Back")
        }
        
        val monthNames = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        ) {
            items(monthNames.size) { monthIndex ->
                // Allow past months and current month
                val isPastMonth = selectedYear < currentYear || 
                    (selectedYear == currentYear && monthIndex <= currentMonth)
                
                MonthItem(
                    monthName = monthNames[monthIndex],
                    monthIndex = monthIndex,
                    isSelected = monthIndex == selectedMonth,
                    isEnabled = isPastMonth,
                    onClick = { if (isPastMonth) onMonthSelected(monthIndex) }
                )
            }
        }
    }
}

@Composable
private fun MonthItem(
    monthName: String,
    monthIndex: Int,
    isSelected: Boolean,
    isEnabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = monthName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isSelected -> MaterialTheme.colorScheme.primary
                !isEnabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
private fun DaySelector(
    selectedDay: Int,
    selectedMonth: Int,
    selectedYear: Int,
    currentYear: Int,
    currentMonth: Int,
    currentDay: Int,
    onDaySelected: (Int) -> Unit,
    onBack: () -> Unit
) {
    Column {
        // Back button
        TextButton(onClick = onBack) {
            Text("← Back")
        }
        
        val calendar = Calendar.getInstance().apply {
            set(selectedYear, selectedMonth, 1)
        }
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val days = (1..daysInMonth).toList()
        
        val isCurrentMonth = selectedYear == currentYear && selectedMonth == currentMonth
        val isPastMonth = selectedYear < currentYear || 
            (selectedYear == currentYear && selectedMonth < currentMonth)
        
        // Calendar grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        ) {
            // Day headers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Days grid
            val firstDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday
            val rows = (daysInMonth + firstDayOfWeek + 6) / 7
            
            Column {
                repeat(rows) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        repeat(7) { col ->
                            val dayIndex = row * 7 + col - firstDayOfWeek
                            val day = if (dayIndex >= 0 && dayIndex < daysInMonth) dayIndex + 1 else null
                            
                            // Determine if day is in the past
                            val isPastDay = when {
                                day == null -> false
                                isPastMonth -> true // All days in past months are past
                                isCurrentMonth -> day <= currentDay // Only days up to today in current month
                                else -> false // Future months (shouldn't happen due to month filtering)
                            }
                            
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .padding(2.dp)
                                    .then(
                                        if (day != null && isPastDay) {
                                            Modifier.clickable {
                                                onDaySelected(day)
                                            }
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (day != null) {
                                    Text(
                                        text = day.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (day == selectedDay) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            day == selectedDay -> MaterialTheme.colorScheme.primary
                                            !isPastDay -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

