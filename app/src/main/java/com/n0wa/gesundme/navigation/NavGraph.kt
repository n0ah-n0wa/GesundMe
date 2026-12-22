package com.n0wa.gesundme.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.n0wa.gesundme.feature.entries.WeightEntriesListScreen
import com.n0wa.gesundme.feature.entries.WeightEntriesListViewModel
import com.n0wa.gesundme.feature.home.HomeScreen
import com.n0wa.gesundme.feature.home.HomeViewModel
import com.n0wa.gesundme.feature.settings.SettingsScreen
import com.n0wa.gesundme.feature.statistics.StatisticsScreen
import com.n0wa.gesundme.feature.weightentry.AddEditWeightScreen

@Composable
fun NavGraph(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(
        navController = navController,
        startDestination = Screen.Main.route,
        modifier = modifier,
    ) {
        composable(Screen.Main.route) { backStackEntry ->
            val mainViewModel: HomeViewModel = hiltViewModel()

            // Refresh when returning from AddEditWeight screen
            LaunchedEffect(backStackEntry.savedStateHandle.get<Boolean>("refresh")) {
                val shouldRefresh = backStackEntry.savedStateHandle.get<Boolean>("refresh") ?: false
                if (shouldRefresh) {
                    mainViewModel.refresh()
                    backStackEntry.savedStateHandle.remove<Boolean>("refresh")
                }
            }

            HomeScreen(
                onAddWeightClick = {
                    navController.navigate(Screen.AddEditWeight.createRoute())
                },
                onViewAllEntriesClick = {
                    navController.navigate(Screen.WeightEntriesList.route)
                },
                viewModel = mainViewModel,
            )
        }

        composable(
            route = Screen.AddEditWeight.route,
            arguments = listOf(
                navArgument("entryId") {
                    type = NavType.LongType
                    defaultValue = -1L
                },
            ),
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getLong("entryId") ?: -1L
            AddEditWeightScreen(
                onBackClick = {
                    // Set refresh flag before navigating back
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                },
                entryId = if (entryId == -1L) null else entryId,
            )
        }

        composable(Screen.Statistics.route) {
            StatisticsScreen()
        }

        composable(Screen.Settings.route) {
            SettingsScreen()
        }

        composable(Screen.WeightEntriesList.route) { backStackEntry ->
            val listViewModel: WeightEntriesListViewModel = hiltViewModel()

            // Refresh when returning from AddEditWeight screen
            LaunchedEffect(backStackEntry.savedStateHandle.get<Boolean>("refresh")) {
                val shouldRefresh = backStackEntry.savedStateHandle.get<Boolean>("refresh") ?: false
                if (shouldRefresh) {
                    listViewModel.refresh()
                    backStackEntry.savedStateHandle.remove<Boolean>("refresh")
                }
            }

            WeightEntriesListScreen(
                onBackClick = { navController.popBackStack() },
                onEditEntryClick = { entryId ->
                    navController.navigate(Screen.AddEditWeight.createRoute(entryId))
                },
            )
        }
    }
}
