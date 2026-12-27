package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.n0wa.gesundme.domain.backup.CsvDateFormat
import com.n0wa.gesundme.domain.backup.CsvDecimalFormat
import com.n0wa.gesundme.domain.backup.CsvDelimiter
import com.n0wa.gesundme.domain.backup.CsvWeightUnit
import com.n0wa.gesundme.domain.backup.ImportMode
import com.n0wa.gesundme.domain.measurement.HeightSettingsForm
import com.n0wa.gesundme.domain.model.MeasurementSystem
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsCsvAccessibilityComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `csv import control exposes talkback label and test tag`() {
        setSettings()

        composeRule.onNodeWithTag("settings_import_csv").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithContentDescription("Import measurements from CSV").assertIsDisplayed()
    }

    @Test
    fun `reading csv disables picker and mapping actions and announces progress`() {
        setSettings(
            uiState = mappingState(
                status = CsvImportUiStatus.Reading,
                canConfirmMapping = true,
                defaultUnit = CsvWeightUnit.KG,
            ),
        )

        composeRule.onNodeWithTag("settings_import_csv").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_progress").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reading CSV file").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_confirm_mapping").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_unit_kg").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `importing csv disables picker and import actions and announces progress`() {
        setSettings(uiState = previewState(status = CsvImportUiStatus.Importing))

        composeRule.onNodeWithTag("settings_import_csv").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_progress").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Importing CSV measurements").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_csv_import").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_csv_mode_replace").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `csv error is visible accessible and actionable`() {
        setSettings(
            uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
                csvImportStatus = CsvImportUiStatus.Error,
                csvImportErrorMessage = "This CSV file is empty. Choose a CSV with a header row and at least one measurement.",
            ),
        )

        composeRule.onNodeWithTag("settings_csv_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "This CSV file is empty. Choose a CSV with a header row and at least one measurement.",
        ).assertIsDisplayed()
        composeRule.onNode(
            SemanticsMatcher("csv error is a polite live region") { node ->
                node.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite
            },
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_import_csv").assertIsEnabled()
    }

    @Test
    fun `mapping and preview follow the csv import button in focus order`() {
        setSettings(uiState = mappingState())

        val orderedTags = listOf(
            "settings_import_csv",
            "settings_csv_mapping",
            "settings_csv_date_column_0",
            "settings_csv_weight_column_0",
            "settings_csv_unit_kg",
            "settings_csv_confirm_mapping",
        )
        assertFocusOrder(orderedTags)
        composeRule.onNodeWithContentDescription("Confirm CSV mapping").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Choose kg as the CSV weight unit").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `preview actions expose talkback labels and follow the preview heading`() {
        setSettings(uiState = previewState())

        assertFocusOrder(
            listOf(
                "settings_import_csv",
                "settings_csv_preview",
                "settings_csv_mode_merge",
                "settings_csv_import",
            ),
        )
        composeRule.onNodeWithContentDescription("Import measurements").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Merge with existing history").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Replace existing history").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `csv mapping does not offer a built in editor`() {
        setSettings(uiState = mappingState())

        composeRule.onNodeWithText("Edit CSV").assertDoesNotExist()
        composeRule.onNodeWithText("CSV editor").assertDoesNotExist()
        composeRule.onNodeWithTag("settings_csv_editor").assertDoesNotExist()
    }

    private fun assertFocusOrder(tags: List<String>) {
        val nodes = composeRule.onAllNodes(
            SemanticsMatcher("has test tag") { node ->
                node.config.getOrNull(SemanticsProperties.TestTag) != null
            },
        ).fetchSemanticsNodes()
        val tagged = nodes.mapNotNull { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.let { tag -> tag to node.positionInRoot.y }
        }
        val indices = tags.map { tag ->
            tagged.indexOfFirst { it.first == tag }.also { index ->
                assertTrue("Missing test tag $tag", index >= 0)
            }
        }
        assertTrue(indices == indices.sorted())
        val ys = tags.map { tag -> tagged.first { it.first == tag }.second }
        assertTrue(ys == ys.sorted())
    }

    private fun setSettings(uiState: SettingsUiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState()) {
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
                )
            }
        }
    }

    private fun mappingState(
        status: CsvImportUiStatus = CsvImportUiStatus.Mapping,
        canConfirmMapping: Boolean = false,
        defaultUnit: CsvWeightUnit? = null,
    ): SettingsUiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
        csvImportStatus = status,
        csvMapping = CsvMappingUiState(
            columns = listOf("date", "weight"),
            dateColumn = 0,
            weightColumn = 1,
            unitColumn = null,
            timeColumn = null,
            defaultUnit = defaultUnit,
            unitHint = null,
            unitRequired = true,
            delimiter = CsvDelimiter.COMMA,
            delimiterCandidates = emptyList(),
            dateFormat = null,
            decimalFormat = null,
            dateFormatRequired = false,
            decimalFormatRequired = false,
            dateFormatCandidates = emptyList(),
            decimalFormatCandidates = emptyList(),
            mappingConfirmed = false,
            canConfirmMapping = canConfirmMapping,
        ),
    )

    private fun previewState(status: CsvImportUiStatus = CsvImportUiStatus.PreviewReady): SettingsUiState =
        HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState().copy(
            csvImportStatus = status,
            csvPreview = CsvPreviewUiState(
                totalSourceRows = 1,
                validCount = 1,
                invalidCount = 0,
                duplicateCount = 0,
                earliestTimestampEpochMillis = 1_704_067_200_000L,
                latestTimestampEpochMillis = 1_704_067_200_000L,
                columns = listOf("date", "weight"),
                dateColumn = 0,
                weightColumn = 1,
                unitColumn = null,
                timeColumn = null,
                defaultUnit = CsvWeightUnit.KG,
                delimiter = CsvDelimiter.COMMA,
                dateFormat = CsvDateFormat.ISO,
                decimalFormat = CsvDecimalFormat.DOT,
                invalidRows = emptyList(),
                duplicateRows = emptyList(),
                validOnly = false,
                validOnlyAvailable = false,
                canImport = true,
                mergeDuplicatesSkipped = 0,
                replaceDuplicatesSkipped = 0,
            ),
            csvImportMode = ImportMode.Merge,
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
