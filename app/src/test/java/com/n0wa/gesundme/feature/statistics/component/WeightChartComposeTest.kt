package com.n0wa.gesundme.feature.statistics.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.domain.model.MeasurementSystem
import com.n0wa.gesundme.domain.model.UserSettings
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.domain.model.WeightUnit
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class WeightChartComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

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
    fun `chart exposes an accessible name and hides the tooltip until a point is selected`() {
        setChart(entries = sampleEntries())

        composeRule.onNodeWithTag("weight_chart").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Weight chart").assertIsDisplayed()
        composeRule.onNodeWithTag("chart_tooltip").assertDoesNotExist()
    }

    @Test
    fun `tapping a point shows that entry date and weight and tapping another point updates it`() {
        setChart(entries = sampleEntries())

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.92f, 0.45f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()
        composeRule.onNodeWithText("72.0 kg").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Jun 30, 2026, 72.0 kg").assertIsDisplayed()

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.18f, 0.50f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()
        composeRule.onNodeWithText("70.0 kg").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Jun 01, 2026, 70.0 kg").assertIsDisplayed()
    }

    @Test
    fun `changing the selection reset key clears a visible tooltip`() {
        var resetKey by mutableStateOf("month")
        composeRule.setContent {
            MaterialTheme {
                WeightChart(
                    entries = sampleEntries(),
                    statistics = sampleStatistics(),
                    userSettings = metricSettings(),
                    modifier = Modifier.size(360.dp, 240.dp),
                    selectionResetKey = resetKey,
                )
            }
        }

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.92f, 0.45f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()

        resetKey = "week"
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertDoesNotExist()
    }

    @Test
    fun `replacing the dataset clears a visible tooltip`() {
        var entries by mutableStateOf(sampleEntries())
        composeRule.setContent {
            MaterialTheme {
                WeightChart(
                    entries = entries,
                    statistics = sampleStatistics(),
                    userSettings = metricSettings(),
                    modifier = Modifier.size(360.dp, 240.dp),
                    selectionResetKey = entries.map { it.id },
                )
            }
        }

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.92f, 0.45f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()

        entries = listOf(
            TestData.weightEntry(
                id = 9L,
                timestamp = TestTime.utcEpochMillis(2026, 7, 1, 12),
                weightKg = 69f,
            ),
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertDoesNotExist()
    }

    @Test
    fun `leaving and returning to the chart does not restore a tooltip`() {
        var showChart by mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme {
                if (showChart) {
                    WeightChart(
                        entries = sampleEntries(),
                        statistics = sampleStatistics(),
                        userSettings = metricSettings(),
                        modifier = Modifier.size(360.dp, 240.dp),
                    )
                }
            }
        }

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.92f, 0.45f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()

        showChart = false
        composeRule.waitForIdle()
        showChart = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertDoesNotExist()
    }

    @Test
    fun `tapping the chart background clears an existing tooltip`() {
        setChart(entries = sampleEntries())

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.92f, 0.45f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_tooltip").assertIsDisplayed()

        composeRule.onNodeWithTag("weight_chart").performTouchInput {
            click(percentOffset(0.04f, 0.50f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_tooltip").assertDoesNotExist()
    }

    private fun setChart(entries: List<com.n0wa.gesundme.domain.model.WeightEntry>) {
        composeRule.setContent {
            MaterialTheme {
                WeightChart(
                    entries = entries,
                    statistics = sampleStatistics(),
                    userSettings = metricSettings(),
                    modifier = Modifier.size(360.dp, 240.dp),
                )
            }
        }
    }

    private fun sampleEntries() = listOf(
        TestData.weightEntry(
            id = 1L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12),
            weightKg = 70.0f,
        ),
        TestData.weightEntry(
            id = 2L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 15, 12),
            weightKg = 71.5f,
        ),
        TestData.weightEntry(
            id = 3L,
            timestamp = TestTime.utcEpochMillis(2026, 6, 30, 12),
            weightKg = 72.0f,
        ),
    )

    private fun sampleStatistics() = WeightStatistics(
        minWeight = 70.0f,
        maxWeight = 72.0f,
        averageWeight = 71.166f,
        bmi = 24.2f,
        weightChange = null,
        totalChange = 2.0f,
    )

    private fun metricSettings() = UserSettings(
        weightUnit = WeightUnit.KG,
        heightCm = 170,
        measurementSystem = MeasurementSystem.METRIC,
    )
}
