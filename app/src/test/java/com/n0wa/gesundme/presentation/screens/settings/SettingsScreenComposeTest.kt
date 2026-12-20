package com.n0wa.gesundme.presentation.screens.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
            HeightSettingsForm.fromCanonical(170, MeasurementSystem.METRIC)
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
                    onSaveClick = {}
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
                .updateInchesInput("x")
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
                    onSaveClick = {}
                )
            }
        }

        composeRule.onAllNodesWithText(HeightSettingsForm.IMPERIAL_INVALID_ERROR)[0].assertIsDisplayed()
        composeRule.onNodeWithTag("height_inches_input").assertIsDisplayed()
    }
}

private fun HeightSettingsForm.toUiState(errorMessage: String? = liveErrorMessage()): SettingsUiState {
    return SettingsUiState(
        measurementSystem = measurementSystem,
        weightUnit = measurementSystem.toWeightUnit(),
        heightCm = canonicalHeightCm,
        heightInput = metricInput,
        heightFeetInput = feetInput,
        heightInchesInput = inchesInput,
        errorMessage = errorMessage,
        isSaveEnabled = isSaveEnabled()
    )
}
