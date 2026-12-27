package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsCsvMappingComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `csv import action is visible and launches the picker`() {
        var csvClicks = 0
        setSettings(onCsvImportClick = { csvClicks += 1 })

        composeRule.onNodeWithTag("settings_import_csv").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, csvClicks)
        composeRule.onNodeWithText("Import measurements from CSV").assertIsDisplayed()
    }

    @Test
    fun `mapping ui shows suggested columns and blocks confirmation without a unit`() {
        var confirmed = 0
        var selectedUnit: CsvWeightUnit? = null
        setSettings(
            uiState = mappingState(
                defaultUnit = null,
                canConfirmMapping = false,
            ),
            onCsvDefaultUnitChange = { selectedUnit = it },
            onConfirmCsvMappingClick = { confirmed += 1 },
        )

        composeRule.onNodeWithTag("settings_csv_mapping").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Date column: date").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Weight column: weight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_confirm_mapping").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_unit_kg").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(CsvWeightUnit.KG, selectedUnit)
        assertEquals(0, confirmed)
    }

    @Test
    fun `ambiguous date and decimal selectors are shown`() {
        setSettings(
            uiState = mappingState(
                defaultUnit = CsvWeightUnit.KG,
                canConfirmMapping = false,
                dateFormatRequired = true,
                decimalFormatRequired = true,
            ),
        )

        composeRule.onNodeWithTag("settings_csv_date_format_us").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_date_format_day_month").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_decimal_dot").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_decimal_comma").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_confirm_mapping").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `confirm mapping is enabled after required choices and does not show import`() {
        var confirmed = 0
        setSettings(
            uiState = mappingState(
                defaultUnit = CsvWeightUnit.KG,
                canConfirmMapping = true,
            ),
            onConfirmCsvMappingClick = { confirmed += 1 },
        )

        composeRule.onNodeWithTag("settings_csv_confirm_mapping").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1, confirmed)
        composeRule.onNodeWithText("Import CSV").assertDoesNotExist()
    }

    private fun setSettings(
        uiState: SettingsUiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState(),
        onCsvImportClick: () -> Unit = {},
        onCsvDefaultUnitChange: (CsvWeightUnit) -> Unit = {},
        onConfirmCsvMappingClick: () -> Unit = {},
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
                    onCsvImportClick = onCsvImportClick,
                    onCsvDefaultUnitChange = onCsvDefaultUnitChange,
                    onConfirmCsvMappingClick = onConfirmCsvMappingClick,
                )
            }
        }
    }

    private fun mappingState(
        defaultUnit: CsvWeightUnit?,
        canConfirmMapping: Boolean,
        dateFormatRequired: Boolean = false,
        decimalFormatRequired: Boolean = false,
    ): SettingsUiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
        csvImportStatus = CsvImportUiStatus.Mapping,
        csvMapping = CsvMappingUiState(
            columns = listOf("date", "weight"),
            dateColumn = 0,
            weightColumn = 1,
            unitColumn = null,
            timeColumn = null,
            defaultUnit = defaultUnit,
            unitHint = null,
            unitRequired = defaultUnit == null,
            delimiter = null,
            delimiterCandidates = emptyList(),
            dateFormat = null,
            decimalFormat = null,
            dateFormatRequired = dateFormatRequired,
            decimalFormatRequired = decimalFormatRequired,
            dateFormatCandidates = if (dateFormatRequired) {
                listOf(CsvDateFormat.US, CsvDateFormat.DAY_MONTH)
            } else {
                emptyList()
            },
            decimalFormatCandidates = if (decimalFormatRequired) {
                listOf(CsvDecimalFormat.DOT, CsvDecimalFormat.COMMA)
            } else {
                emptyList()
            },
            mappingConfirmed = false,
            canConfirmMapping = canConfirmMapping,
        ),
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
