package com.n0wa.gesundme.presentation.screens.add_edit_weight

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.presentation.components.DatePickerDialog
import com.n0wa.gesundme.presentation.components.TimeInputField
import com.n0wa.gesundme.presentation.util.DateFormatter
import com.n0wa.gesundme.presentation.viewmodel.AddEditWeightViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditWeightScreen(
    onBackClick: () -> Unit,
    entryId: Long? = null,
    viewModel: AddEditWeightViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    if (entryId != null && !uiState.isEditMode) {
        viewModel.loadEntryForEdit(entryId)
    }

    // Navigate back after showing success message in edit mode
    LaunchedEffect(uiState.successMessage) {
        if (uiState.successMessage != null && uiState.isEditMode) {
            delay(1500) // Show success message for 1.5 seconds
            // Set refresh flag before navigating back
            onBackClick()
        }
    }

    Scaffold(
        topBar = {
            androidx.compose.material3.TopAppBar(
                title = { Text(if (uiState.isEditMode) "Edit Weight" else "Add Weight") },
                navigationIcon = {
                    TextButton(onClick = onBackClick) {
                        Text("Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        AddEditWeightScreenContent(
            uiState = uiState,
            onWeightChange = viewModel::updateWeight,
            onDateChange = viewModel::updateDate,
            onTimeStringChange = viewModel::updateTimeString,
            onShowDatePicker = viewModel::showDatePicker,
            onSaveClick = {
                if (uiState.isEditMode) {
                    viewModel.saveEntry()
                } else {
                    viewModel.saveEntry()
                    onBackClick()
                }
            },
            onCancelClick = onBackClick,
            modifier = Modifier.padding(paddingValues)
        )
        
        // Date Picker Dialog
        if (uiState.showDatePicker) {
            DatePickerDialog(
                selectedDateMillis = uiState.selectedDateMillis,
                onDateSelected = viewModel::updateDate,
                onDismiss = viewModel::hideDatePicker
            )
        }
    }
}

@Composable
private fun AddEditWeightScreenContent(
    uiState: AddEditWeightUiState,
    onWeightChange: (String) -> Unit,
    onDateChange: (Long) -> Unit,
    onTimeStringChange: (String) -> Unit,
    onShowDatePicker: () -> Unit,
    onSaveClick: () -> Unit,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            // Weight Input
            WeightInputCard(
                weight = uiState.weight,
                unit = uiState.userSettings?.weightUnit,
                onWeightChange = onWeightChange
            )

            // Date Picker Card
            DatePickerCard(
                selectedDateMillis = uiState.selectedDateMillis,
                onDateClick = onShowDatePicker
            )

            // Time Input Card
            TimeInputCard(
                timeString = uiState.timeString,
                onTimeStringChange = onTimeStringChange,
                validationError = uiState.timeValidationError
            )

            // Buttons Row
            if (uiState.isEditMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TextButton(
                        onClick = onCancelClick,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onSaveClick,
                        modifier = Modifier.weight(1f),
                        enabled = uiState.isSaveEnabled && !uiState.isLoading
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.height(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Save changes")
                        }
                    }
                }
            } else {
                Button(
                    onClick = onSaveClick,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = uiState.isSaveEnabled && !uiState.isLoading
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Save")
                    }
                }
            }

            // Success Message
            uiState.successMessage?.let { success ->
                Text(
                    text = success,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // Error Message
            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun WeightInputCard(
    weight: String,
    unit: WeightUnit?,
    onWeightChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Weight",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = weight,
                onValueChange = onWeightChange,
                label = { Text("Weight (${unit?.name ?: WeightUnit.KG.name})") },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
        }
    }
}

@Composable
private fun DatePickerCard(
    selectedDateMillis: Long,
    onDateClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDateClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Date",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = DateFormatter.formatDateShort(selectedDateMillis),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun TimeInputCard(
    timeString: String,
    onTimeStringChange: (String) -> Unit,
    validationError: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Time",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            TimeInputField(
                timeString = timeString,
                onTimeChange = onTimeStringChange,
                errorMessage = validationError,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}


