package com.n0wa.gesundme.feature.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.n0wa.gesundme.core.design.format.WeightFormatter
import com.n0wa.gesundme.core.design.theme.GesundMeElevation
import com.n0wa.gesundme.core.design.theme.GesundMeSpacing
import com.n0wa.gesundme.core.notification.PermissionHelper
import com.n0wa.gesundme.core.security.BiometricAuthHelper
import com.n0wa.gesundme.domain.backup.BackupImportSummary
import com.n0wa.gesundme.domain.backup.BackupRestorePreview
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.feature.settings.SettingsViewModel
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) {
        when (val ctx = context) {
            is FragmentActivity -> ctx
            else -> null
        }
    }
    var pendingReminderEnabled by remember { mutableStateOf<Boolean?>(null) }
    var pendingPrivacyEnabled by remember { mutableStateOf<Boolean?>(null) }
    var authenticationError by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReminderAvailability()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) {
            viewModel.onBackupExportCancelled()
        } else {
            viewModel.exportBackup(uri.toString())
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            viewModel.onBackupRestoreCancelled()
        } else {
            viewModel.previewBackup(uri.toString())
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            // Permission granted, update reminder state if there was a pending change
            pendingReminderEnabled?.let { enabled ->
                viewModel.updateReminderEnabled(enabled)
                pendingReminderEnabled = null
            }
        } else {
            pendingReminderEnabled = null
            viewModel.reportReminderPermissionDenied()
        }
    }

    // Navigate back after showing success message
    LaunchedEffect(uiState.successMessage) {
        if (uiState.successMessage != null) {
            delay(1500) // Show success message for 1.5 seconds
            // Navigation will be handled by bottom nav, so we don't need to navigate back
        }
    }

    SettingsScreenContent(
        uiState = uiState,
        pendingPrivacyEnabled = pendingPrivacyEnabled,
        authenticationError = authenticationError,
        onMeasurementSystemChange = viewModel::updateMeasurementSystem,
        onHeightInputChange = viewModel::updateHeightInput,
        onHeightFeetInputChange = viewModel::updateHeightFeetInput,
        onHeightInchesInputChange = viewModel::updateHeightInchesInput,
        onReminderEnabledChange = { enabled ->
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Check if permission is already granted
                if (PermissionHelper.hasNotificationPermission(context)) {
                    viewModel.updateReminderEnabled(enabled)
                } else {
                    // Request permission
                    pendingReminderEnabled = enabled
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                // Permission not required (Android < 13) or disabling
                viewModel.updateReminderEnabled(enabled)
            }
        },
        onReminderTimeChange = viewModel::updateReminderTime,
        onPrivacyEnabledChange = { enabled ->
            authenticationError = null
            if (enabled) {
                // Check if activity is available and valid
                if (activity == null) {
                    viewModel.updatePrivacyEnabled(false)
                    authenticationError = "Unable to access activity"
                    return@SettingsScreenContent
                }

                if (activity.isFinishing) {
                    viewModel.updatePrivacyEnabled(false)
                    authenticationError = "Activity is finishing"
                    return@SettingsScreenContent
                }

                // Check if authentication is available
                val isAuthAvailable = try {
                    BiometricAuthHelper.isAuthenticationAvailable(activity)
                } catch (e: Exception) {
                    false
                }

                if (isAuthAvailable) {
                    // Request authentication before enabling privacy
                    // Set pending state so switch shows as enabled while authenticating
                    pendingPrivacyEnabled = enabled
                    try {
                        BiometricAuthHelper.authenticate(
                            activity = activity,
                            title = "Enable Privacy Protection",
                            subtitle = "Authenticate to enable privacy protection for the app",
                            negativeButtonText = "Cancel",
                            onSuccess = {
                                // Authentication successful - enable privacy and auto-save
                                viewModel.updatePrivacyEnabled(true)
                                pendingPrivacyEnabled = null
                                authenticationError = null
                                // Auto-save settings after successful authentication
                                viewModel.saveSettings()
                            },
                            onError = { error ->
                                // Authentication failed - keep privacy disabled
                                viewModel.updatePrivacyEnabled(false)
                                pendingPrivacyEnabled = null
                                authenticationError = error
                            },
                            onCancel = {
                                // User cancelled - keep privacy disabled
                                viewModel.updatePrivacyEnabled(false)
                                pendingPrivacyEnabled = null
                                authenticationError = null
                            },
                        )
                    } catch (e: Exception) {
                        // Exception during authentication setup
                        viewModel.updatePrivacyEnabled(false)
                        pendingPrivacyEnabled = null
                        authenticationError = "Failed to start authentication: ${e.message}"
                    }
                } else {
                    // Authentication not available - keep privacy disabled
                    viewModel.updatePrivacyEnabled(false)
                    pendingPrivacyEnabled = null
                    authenticationError =
                        "No authentication method available. Please set up a screen lock, PIN, pattern, password, or biometric authentication."
                }
            } else {
                // Disabling privacy - no authentication needed
                viewModel.updatePrivacyEnabled(false)
                pendingPrivacyEnabled = null
                authenticationError = null
            }
        },
        onSaveClick = {
            viewModel.saveSettings()
        },
        onExportBackupClick = {
            viewModel.onBackupExportPickerOpened()
            exportLauncher.launch(viewModel.suggestedBackupFileName())
        },
        onRestoreBackupClick = {
            viewModel.onBackupRestorePickerOpened()
            restoreLauncher.launch(arrayOf("application/json", "application/*+json"))
        },
        onRestoreModeChange = viewModel::selectBackupRestoreMode,
        onRestoreSettingsChange = viewModel::setBackupRestoreSettings,
        onRestoreImportClick = viewModel::requestBackupRestoreImport,
        onConfirmRestoreReplace = viewModel::confirmBackupRestoreReplace,
        onDismissRestoreReplace = viewModel::dismissBackupRestoreReplaceDialog,
        onRetrySettingsRestoreClick = viewModel::retryBackupSettingsRestore,
    )
}

@Composable
fun SettingsScreenContent(
    uiState: SettingsUiState,
    pendingPrivacyEnabled: Boolean?,
    authenticationError: String?,
    onMeasurementSystemChange: (MeasurementSystem) -> Unit,
    onHeightInputChange: (String) -> Unit,
    onHeightFeetInputChange: (String) -> Unit,
    onHeightInchesInputChange: (String) -> Unit,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderTimeChange: (Int, Int) -> Unit,
    onPrivacyEnabledChange: (Boolean) -> Unit,
    onSaveClick: () -> Unit,
    onExportBackupClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onRestoreModeChange: (ImportMode) -> Unit = {},
    onRestoreSettingsChange: (Boolean) -> Unit = {},
    onRestoreImportClick: () -> Unit = {},
    onConfirmRestoreReplace: () -> Unit = {},
    onDismissRestoreReplace: () -> Unit = {},
    onRetrySettingsRestoreClick: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(GesundMeSpacing.Medium)
            .verticalScroll(rememberScrollState())
            .testTag("settings_screen"),
        verticalArrangement = Arrangement.spacedBy(GesundMeSpacing.Medium),
    ) {
        if (uiState.isLoading && uiState.measurementSystem == MeasurementSystem.METRIC && uiState.heightCm == 170) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            MeasurementSystemCard(
                selectedSystem = uiState.measurementSystem,
                onSystemSelected = onMeasurementSystemChange,
            )

            HeightInputCard(
                measurementSystem = uiState.measurementSystem,
                heightInput = uiState.heightInput,
                heightFeetInput = uiState.heightFeetInput,
                heightInchesInput = uiState.heightInchesInput,
                errorMessage = uiState.errorMessage,
                onHeightInputChange = onHeightInputChange,
                onHeightFeetInputChange = onHeightFeetInputChange,
                onHeightInchesInputChange = onHeightInchesInputChange,
            )

            // Reminder Settings
            ReminderCard(
                reminderEnabled = uiState.reminderEnabled && !uiState.remindersUnavailable,
                reminderHour = uiState.reminderHour,
                reminderMinute = uiState.reminderMinute,
                reminderStatusMessage = uiState.reminderStatusMessage,
                onReminderEnabledChange = onReminderEnabledChange,
                onReminderTimeChange = onReminderTimeChange,
            )

            // Privacy Settings
            PrivacyCard(
                privacyEnabled = pendingPrivacyEnabled ?: uiState.privacyEnabled,
                onPrivacyEnabledChange = onPrivacyEnabledChange,
            )

            DataBackupCard(
                exportStatus = uiState.backupExportStatus,
                exportSuccessMessage = uiState.backupExportSuccessMessage,
                exportErrorMessage = uiState.backupExportErrorMessage,
                restoreStatus = uiState.backupRestoreStatus,
                restorePreview = uiState.backupRestorePreview,
                restoreErrorMessage = uiState.backupRestoreErrorMessage,
                restoreMode = uiState.backupRestoreMode,
                restoreSettings = uiState.backupRestoreSettings,
                replaceDialogVisible = uiState.backupRestoreReplaceDialogVisible,
                restoreSummary = uiState.backupRestoreSummary,
                onExportBackupClick = onExportBackupClick,
                onRestoreBackupClick = onRestoreBackupClick,
                onRestoreModeChange = onRestoreModeChange,
                onRestoreSettingsChange = onRestoreSettingsChange,
                onRestoreImportClick = onRestoreImportClick,
                onConfirmRestoreReplace = onConfirmRestoreReplace,
                onDismissRestoreReplace = onDismissRestoreReplace,
                onRetrySettingsRestoreClick = onRetrySettingsRestoreClick,
            )

            // Save Button
            Button(
                onClick = onSaveClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GesundMeSpacing.MinTouchTarget),
                enabled = uiState.isSaveEnabled && !uiState.isLoading,
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text("Save Settings")
                }
            }

            // Success Message
            uiState.successMessage?.let { success ->
                Text(
                    text = success,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            // Error Message
            uiState.errorMessage?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            // Authentication Error Message
            authenticationError?.let { error ->
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun MeasurementSystemCard(selectedSystem: MeasurementSystem, onSystemSelected: (MeasurementSystem) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
        ) {
            Text(
                text = "Measurement System",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = measurementSystemHelperText(selectedSystem),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            MeasurementSystem.entries.forEach { system ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = selectedSystem == system,
                            onValueChange = { onSystemSelected(system) },
                            role = Role.RadioButton,
                        )
                        .heightIn(min = GesundMeSpacing.MinTouchTarget)
                        .padding(vertical = GesundMeSpacing.Small)
                        .testTag("measurement_system_${system.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selectedSystem == system,
                        onClick = null,
                    )
                    Spacer(modifier = Modifier.padding(start = 8.dp))
                    Text(
                        text = system.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeightInputCard(
    measurementSystem: MeasurementSystem,
    heightInput: String,
    heightFeetInput: String,
    heightInchesInput: String,
    errorMessage: String?,
    onHeightInputChange: (String) -> Unit,
    onHeightFeetInputChange: (String) -> Unit,
    onHeightInchesInputChange: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
        ) {
            Text(
                text = "Height",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (measurementSystem == MeasurementSystem.METRIC) {
                OutlinedTextField(
                    value = heightInput,
                    onValueChange = onHeightInputChange,
                    label = { Text("Height (cm)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("height_cm_input"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    suffix = { Text("cm") },
                    isError = errorMessage != null,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = heightFeetInput,
                        onValueChange = onHeightFeetInputChange,
                        label = { Text("Feet") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("height_feet_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        suffix = { Text("ft") },
                        isError = errorMessage != null,
                    )
                    OutlinedTextField(
                        value = heightInchesInput,
                        onValueChange = onHeightInchesInputChange,
                        label = { Text("Inches") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("height_inches_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        suffix = { Text("in") },
                        isError = errorMessage != null,
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = heightHelperText(measurementSystem),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private val MeasurementSystem.displayName: String
    get() = when (this) {
        MeasurementSystem.METRIC -> "Metric"
        MeasurementSystem.IMPERIAL -> "Imperial"
    }

private fun measurementSystemHelperText(system: MeasurementSystem): String = when (system) {
    MeasurementSystem.METRIC -> "Weight is shown in ${WeightFormatter.unitLabel(system)} and height in cm."
    MeasurementSystem.IMPERIAL -> "Weight is shown in ${WeightFormatter.unitLabel(system)} and height in feet and inches."
}

private fun heightHelperText(system: MeasurementSystem): String = when (system) {
    MeasurementSystem.METRIC -> "Used for BMI calculation. Enter height in centimetres."
    MeasurementSystem.IMPERIAL -> "Used for BMI calculation. Enter height in feet and inches."
}

@Composable
private fun DataBackupCard(
    exportStatus: BackupExportUiStatus,
    exportSuccessMessage: String?,
    exportErrorMessage: String?,
    restoreStatus: BackupRestoreUiStatus,
    restorePreview: BackupRestorePreview?,
    restoreErrorMessage: String?,
    restoreMode: ImportMode,
    restoreSettings: Boolean,
    replaceDialogVisible: Boolean,
    restoreSummary: BackupImportSummary?,
    onExportBackupClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    onRestoreModeChange: (ImportMode) -> Unit,
    onRestoreSettingsChange: (Boolean) -> Unit,
    onRestoreImportClick: () -> Unit,
    onConfirmRestoreReplace: () -> Unit,
    onDismissRestoreReplace: () -> Unit,
    onRetrySettingsRestoreClick: () -> Unit,
) {
    val restoreBusy = restoreStatus == BackupRestoreUiStatus.Selecting ||
        restoreStatus == BackupRestoreUiStatus.Reading ||
        restoreStatus == BackupRestoreUiStatus.Importing
    val exportEnabled = exportStatus != BackupExportUiStatus.Selecting &&
        exportStatus != BackupExportUiStatus.Exporting &&
        restoreStatus != BackupRestoreUiStatus.Importing
    val restoreEnabled = !restoreBusy
    val importEnabled = restoreStatus == BackupRestoreUiStatus.PreviewReady
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_data_backup"),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
        ) {
            Text(
                text = "Data & Backup",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Backup files contain your personal weight history. Save them in a location you trust.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onExportBackupClick,
                enabled = exportEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GesundMeSpacing.MinTouchTarget)
                    .testTag("settings_export_backup")
                    .semantics { contentDescription = "Export backup" },
            ) {
                Text("Export backup")
            }
            if (exportStatus == BackupExportUiStatus.Exporting) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("settings_backup_progress"),
                )
            }
            exportSuccessMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("settings_backup_success"),
                )
            }
            exportErrorMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("settings_backup_error"),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onRestoreBackupClick,
                enabled = restoreEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GesundMeSpacing.MinTouchTarget)
                    .testTag("settings_restore_backup")
                    .semantics { contentDescription = "Restore from backup" },
            ) {
                Text("Restore from backup")
            }
            if (restoreStatus == BackupRestoreUiStatus.Reading) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("settings_restore_progress"),
                )
            }
            if (restoreStatus == BackupRestoreUiStatus.Importing) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("settings_restore_import_progress"),
                )
            }
            restorePreview?.let { preview ->
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.testTag("settings_backup_preview")) {
                    Text("Format version: ${preview.formatVersion}")
                    Text("Created: ${preview.createdAtEpochMillis.toUtcDate()}")
                    Text("Weight entries: ${preview.entryCount}")
                    Text("Date range: ${preview.dateRangeLabel()}")
                    Text("Settings included: ${if (preview.settingsPresent) "yes" else "no"}")
                    Text("Warnings: ${preview.warningCount}")
                    Text("Duplicates: ${preview.duplicateCount}")
                    Text("Duplicates skipped: ${preview.duplicatesSkipped(restoreMode)}")
                    Spacer(modifier = Modifier.height(8.dp))
                    ImportMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = restoreMode == mode,
                                    onValueChange = { onRestoreModeChange(mode) },
                                    role = Role.RadioButton,
                                )
                                .heightIn(min = GesundMeSpacing.MinTouchTarget)
                                .testTag("settings_restore_mode_${mode.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = restoreMode == mode, onClick = null)
                            Spacer(modifier = Modifier.padding(start = 8.dp))
                            Text(
                                text = if (mode == ImportMode.Merge) {
                                    "Merge with existing history"
                                } else {
                                    "Replace existing history"
                                },
                            )
                        }
                    }
                    Text(
                        text = if (restoreMode == ImportMode.Merge) {
                            "Existing measurements will be kept. Exact duplicates will be skipped."
                        } else {
                            "Replace removes your current weight history."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (restoreMode == ImportMode.Replace && preview.entryCount == 0) {
                        Text(
                            text = "This backup has no measurements, so Replace will make your history empty.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Text(
                        text = "Weight history and settings are saved separately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = GesundMeSpacing.MinTouchTarget),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = restoreSettings && preview.settingsPresent,
                            onCheckedChange = onRestoreSettingsChange,
                            enabled = preview.settingsPresent,
                            modifier = Modifier.testTag("settings_restore_settings"),
                        )
                        Text("Restore settings")
                    }
                    if (!preview.settingsPresent) {
                        Text(
                            text = "This backup does not include settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onRestoreImportClick,
                        enabled = importEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = GesundMeSpacing.MinTouchTarget)
                            .testTag("settings_restore_import")
                            .semantics { contentDescription = "Import backup" },
                    ) {
                        Text("Import backup")
                    }
                }
            }
            restoreSummary?.let { summary ->
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.testTag("settings_import_summary")) {
                    Text("Added: ${summary.added}")
                    Text("Duplicates skipped: ${summary.duplicatesSkipped}")
                    Text("Replaced/deleted: ${summary.replacedDeleted}")
                    Text("Settings restored: ${if (summary.settingsRestored) "yes" else "no"}")
                    Text(
                        text = "Weight history and settings are saved separately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (restoreStatus == BackupRestoreUiStatus.PartialSettingsFailure) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onRetrySettingsRestoreClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GesundMeSpacing.MinTouchTarget)
                        .testTag("settings_retry_settings_restore")
                        .semantics { contentDescription = "Retry settings restore" },
                ) {
                    Text("Retry settings restore")
                }
            }
            restoreErrorMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("settings_restore_error"),
                )
            }
        }
    }

    if (replaceDialogVisible) {
        AlertDialog(
            onDismissRequest = onDismissRestoreReplace,
            modifier = Modifier.testTag("settings_replace_confirm_dialog"),
            title = { Text("Replace weight history?") },
            text = {
                Column {
                    Text("Replace removes your current weight history.")
                    if (restorePreview?.entryCount == 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("This backup has no measurements, so Replace will make your history empty.")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Weight history and settings are saved separately.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmRestoreReplace,
                    modifier = Modifier.testTag("settings_replace_confirm_ok"),
                ) {
                    Text("Replace history")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRestoreReplace,
                    modifier = Modifier.testTag("settings_replace_confirm_cancel"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun BackupRestorePreview.dateRangeLabel(): String {
    val start = earliestTimestampEpochMillis ?: return "none"
    val end = latestTimestampEpochMillis ?: return "none"
    return "${start.toUtcDate()} – ${end.toUtcDate()}"
}

private fun Long.toUtcDate(): String =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)

@Composable
private fun PrivacyCard(privacyEnabled: Boolean, onPrivacyEnabledChange: (Boolean) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Privacy Protection",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Require authentication to access the app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = privacyEnabled,
                    onCheckedChange = onPrivacyEnabledChange,
                )
            }
        }
    }
}

@Composable
private fun ReminderCard(
    reminderEnabled: Boolean,
    reminderHour: Int,
    reminderMinute: Int,
    reminderStatusMessage: String? = null,
    onReminderEnabledChange: (Boolean) -> Unit,
    onReminderTimeChange: (Int, Int) -> Unit,
) {
    var showTimePicker by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        elevation = CardDefaults.cardElevation(defaultElevation = GesundMeElevation.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GesundMeSpacing.Medium),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daily Reminders",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Get notified to enter your weight",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = onReminderEnabledChange,
                )
            }

            reminderStatusMessage?.let { message ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (reminderEnabled) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Reminder Time",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { showTimePicker = true },
                ) {
                    Text(
                        text = String.format(
                            java.util.Locale.getDefault(),
                            "%02d:%02d",
                            reminderHour,
                            reminderMinute,
                        ),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            onTimeSelected = { hour, minute ->
                onReminderTimeChange(hour, minute)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }
}

@Composable
private fun TimePickerDialog(initialHour: Int, initialMinute: Int, onTimeSelected: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var hourText by remember { mutableStateOf(TextFieldValue(initialHour.toString(), TextRange(initialHour.toString().length))) }
    var minuteText by remember { mutableStateOf(TextFieldValue(initialMinute.toString(), TextRange(initialMinute.toString().length))) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Time") },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Hour picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Hour", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { newValue ->
                                // Only allow digits
                                val digitsOnly = newValue.text.filter { it.isDigit() }
                                // Limit to 2 digits
                                val limitedDigits = if (digitsOnly.length > 2) {
                                    digitsOnly.substring(0, 2)
                                } else {
                                    digitsOnly
                                }

                                // Calculate cursor position - always at the end
                                val newCursorPosition = limitedDigits.length

                                hourText = TextFieldValue(
                                    text = limitedDigits,
                                    selection = TextRange(newCursorPosition),
                                )

                                // Clear error when user starts typing
                                if (errorMessage != null) {
                                    errorMessage = null
                                }
                            },
                            modifier = Modifier.width(80.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = errorMessage != null,
                            placeholder = { Text("00") },
                        )
                    }

                    Text(":", style = MaterialTheme.typography.headlineMedium)

                    // Minute picker
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Minute", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = minuteText,
                            onValueChange = { newValue ->
                                // Only allow digits
                                val digitsOnly = newValue.text.filter { it.isDigit() }
                                // Limit to 2 digits
                                val limitedDigits = if (digitsOnly.length > 2) {
                                    digitsOnly.substring(0, 2)
                                } else {
                                    digitsOnly
                                }

                                // Calculate cursor position - always at the end
                                val newCursorPosition = limitedDigits.length

                                minuteText = TextFieldValue(
                                    text = limitedDigits,
                                    selection = TextRange(newCursorPosition),
                                )

                                // Clear error when user starts typing
                                if (errorMessage != null) {
                                    errorMessage = null
                                }
                            },
                            modifier = Modifier.width(80.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = errorMessage != null,
                            placeholder = { Text("00") },
                        )
                    }
                }

                // Error message
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val hourStr = hourText.text
                    val minuteStr = minuteText.text

                    // Validation
                    when {
                        hourStr.isEmpty() || minuteStr.isEmpty() -> {
                            errorMessage = "Please enter a time value in the range from 00:00 to 23:59"
                        }
                        else -> {
                            val hour = hourStr.toIntOrNull()
                            val minute = minuteStr.toIntOrNull()

                            when {
                                hour == null || minute == null -> {
                                    errorMessage = "Please enter a valid time value in the range from 00:00 to 23:59"
                                }
                                hour < 0 || hour > 23 -> {
                                    errorMessage = "Hours must be between 00 and 23"
                                }
                                minute < 0 || minute > 59 -> {
                                    errorMessage = "Minutes must be between 00 and 59"
                                }
                                else -> {
                                    // Valid input - proceed
                                    onTimeSelected(hour, minute)
                                }
                            }
                        }
                    }
                },
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
