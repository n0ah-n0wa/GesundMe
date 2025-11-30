package com.n0wa.gesundme.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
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
import com.n0wa.gesundme.presentation.screens.weight_entries_list.WeightEntriesListScreen

@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Main.route,
        modifier = modifier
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
                onViewAllEntriesClick = {
                    navController.navigate(Screen.WeightEntriesList.route)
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
            StatisticsScreen()
        }
        
        composable(Screen.Settings.route) {
            SettingsScreen()
        }
        
        composable(Screen.WeightEntriesList.route) { backStackEntry ->
            val listViewModel: com.n0wa.gesundme.presentation.viewmodel.WeightEntriesListViewModel = androidx.hilt.navigation.compose.hiltViewModel()
            
            // Refresh when returning from AddEditWeight screen
            androidx.compose.runtime.LaunchedEffect(backStackEntry.savedStateHandle.get<Boolean>("refresh")) {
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
                }
            )
        }
    }
}
