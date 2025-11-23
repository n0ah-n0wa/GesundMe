package com.n0wa.gesundme.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.n0wa.gesundme.presentation.screens.add_edit_weight.AddEditWeightScreen
import com.n0wa.gesundme.presentation.screens.main.MainScreen
import com.n0wa.gesundme.presentation.screens.settings.SettingsScreen
import com.n0wa.gesundme.presentation.screens.statistics.StatisticsScreen

@Composable
fun NavGraph(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Screen.Main.route
    ) {
        composable(Screen.Main.route) { backStackEntry ->
            val mainViewModel: com.n0wa.gesundme.presentation.viewmodel.MainViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            
            // Refresh when returning from AddEditWeight screen
            LaunchedEffect(backStackEntry.savedStateHandle.get<Boolean>("refresh")) {
                val shouldRefresh = backStackEntry.savedStateHandle.get<Boolean>("refresh") ?: false
                if (shouldRefresh) {
                    mainViewModel.refresh()
                    backStackEntry.savedStateHandle.remove<Boolean>("refresh")
                }
            }
            
            MainScreen(
                onAddWeightClick = {
                    navController.navigate(Screen.AddEditWeight.createRoute())
                },
                onStatisticsClick = {
                    navController.navigate(Screen.Statistics.route)
                },
                viewModel = mainViewModel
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
                onBackClick = { 
                    // Set refresh flag before navigating back
                    navController.previousBackStackEntry?.savedStateHandle?.set("refresh", true)
                    navController.popBackStack()
                },
                entryId = if (entryId == -1L) null else entryId
            )
        }
        
        composable(Screen.Statistics.route) {
            StatisticsScreen(
                onBackClick = { navController.popBackStack() },
                onSettingsClick = {
                    navController.navigate(Screen.Settings.route)
                }
            )
        }
        
        composable(Screen.Settings.route) {
            SettingsScreen(
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
