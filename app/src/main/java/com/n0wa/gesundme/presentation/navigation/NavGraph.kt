package com.n0wa.gesundme.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.n0wa.gesundme.presentation.screens.add_edit_weight.AddEditWeightScreen
import com.n0wa.gesundme.presentation.screens.main.MainScreen
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsScreen

@Composable
fun NavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Main.route
    ) {
        composable(Screen.Main.route) {
            MainScreen(
                onAddWeightClick = {
                    navController.navigate(Screen.AddEditWeight.createRoute())
                },
                onStatisticsClick = {
                    navController.navigate(Screen.Statistics.route)
                }
            )
        }
        
        composable(
            route = Screen.AddEditWeight.route,
            arguments = listOf(
                navArgument("entryId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val entryId = backStackEntry.arguments?.getLong("entryId") ?: -1L
            AddEditWeightScreen(
                onBackClick = { navController.popBackStack() },
                entryId = if (entryId == -1L) null else entryId
            )
        }
        
        composable(Screen.Statistics.route) {
            StatisticsScreen(
                onBackClick = { navController.popBackStack() },
                onSettingsClick = {
                    // TODO: Navigate to settings screen when implemented
                }
            )
        }
    }
}
