package com.n0wa.gesundme.presentation.screens.statistics

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.n0wa.gesundme.domain.model.TimePeriod
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class StatisticsScreenComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 6, 15)
    private var previousLocale: Locale? = null

    @Before
    fun setLocale() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() {
        previousLocale?.let { Locale.setDefault(it) }
    }

    @Test
    fun `valid custom range applies only after confirm and shows locale aware dates`() {
        var confirmedStart: LocalDate? = null
        var confirmedEnd: LocalDate? = null
        var uiState by mutableStateOf(statisticsState())

        composeRule.setContent {
            MaterialTheme {
                StatisticsScreenContent(
                    uiState = uiState,
                    onPeriodSelected = { period ->
                        uiState = uiState.copy(
                            selectedRange = StatisticsRangeSelection.Predefined(period),
                            selectedPeriod = period
                        )
                    },
                    onCustomRangeConfirmed = { start, end ->
                        confirmedStart = start
                        confirmedEnd = end
                        uiState = uiState.copy(
                            selectedRange = StatisticsRangeSelection.Custom(start, end)
                        )
                    }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_period_month").assertIsDisplayed()
        composeRule.onNodeWithTag("statistics_period_custom").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("statistics_custom_range_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("statistics_custom_confirm").assertIsEnabled()
        composeRule.onNodeWithTag("statistics_custom_range_label").assertDoesNotExist()
        assertNull(confirmedStart)

        composeRule.onNodeWithTag("statistics_custom_confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(today, confirmedStart)
        assertEquals(today, confirmedEnd)
        composeRule.onNodeWithTag("statistics_custom_range_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("statistics_custom_range_label").assertIsDisplayed()
        composeRule.onNodeWithText(expectedRangeLabel(today, today)).assertIsDisplayed()
    }

    @Test
    fun `cancel keeps the previous period and does not apply a custom range`() {
        var confirmed = false
        var selectedPeriod = TimePeriod.MONTH

        composeRule.setContent {
            MaterialTheme {
                StatisticsScreenContent(
                    uiState = statisticsState(selectedPeriod = selectedPeriod),
                    onPeriodSelected = { selectedPeriod = it },
                    onCustomRangeConfirmed = { _, _ -> confirmed = true }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_period_custom").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("statistics_custom_cancel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("statistics_custom_range_dialog").assertDoesNotExist()
        composeRule.onNodeWithTag("statistics_custom_range_label").assertDoesNotExist()
        assertFalse(confirmed)
        assertEquals(TimePeriod.MONTH, selectedPeriod)
    }

    @Test
    fun `invalid end before start cannot be confirmed`() {
        var confirmedStart: LocalDate? = null
        var confirmedEnd: LocalDate? = null

        composeRule.setContent {
            MaterialTheme {
                StatisticsScreenContent(
                    uiState = statisticsState(),
                    onPeriodSelected = {},
                    onCustomRangeConfirmed = { start, end ->
                        confirmedStart = start
                        confirmedEnd = end
                    }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_period_custom").performClick()
        composeRule.waitForIdle()
        switchToTextInputMode()
        enterRange(start = "06/15/2026", end = "06/10/2026")

        composeRule.onNodeWithTag("statistics_custom_confirm").assertIsNotEnabled()
        assertValidationVisible(
            CustomRangeDates.END_BEFORE_START_MESSAGE,
            CustomRangeDates.INCOMPLETE_MESSAGE
        )
        composeRule.onNodeWithTag("statistics_custom_confirm").performClick()
        composeRule.waitForIdle()

        assertNull(confirmedStart)
        assertNull(confirmedEnd)
        composeRule.onNodeWithTag("statistics_custom_range_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("statistics_custom_range_label").assertDoesNotExist()
    }

    @Test
    fun `future end dates are restricted and cannot be confirmed`() {
        var confirmed = false

        composeRule.setContent {
            MaterialTheme {
                StatisticsScreenContent(
                    uiState = statisticsState(),
                    onPeriodSelected = {},
                    onCustomRangeConfirmed = { _, _ -> confirmed = true }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_period_custom").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Tuesday, June 16, 2026").assertIsNotEnabled()

        switchToTextInputMode()
        enterRange(start = "06/15/2026", end = "06/16/2026")

        composeRule.onNodeWithTag("statistics_custom_confirm").assertIsNotEnabled()
        assertValidationVisible(
            CustomRangeDates.FUTURE_END_MESSAGE,
            CustomRangeDates.INCOMPLETE_MESSAGE
        )
        assertFalse(confirmed)
    }

    @Test
    fun `quick period chips still select predefined ranges`() {
        var selectedPeriod: TimePeriod? = null

        composeRule.setContent {
            MaterialTheme {
                StatisticsScreenContent(
                    uiState = statisticsState(),
                    onPeriodSelected = { selectedPeriod = it },
                    onCustomRangeConfirmed = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_period_week").performClick()
        composeRule.waitForIdle()
        assertEquals(TimePeriod.WEEK, selectedPeriod)
    }

    private fun assertValidationVisible(vararg messages: String) {
        val visible = messages.any { message ->
            composeRule.onAllNodesWithText(message, substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        assertEquals(true, visible)
    }

    private fun switchToTextInputMode() {
        composeRule.onNodeWithContentDescription("Switch to text input mode")
            .performClick()
        composeRule.waitForIdle()
    }

    private fun enterRange(start: String, end: String) {
        composeRule.onNodeWithContentDescription("Start date, MM/DD/YYYY", substring = true)
            .performTextClearance()
        composeRule.onNodeWithContentDescription("Start date, MM/DD/YYYY", substring = true)
            .performTextInput(start)
        composeRule.onNodeWithContentDescription("End date, MM/DD/YYYY", substring = true)
            .performTextClearance()
        composeRule.onNodeWithContentDescription("End date, MM/DD/YYYY", substring = true)
            .performTextInput(end)
        composeRule.waitForIdle()
    }

    private fun statisticsState(
        selectedPeriod: TimePeriod = TimePeriod.MONTH
    ): StatisticsUiState {
        return StatisticsUiState(
            isLoading = false,
            selectedRange = StatisticsRangeSelection.Predefined(selectedPeriod),
            selectedPeriod = selectedPeriod,
            today = today
        )
    }

    private fun expectedRangeLabel(start: LocalDate, end: LocalDate): String {
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.US)
        return "${start.format(formatter)} – ${end.format(formatter)}"
    }
}
