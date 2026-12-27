package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsScreenComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `metric settings show kg and cm while imperial settings show lb and feet inches`() {
        var form by mutableStateOf(
            HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC),
        )

        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = form.toUiState(),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = { system -> form = form.switchSystem(system) },
                    onHeightInputChange = { form = form.updateMetricInput(it) },
                    onHeightFeetInputChange = { form = form.updateFeetInput(it) },
                    onHeightInchesInputChange = { form = form.updateInchesInput(it) },
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Measurement System").assertIsDisplayed()
        composeRule.onNodeWithText("Metric").assertIsDisplayed()
        composeRule.onNodeWithText("Imperial").assertIsDisplayed()
        composeRule.onNodeWithText("Weight is shown in kg and height in cm.").assertIsDisplayed()
        composeRule.onNodeWithTag("height_cm_input").assertIsDisplayed()
        composeRule.onNodeWithText("Used for BMI calculation. Enter height in centimetres.").assertIsDisplayed()

        composeRule.onNodeWithTag("measurement_system_imperial").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Weight is shown in lb and height in feet and inches.").assertIsDisplayed()
        composeRule.onNodeWithTag("height_feet_input").assertIsDisplayed()
        composeRule.onNodeWithTag("height_inches_input").assertIsDisplayed()
        composeRule.onNodeWithText("Used for BMI calculation. Enter height in feet and inches.").assertIsDisplayed()
        composeRule.onNodeWithTag("height_cm_input").assertDoesNotExist()
    }

    @Test
    fun `imperial invalid inches show a system specific validation error`() {
        var form by mutableStateOf(
            HeightSettingsForm.fromCanonical(170, MeasurementSystem.IMPERIAL)
                .updateInchesInput("x"),
        )

        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = form.toUiState(errorMessage = form.liveErrorMessage()),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = { system -> form = form.switchSystem(system) },
                    onHeightInputChange = { form = form.updateMetricInput(it) },
                    onHeightFeetInputChange = { form = form.updateFeetInput(it) },
                    onHeightInchesInputChange = { form = form.updateInchesInput(it) },
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onAllNodesWithText(HeightSettingsForm.IMPERIAL_INVALID_ERROR)[0].assertIsDisplayed()
        composeRule.onNodeWithTag("height_inches_input").assertIsDisplayed()
    }

    @Test
    fun `data and backup section exposes a single export backup action`() {
        var exportClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState(),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onExportBackupClick = { exportClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithText("Data & Backup").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Export backup").assertCountEquals(1)
        composeRule.onNodeWithTag("settings_export_backup").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(1, exportClicks)
    }

    @Test
    fun `export progress success and error are rendered from state`() {
        var uiState by mutableStateOf(
            HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState()
                .copy(backupExportStatus = BackupExportUiStatus.Exporting),
        )
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = uiState,
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onExportBackupClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_export_backup").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_backup_progress").performScrollTo().assertIsDisplayed()

        uiState = uiState.copy(
            backupExportStatus = BackupExportUiStatus.Success,
            backupExportSuccessMessage = "Backup exported",
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_backup_success").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Backup exported").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_export_backup").assertIsEnabled()

        uiState = uiState.copy(
            backupExportStatus = BackupExportUiStatus.Error,
            backupExportSuccessMessage = null,
            backupExportErrorMessage = "Could not write the backup file.",
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_backup_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Could not write the backup file.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_backup_success").assertDoesNotExist()
    }

    @Test
    fun `data and backup section exposes a restore action and preview summary`() {
        var restoreClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PreviewReady,
                        backupRestorePreview = com.n0wa.gesundme.domain.backup.BackupRestorePreview(
                            formatVersion = 1,
                            createdAtEpochMillis = 1_704_067_200_000L,
                            entryCount = 2,
                            earliestTimestampEpochMillis = 1_704_067_200_000L,
                            latestTimestampEpochMillis = 1_704_096_000_000L,
                            settingsPresent = true,
                            warningCount = 1,
                            duplicateCount = 1,
                        ),
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onRestoreBackupClick = { restoreClicks += 1 },
                )
            }
        }

        composeRule.onAllNodesWithText("Restore from backup").assertCountEquals(1)
        composeRule.onNodeWithTag("settings_restore_backup").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_backup_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Format version: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Weight entries: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Settings included: yes").assertIsDisplayed()
        composeRule.onNodeWithText("Warnings: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Duplicates: 1").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_mode_merge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_settings").performScrollTo().assertIsDisplayed()
        org.junit.Assert.assertEquals(1, restoreClicks)
    }

    @Test
    fun `restore preview defaults to merge and keeps settings restore off`() {
        var selectedMode = com.n0wa.gesundme.domain.backup.ImportMode.Merge
        var restoreSettings = false
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PreviewReady,
                        backupRestorePreview = previewFixture(settingsPresent = true, entryCount = 2),
                        backupRestoreMode = selectedMode,
                        backupRestoreSettings = restoreSettings,
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onRestoreModeChange = { selectedMode = it },
                    onRestoreSettingsChange = { restoreSettings = it },
                )
            }
        }

        composeRule.onNodeWithTag("settings_restore_mode_merge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Duplicates skipped: 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Restore settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_settings").assertIsEnabled()
        composeRule.onNodeWithTag("settings_restore_mode_replace").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(com.n0wa.gesundme.domain.backup.ImportMode.Replace, selectedMode)
        composeRule.onNodeWithTag("settings_restore_settings").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(restoreSettings)
    }

    @Test
    fun `missing backup settings disable the settings restore checkbox`() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PreviewReady,
                        backupRestorePreview = previewFixture(settingsPresent = false, entryCount = 1),
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_restore_settings").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("This backup does not include settings.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `replace import shows a confirmation dialog and empty backup warning`() {
        var confirmClicks = 0
        var cancelClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PreviewReady,
                        backupRestorePreview = previewFixture(settingsPresent = true, entryCount = 0),
                        backupRestoreMode = com.n0wa.gesundme.domain.backup.ImportMode.Replace,
                        backupRestoreReplaceDialogVisible = true,
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onConfirmRestoreReplace = { confirmClicks += 1 },
                    onDismissRestoreReplace = { cancelClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithTag("settings_replace_confirm_dialog").assertIsDisplayed()
        composeRule.onAllNodesWithText("Replace removes your current weight history.").assertCountEquals(2)
        composeRule.onAllNodesWithText("This backup has no measurements, so Replace will make your history empty.")
            .assertCountEquals(2)
        composeRule.onAllNodesWithText("Weight history and settings are saved separately.").assertCountEquals(2)
        composeRule.onNodeWithTag("settings_replace_confirm_cancel").performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(1, cancelClicks)
        org.junit.Assert.assertEquals(0, confirmClicks)
    }

    @Test
    fun `import in progress disables restore actions and shows progress`() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.Importing,
                        backupRestorePreview = previewFixture(settingsPresent = true, entryCount = 2),
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_restore_import_progress").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_backup").assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_restore_import").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_export_backup").assertIsNotEnabled()
    }

    @Test
    fun `import summary shows committed counts and settings restore result`() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.ImportComplete,
                        backupRestoreSummary = com.n0wa.gesundme.domain.backup.BackupImportSummary(
                            mode = com.n0wa.gesundme.domain.backup.ImportMode.Replace,
                            added = 2,
                            duplicatesSkipped = 1,
                            replacedDeleted = 3,
                            settingsRestoreAttempted = true,
                            settingsRestored = true,
                        ),
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_import_summary").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Added: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Duplicates skipped: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Replaced/deleted: 3").assertIsDisplayed()
        composeRule.onNodeWithText("Settings restored: yes").assertIsDisplayed()
    }

    @Test
    fun `partial settings failure is shown with a retry action`() {
        var retryClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PartialSettingsFailure,
                        backupRestoreSummary = com.n0wa.gesundme.domain.backup.BackupImportSummary(
                            mode = com.n0wa.gesundme.domain.backup.ImportMode.Merge,
                            added = 2,
                            duplicatesSkipped = 0,
                            replacedDeleted = 0,
                            settingsRestoreAttempted = true,
                            settingsRestored = false,
                        ),
                        backupRestoreErrorMessage = "Weight history was imported, but settings were not restored.",
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onRetrySettingsRestoreClick = { retryClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithText("Weight history was imported, but settings were not restored.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Added: 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Settings restored: no").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_retry_settings_restore").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(1, retryClicks)
    }

    @Test
    fun `partial replace settings failure offers settings retry instead of another replace`() {
        var importClicks = 0
        var retryClicks = 0
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.PartialSettingsFailure,
                        backupRestoreMode = com.n0wa.gesundme.domain.backup.ImportMode.Replace,
                        backupRestoreSummary = com.n0wa.gesundme.domain.backup.BackupImportSummary(
                            mode = com.n0wa.gesundme.domain.backup.ImportMode.Replace,
                            added = 2,
                            duplicatesSkipped = 0,
                            replacedDeleted = 3,
                            settingsRestoreAttempted = true,
                            settingsRestored = false,
                        ),
                        backupRestoreErrorMessage = "Weight history was imported, but settings were not restored.",
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                    onRestoreImportClick = { importClicks += 1 },
                    onRetrySettingsRestoreClick = { retryClicks += 1 },
                )
            }
        }

        composeRule.onNodeWithText("Weight history was imported, but settings were not restored.")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Replaced/deleted: 3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Settings restored: no").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_restore_import").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_replace_confirm_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_retry_settings_restore").performScrollTo().performClick()
        composeRule.waitForIdle()
        org.junit.Assert.assertEquals(1, retryClicks)
        org.junit.Assert.assertEquals(0, importClicks)
    }

    @Test
    fun `restore blocking error is shown without a preview`() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        backupRestoreStatus = BackupRestoreUiStatus.Error,
                        backupRestoreErrorMessage = "This backup file is larger than 10 MiB.",
                    ),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = {},
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = {},
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = {},
                    onSaveClick = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_restore_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("This backup file is larger than 10 MiB.").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_backup_preview").assertDoesNotExist()
    }
}

private fun previewFixture(settingsPresent: Boolean, entryCount: Int) = com.n0wa.gesundme.domain.backup.BackupRestorePreview(
    formatVersion = 1,
    createdAtEpochMillis = 1_704_067_200_000L,
    entryCount = entryCount,
    earliestTimestampEpochMillis = if (entryCount == 0) null else 1_704_067_200_000L,
    latestTimestampEpochMillis = if (entryCount == 0) null else 1_704_096_000_000L,
    settingsPresent = settingsPresent,
    warningCount = 1,
    duplicateCount = 1,
    mergeDuplicatesSkipped = 1,
    replaceDuplicatesSkipped = 1,
    existingEntryCount = 3,
)

private fun HeightSettingsForm.toUiState(errorMessage: String? = liveErrorMessage()): SettingsUiState = SettingsUiState(
    measurementSystem = measurementSystem,
    weightUnit = measurementSystem.toWeightUnit(),
    heightCm = canonicalHeightCm,
    heightInput = metricInput,
    heightFeetInput = feetInput,
    heightInchesInput = inchesInput,
    errorMessage = errorMessage,
    isSaveEnabled = isSaveEnabled(),
)
