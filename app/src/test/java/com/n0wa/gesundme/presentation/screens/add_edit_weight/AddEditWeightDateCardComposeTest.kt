package com.n0wa.gesundme.presentation.screens.add_edit_weight

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.n0wa.gesundme.presentation.components.DatePickerDialog
import com.n0wa.gesundme.presentation.util.DateFormatter
import org.junit.Assert.assertEquals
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
class AddEditWeightDateCardComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val selectedDate = LocalDate.of(2026, 6, 10)
    private val selectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun `date card is discoverable as choose date and shows the selected date`() {
        setForm()

        composeRule.onNodeWithContentDescription("Choose date").assertIsDisplayed()
        composeRule.onNodeWithTag("add_edit_date_card").assertIsDisplayed()
        composeRule.onNodeWithText(DateFormatter.formatDateShort(selectedDateMillis)).assertIsDisplayed()
        composeRule.onNodeWithText("08:30").assertIsDisplayed()
    }

    @Test
    fun `tapping the date card opens the picker without changing the time`() {
        setForm()

        composeRule.onNodeWithTag("date_picker_dialog").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Choose date").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("date_picker_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("08:30").assertIsDisplayed()
        assertEquals("08:30", currentTime)
    }

    private var currentTime: String = "08:30"

    private fun setForm() {
        Locale.setDefault(Locale.US)
        currentTime = "08:30"
        composeRule.setContent {
            var showDatePicker by remember { mutableStateOf(false) }
            MaterialTheme {
                AddEditWeightScreenContent(
                    uiState = AddEditWeightUiState(
                        weight = "70.0",
                        selectedDateMillis = selectedDateMillis,
                        timeString = currentTime,
                        isSaveEnabled = true
                    ),
                    onWeightChange = {},
                    onDateChange = {},
                    onTimeStringChange = { currentTime = it },
                    onShowDatePicker = { showDatePicker = true },
                    onSaveClick = {},
                    onCancelClick = {}
                )
                if (showDatePicker) {
                    DatePickerDialog(
                        selectedDateMillis = selectedDateMillis,
                        onDateSelected = {},
                        onDismiss = { showDatePicker = false },
                        today = LocalDate.of(2026, 6, 15),
                        zoneId = ZoneOffset.UTC,
                        locale = Locale.US
                    )
                }
            }
        }
    }
}
