package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvParsedMeasurement
import com.n0wa.gesundme.domain.backup.CsvValueRowError
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsCsvPreviewComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `preview shows counts interpretation merge default and enabled import`() {
        setSettings(uiState = previewState())

        composeRule.onNodeWithTag("settings_csv_preview").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Total rows: 3").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Valid: 2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Invalid: 0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Duplicates: 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Date column: date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight column: weight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Unit: kg").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Date format: yyyy-MM-dd").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Decimal format: Decimal point").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_mode_merge").performScrollTo().assertIsOn()
        composeRule.onNodeWithTag("settings_csv_import").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("settings_csv_valid_only").assertDoesNotExist()
    }

    @Test
    fun `invalid rows are visible and import stays blocked until valid only`() {
        var validOnly = false
        setSettings(
            uiState = previewState(
                validCount = 1,
                invalidCount = 1,
                duplicateCount = 0,
                canImport = false,
                validOnlyAvailable = true,
                invalidRows = listOf(CsvValueRowError(3, "Date could not be parsed.")),
            ),
            onCsvValidOnlyChange = { validOnly = it },
        )

        composeRule.onNodeWithTag("settings_csv_invalid_rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Row 3: Date could not be parsed.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Skipped rows: 1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_import").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_valid_only").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(validOnly)
    }

    @Test
    fun `duplicate rows are listed separately from invalid rows`() {
        setSettings(
            uiState = previewState(
                invalidCount = 1,
                duplicateCount = 1,
                canImport = false,
                validOnlyAvailable = true,
                invalidRows = listOf(CsvValueRowError(3, "Date could not be parsed.")),
                duplicateRows = listOf(CsvParsedMeasurement(4, 1_704_067_200_000L, 84.6)),
            ),
        )

        composeRule.onNodeWithTag("settings_csv_invalid_rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_duplicate_rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Invalid rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Duplicate rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Row 3: Date could not be parsed.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Row 4").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `replace selection shows destructive copy and confirmation dialog`() {
        var importClicks = 0
        var confirmClicks = 0
        setSettings(
            uiState = previewState(
                mode = ImportMode.Replace,
                replaceDialogVisible = true,
            ),
            onCsvImportClickAction = { importClicks += 1 },
            onConfirmCsvReplace = { confirmClicks += 1 },
        )

        composeRule.onAllNodesWithText("Replace removes your current weight history.").assertCountEquals(2)
        composeRule.onNodeWithTag("settings_csv_replace_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Replace weight history?").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_replace_confirm_ok").performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirmClicks)
        assertEquals(0, importClicks)
    }

    @Test
    fun `all invalid preview keeps import disabled`() {
        setSettings(
            uiState = previewState(
                validCount = 0,
                invalidCount = 2,
                duplicateCount = 0,
                canImport = false,
                validOnlyAvailable = false,
                invalidRows = listOf(
                    CsvValueRowError(2, "Date could not be parsed."),
                    CsvValueRowError(3, "Weight must be greater than 0."),
                ),
            ),
        )

        composeRule.onNodeWithTag("settings_csv_import").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_valid_only").assertDoesNotExist()
    }

    private fun setSettings(
        uiState: SettingsUiState,
        onCsvValidOnlyChange: (Boolean) -> Unit = {},
        onCsvImportClickAction: () -> Unit = {},
        onConfirmCsvReplace: () -> Unit = {},
    ) {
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
                    onCsvValidOnlyChange = onCsvValidOnlyChange,
                    onCsvImportActionClick = onCsvImportClickAction,
                    onConfirmCsvReplace = onConfirmCsvReplace,
                )
            }
        }
    }

    private fun previewState(
        validCount: Int = 2,
        invalidCount: Int = 0,
        duplicateCount: Int = 1,
        canImport: Boolean = true,
        validOnlyAvailable: Boolean = false,
        invalidRows: List<CsvValueRowError> = emptyList(),
        duplicateRows: List<CsvParsedMeasurement> = listOf(CsvParsedMeasurement(3, 1_704_067_200_000L, 84.6)),
        mode: ImportMode = ImportMode.Merge,
        replaceDialogVisible: Boolean = false,
    ): SettingsUiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
        csvImportStatus = CsvImportUiStatus.PreviewReady,
        csvPreview = CsvPreviewUiState(
            totalSourceRows = validCount + invalidCount + duplicateCount,
            validCount = validCount,
            invalidCount = invalidCount,
            duplicateCount = duplicateCount,
            earliestTimestampEpochMillis = 1_704_067_200_000L,
            latestTimestampEpochMillis = 1_704_153_600_000L,
            columns = listOf("date", "weight"),
            dateColumn = 0,
            weightColumn = 1,
            unitColumn = null,
            timeColumn = null,
            defaultUnit = CsvWeightUnit.KG,
            delimiter = CsvDelimiter.COMMA,
            dateFormat = CsvDateFormat.ISO,
            decimalFormat = CsvDecimalFormat.DOT,
            invalidRows = invalidRows,
            duplicateRows = duplicateRows,
            validOnly = false,
            validOnlyAvailable = validOnlyAvailable,
            canImport = canImport,
            mergeDuplicatesSkipped = duplicateCount,
            replaceDuplicatesSkipped = duplicateCount,
        ),
        csvImportMode = mode,
        csvReplaceDialogVisible = replaceDialogVisible,
    )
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
