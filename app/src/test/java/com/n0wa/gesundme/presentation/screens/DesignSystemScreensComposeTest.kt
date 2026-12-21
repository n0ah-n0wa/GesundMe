package com.n0wa.gesundme.presentation.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.n0wa.gesundme.domain.model.TimePeriod
import com.n0wa.gesundme.domain.model.WeightStatistics
import com.n0wa.gesundme.presentation.screens.main.MainScreenContent
import com.n0wa.gesundme.presentation.screens.main.MainUiState
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsRangeSelection
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsScreenContent
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsUiState
import com.n0wa.gesundme.presentation.screens.weight_entries_list.WeightEntriesListScreenContent
import com.n0wa.gesundme.presentation.screens.weight_entries_list.WeightEntriesListUiState
import com.n0wa.gesundme.ui.theme.GesundMeTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DesignSystemScreensComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `home empty state and add weight use the shared design language`() {
        composeRule.setContent {
            GesundMeTheme(darkTheme = true) {
                MainScreenContent(
                    uiState = MainUiState(),
                    onAddWeightClick = {},
                    onViewAllEntriesClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onAllNodesWithText("No entries yet")[0].assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_weight").assertIsDisplayed()
        composeRule.onNodeWithTag("home_add_weight").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `statistics empty state remains visible with shared spacing`() {
        composeRule.setContent {
            GesundMeTheme(darkTheme = true) {
                StatisticsScreenContent(
                    uiState = StatisticsUiState(
                        isLoading = false,
                        selectedRange = StatisticsRangeSelection.Predefined(TimePeriod.MONTH),
                        today = LocalDate.of(2026, 6, 15)
                    ),
                    onPeriodSelected = {},
                    onCustomRangeConfirmed = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithTag("statistics_screen").assertIsDisplayed()
        composeRule.onNodeWithText("No measurements in this period").assertIsDisplayed()
        composeRule.onNodeWithText("No data for chart").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h640dp", fontScale = 1.3f)
    fun `statistics cards stack on a compact phone with larger font`() {
        composeRule.setContent {
            GesundMeTheme(darkTheme = true) {
                StatisticsScreenContent(
                    uiState = StatisticsUiState(
                        isLoading = false,
                        selectedRange = StatisticsRangeSelection.Predefined(TimePeriod.MONTH),
                        statistics = WeightStatistics(
                            minWeight = 70f,
                            maxWeight = 72f,
                            averageWeight = 71f,
                            bmi = 24.2f,
                            weightChange = null,
                            totalChange = 2f
                        ),
                        today = LocalDate.of(2026, 6, 15)
                    ),
                    onPeriodSelected = {},
                    onCustomRangeConfirmed = { _, _ -> }
                )
            }
        }

        val min = composeRule.onNodeWithTag("statistics_card_min").getBoundsInRoot()
        val max = composeRule.onNodeWithTag("statistics_card_max").getBoundsInRoot()
        assertTrue(
            "Expected compact statistics cards to stack, min.bottom=${min.bottom} max.top=${max.top}",
            max.top >= min.bottom
        )
        composeRule.onNodeWithTag("statistics_card_min").assertIsDisplayed()
        composeRule.onNodeWithTag("statistics_card_max").assertIsDisplayed()
    }

    @Test
    fun `entries list empty state uses the shared empty presentation`() {
        composeRule.setContent {
            GesundMeTheme(darkTheme = true) {
                WeightEntriesListScreenContent(
                    uiState = WeightEntriesListUiState(),
                    onEditClick = {},
                    onDeleteClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("entries_list_screen").assertIsDisplayed()
        composeRule.onNodeWithText("No weight entries yet").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 1.5f)
    fun `home add weight remains visible at large font scale`() {
        composeRule.setContent {
            GesundMeTheme(darkTheme = true) {
                MainScreenContent(
                    uiState = MainUiState(),
                    onAddWeightClick = {},
                    onViewAllEntriesClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("home_add_weight").assertIsDisplayed()
        composeRule.onNodeWithText("Add Weight").assertIsDisplayed()
    }
}
