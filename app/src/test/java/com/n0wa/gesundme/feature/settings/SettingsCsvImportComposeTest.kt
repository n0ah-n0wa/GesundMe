package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.n0wa.gesundme.domain.backup.CsvImportSummary
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsCsvImportComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `csv import summary shows separate duplicate and skipped counts`() {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                        csvImportStatus = CsvImportUiStatus.ImportComplete,
                        csvImportSummary = CsvImportSummary(
                            mode = ImportMode.Merge,
                            added = 2,
                            inputDuplicatesSkipped = 1,
                            existingDuplicatesSkipped = 3,
                            skippedInvalidRows = 4,
                            replacedDeleted = 0,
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

        composeRule.onNodeWithTag("settings_csv_import_summary").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Added: 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Input duplicates skipped: 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Existing duplicates skipped: 3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Invalid rows skipped: 4").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Replaced/deleted: 0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CSV import does not change settings.").performScrollTo().assertIsDisplayed()
    }
}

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
