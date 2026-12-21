package com.n0wa.gesundme.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DatePickerDialogComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 6, 15)
    private val zoneId = ZoneOffset.UTC

    @Test
    fun `day month and year wheels are visible together`() {
        setPicker(selectedDate = LocalDate.of(2026, 6, 10))

        composeRule.onNodeWithTag("date_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("date_wheel_day").assertIsDisplayed()
        composeRule.onNodeWithTag("date_wheel_month").assertIsDisplayed()
        composeRule.onNodeWithTag("date_wheel_year").assertIsDisplayed()
        composeRule.onNodeWithText("Select Year").assertDoesNotExist()
        composeRule.onNodeWithText("Select Month").assertDoesNotExist()
        composeRule.onNodeWithText("Select Day").assertDoesNotExist()
    }

    @Test
    fun `wheels initialize from the selected date`() {
        setPicker(selectedDate = LocalDate.of(2024, 2, 29))

        composeRule.onNodeWithTag("date_wheel_day_value").assertIsDisplayed()
        composeRule.onNodeWithTag("date_wheel_month_value").assertIsDisplayed()
        composeRule.onNodeWithTag("date_wheel_year_value").assertIsDisplayed()
        composeRule.onNodeWithText("29").assertIsDisplayed()
        composeRule.onNodeWithText("February").assertIsDisplayed()
        composeRule.onNodeWithText("2024").assertIsDisplayed()
    }

    @Test
    fun `changing month clamps an invalid day to the last valid day`() {
        setPicker(selectedDate = LocalDate.of(2026, 1, 31))

        composeRule.onNodeWithTag("date_wheel_month_next").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("February").assertIsDisplayed()
        composeRule.onNodeWithText("28").assertIsDisplayed()
        composeRule.onNodeWithText("31").assertDoesNotExist()
    }

    @Test
    fun `leap year keeps 29 February and non leap year clamps it`() {
        setPicker(selectedDate = LocalDate.of(2024, 2, 29))
        composeRule.onNodeWithText("29").assertIsDisplayed()

        composeRule.onNodeWithTag("date_wheel_year_next").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("2025").assertIsDisplayed()
        composeRule.onNodeWithText("28").assertIsDisplayed()
        composeRule.onNodeWithText("29").assertDoesNotExist()
    }

    @Test
    fun `future dates cannot be confirmed`() {
        var confirmed: Long? = null
        setPicker(
            selectedDate = today,
            onDateSelected = { confirmed = it }
        )

        composeRule.onNodeWithTag("date_wheel_day_next").assertIsNotEnabled()
        composeRule.onNodeWithTag("date_picker_confirm").assertIsEnabled()
        composeRule.onNodeWithTag("date_picker_confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(startOfDayMillis(today), confirmed)
    }

    @Test
    fun `confirm returns the selected local date at start of day`() {
        var confirmed: Long? = null
        setPicker(
            selectedDate = LocalDate.of(2026, 6, 10),
            onDateSelected = { confirmed = it }
        )

        composeRule.onNodeWithTag("date_picker_confirm").performClick()
        composeRule.waitForIdle()

        assertEquals(startOfDayMillis(LocalDate.of(2026, 6, 10)), confirmed)
    }

    @Test
    fun `cancel dismisses without confirming a date`() {
        var confirmed: Long? = null
        var dismissed = false
        setPicker(
            selectedDate = LocalDate.of(2026, 6, 10),
            onDateSelected = { confirmed = it },
            onDismiss = { dismissed = true }
        )

        composeRule.onNodeWithTag("date_picker_cancel").performClick()
        composeRule.waitForIdle()

        assertNull(confirmed)
        assertEquals(true, dismissed)
    }

    private fun setPicker(
        selectedDate: LocalDate,
        onDateSelected: (Long) -> Unit = {},
        onDismiss: () -> Unit = {}
    ) {
        composeRule.setContent {
            MaterialTheme {
                DatePickerDialog(
                    selectedDateMillis = startOfDayMillis(selectedDate),
                    onDateSelected = onDateSelected,
                    onDismiss = onDismiss,
                    today = today,
                    zoneId = zoneId,
                    locale = Locale.US
                )
            }
        }
    }

    private fun startOfDayMillis(date: LocalDate): Long {
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
}
