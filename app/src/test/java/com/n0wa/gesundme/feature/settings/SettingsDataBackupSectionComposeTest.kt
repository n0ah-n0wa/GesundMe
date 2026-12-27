package com.n0wa.gesundme.feature.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
class SettingsDataBackupSectionComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `data and backup section exposes all three actions with tags and talkback labels`() {
        var exportClicks = 0
        var restoreClicks = 0
        var csvClicks = 0
        setSettings(
            onExportBackupClick = { exportClicks += 1 },
            onRestoreBackupClick = { restoreClicks += 1 },
            onCsvImportClick = { csvClicks += 1 },
        )

        composeRule.onNodeWithTag("settings_data_backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Data & Backup").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_export_backup").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("settings_restore_backup").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithTag("settings_import_csv").performScrollTo().assertIsDisplayed().assertIsEnabled()
        composeRule.onNodeWithContentDescription("Export backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Restore from backup").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Import measurements from CSV").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_export_backup").performClick()
        composeRule.onNodeWithTag("settings_restore_backup").performClick()
        composeRule.onNodeWithTag("settings_import_csv").performClick()
        composeRule.waitForIdle()

        assertEquals(1, exportClicks)
        assertEquals(1, restoreClicks)
        assertEquals(1, csvClicks)
        assertFocusOrder(
            listOf(
                "settings_data_backup",
                "settings_export_backup",
                "settings_restore_backup",
                "settings_import_csv",
            ),
        )
    }

    @Test
    fun `data and backup warns that json contains personal data and is not encrypted`() {
        setSettings()

        composeRule.onNodeWithTag("settings_backup_privacy_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "JSON backups contain your personal weight history and are not encrypted by the app. Save them in a location you trust.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Cloud sync").assertDoesNotExist()
        composeRule.onNodeWithText("Schedule backup").assertDoesNotExist()
    }

    @Test
    fun `existing units height reminders privacy and save controls still work`() {
        var systemClicks = 0
        var reminderClicks = 0
        var privacyClicks = 0
        var saveClicks = 0
        setSettings(
            onMeasurementSystemChange = { systemClicks += 1 },
            onReminderEnabledChange = { reminderClicks += 1 },
            onPrivacyEnabledChange = { privacyClicks += 1 },
            onSaveClick = { saveClicks += 1 },
        )

        composeRule.onNodeWithText("Measurement System").assertIsDisplayed()
        composeRule.onNodeWithTag("measurement_system_imperial").performClick()
        composeRule.onNodeWithTag("height_cm_input").assertIsDisplayed()
        composeRule.onNodeWithText("Daily Reminders").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_reminder_switch").performScrollTo().performClick()
        composeRule.onNodeWithText("Privacy Protection").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_privacy_switch").performScrollTo().performClick()
        composeRule.onNodeWithText("Save Settings").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(1, systemClicks)
        assertEquals(1, reminderClicks)
        assertEquals(1, privacyClicks)
        assertEquals(1, saveClicks)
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

    private fun setSettings(
        onMeasurementSystemChange: (MeasurementSystem) -> Unit = {},
        onReminderEnabledChange: (Boolean) -> Unit = {},
        onPrivacyEnabledChange: (Boolean) -> Unit = {},
        onSaveClick: () -> Unit = {},
        onExportBackupClick: () -> Unit = {},
        onRestoreBackupClick: () -> Unit = {},
        onCsvImportClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            MaterialTheme {
                SettingsScreenContent(
                    uiState = HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC).toUiState(),
                    pendingPrivacyEnabled = null,
                    authenticationError = null,
                    onMeasurementSystemChange = onMeasurementSystemChange,
                    onHeightInputChange = {},
                    onHeightFeetInputChange = {},
                    onHeightInchesInputChange = {},
                    onReminderEnabledChange = onReminderEnabledChange,
                    onReminderTimeChange = { _, _ -> },
                    onPrivacyEnabledChange = onPrivacyEnabledChange,
                    onSaveClick = onSaveClick,
                    onExportBackupClick = onExportBackupClick,
                    onRestoreBackupClick = onRestoreBackupClick,
                    onCsvImportClick = onCsvImportClick,
                )
            }
        }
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
