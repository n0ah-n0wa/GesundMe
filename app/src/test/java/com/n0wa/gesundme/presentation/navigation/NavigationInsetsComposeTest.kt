package com.n0wa.gesundme.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.presentation.screens.main.MainScreenContent
import com.n0wa.gesundme.presentation.screens.main.MainUiState
import com.n0wa.gesundme.presentation.screens.settings.SettingsScreenContent
import com.n0wa.gesundme.presentation.screens.settings.SettingsUiState
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsRangeSelection
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsScreenContent
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsUiState
import com.n0wa.gesundme.testing.TestData
import com.n0wa.gesundme.testing.TestTime
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class NavigationInsetsComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `statistics chart scrolls fully above a tall bottom navigation region`() {
        setTabScaffold {
            StatisticsScreenContent(
                uiState = statisticsStateWithChart(),
                onPeriodSelected = {},
                onCustomRangeConfirmed = { _, _ -> }
            )
        }

        composeRule.onNodeWithTag("weight_chart").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weight_chart").assertIsDisplayed()
        assertAboveBottomBar("weight_chart")
        assertNoExcessiveGapAboveBottomBar("weight_chart")
    }

    @Test
    fun `settings save button scrolls above the bottom navigation region`() {
        setTabScaffold {
            SettingsScreenContent(
                uiState = SettingsUiState(),
                pendingPrivacyEnabled = null,
                authenticationError = null,
                onMeasurementSystemChange = {},
                onHeightInputChange = {},
                onHeightFeetInputChange = {},
                onHeightInchesInputChange = {},
                onReminderEnabledChange = {},
                onReminderTimeChange = { _, _ -> },
                onPrivacyEnabledChange = {},
                onSaveClick = {}
            )
        }

        composeRule.onNodeWithText("Save Settings").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save Settings").assertIsDisplayed()
        assertTextAboveBottomBar("Save Settings")
    }

    @Test
    fun `home add weight button stays above the bottom navigation region`() {
        setTabScaffold {
            MainScreenContent(
                uiState = MainUiState(
                    lastWeightEntry = TestData.weightEntry(),
                    recentEntries = List(5) { index ->
                        TestData.weightEntry(
                            id = index + 1L,
                            timestamp = TestTime.FIXED_EPOCH_MILLIS - index * 86_400_000L
                        )
                    },
                    userSettings = TestData.userSettings()
                ),
                onAddWeightClick = {},
                onViewAllEntriesClick = {}
            )
        }

        composeRule.onNodeWithText("Add Weight").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Add Weight").assertIsDisplayed()
        assertTextAboveBottomBar("Add Weight")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 1.3f)
    fun `statistics chart remains fully visible on a compact phone with larger font`() {
        setTabScaffold {
            StatisticsScreenContent(
                uiState = statisticsStateWithChart(),
                onPeriodSelected = {},
                onCustomRangeConfirmed = { _, _ -> }
            )
        }

        composeRule.onNodeWithTag("weight_chart").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weight_chart").assertIsDisplayed()
        assertAboveBottomBar("weight_chart")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 1.3f)
    fun `settings save button remains reachable on a compact phone with larger font`() {
        setTabScaffold {
            SettingsScreenContent(
                uiState = SettingsUiState(),
                pendingPrivacyEnabled = null,
                authenticationError = null,
                onMeasurementSystemChange = {},
                onHeightInputChange = {},
                onHeightFeetInputChange = {},
                onHeightInchesInputChange = {},
                onReminderEnabledChange = {},
                onReminderTimeChange = { _, _ -> },
                onPrivacyEnabledChange = {},
                onSaveClick = {}
            )
        }

        composeRule.onNodeWithText("Save Settings").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Save Settings").assertIsDisplayed()
        assertTextAboveBottomBar("Save Settings")
    }

    @Test
    fun `screens without bottom navigation still keep content inside scaffold bounds`() {
        composeRule.setContent {
            MaterialTheme {
                AppRootScaffold(showBottomNav = false) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_screen_marker"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Detail")
                    }
                }
            }
        }

        composeRule.onNodeWithTag("detail_screen_marker").assertIsDisplayed()
        composeRule.onNodeWithTag("app_root_content").assertIsDisplayed()
        val content = composeRule.onNodeWithTag("app_root_content").getBoundsInRoot()
        val marker = composeRule.onNodeWithTag("detail_screen_marker").getBoundsInRoot()
        assertTrue(marker.top >= content.top)
        assertTrue(marker.bottom <= content.bottom)
    }

    private fun setTabScaffold(content: @Composable () -> Unit) {
        composeRule.setContent {
            MaterialTheme {
                AppRootScaffold(
                    showBottomNav = true,
                    bottomBar = { TallBottomBar() }
                ) {
                    content()
                }
            }
        }
    }

    @Composable
    private fun TallBottomBar() {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp)
                .testTag("bottom_nav")
        )
    }

    private fun assertAboveBottomBar(tag: String) {
        val item = composeRule.onNodeWithTag(tag).getBoundsInRoot()
        val bottomBar = composeRule.onNodeWithTag("bottom_nav").getBoundsInRoot()
        assertTrue(
            "Expected $tag bottom ${item.bottom} to be at or above bottom bar top ${bottomBar.top}",
            item.bottom <= bottomBar.top
        )
    }

    private fun assertTextAboveBottomBar(text: String) {
        val item = composeRule.onNodeWithText(text).getBoundsInRoot()
        val bottomBar = composeRule.onNodeWithTag("bottom_nav").getBoundsInRoot()
        assertTrue(
            "Expected '$text' bottom ${item.bottom} to be at or above bottom bar top ${bottomBar.top}",
            item.bottom <= bottomBar.top
        )
    }

    private fun assertNoExcessiveGapAboveBottomBar(tag: String) {
        val item = composeRule.onNodeWithTag(tag).getBoundsInRoot()
        val bottomBar = composeRule.onNodeWithTag("bottom_nav").getBoundsInRoot()
        val gap = bottomBar.top - item.bottom
        assertTrue(
            "Expected $tag to sit near the bottom bar without a leftover spacer, gap=$gap",
            gap < 48.dp
        )
    }

    private fun statisticsStateWithChart(): StatisticsUiState {
        val entries = listOf(
            TestData.weightEntry(
                id = 1L,
                timestamp = TestTime.utcEpochMillis(2026, 6, 1, 12),
                weightKg = 70.0f
            ),
            TestData.weightEntry(
                id = 2L,
                timestamp = TestTime.utcEpochMillis(2026, 6, 15, 12),
                weightKg = 71.5f
            ),
            TestData.weightEntry(
                id = 3L,
                timestamp = TestTime.utcEpochMillis(2026, 6, 30, 12),
                weightKg = 72.0f
            )
        )
        return StatisticsUiState(
            isLoading = false,
            selectedRange = StatisticsRangeSelection.Predefined(TimePeriod.MONTH),
            entries = entries,
            statistics = WeightStatistics(
                minWeight = 70.0f,
                maxWeight = 72.0f,
                averageWeight = 71.166f,
                bmi = 24.2f,
                weightChange = null,
                totalChange = 2.0f
            ),
            userSettings = TestData.userSettings(),
            today = LocalDate.of(2026, 6, 15)
        )
    }
}
