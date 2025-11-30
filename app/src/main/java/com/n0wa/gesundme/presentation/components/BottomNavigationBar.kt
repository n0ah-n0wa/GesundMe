package com.n0wa.gesundme.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.n0wa.gesundme.R
import com.n0wa.gesundme.presentation.navigation.Screen

sealed class BottomNavItem(
    val route: String,
    val label: String
) {
    object Main : BottomNavItem(
        route = Screen.Main.route,
        label = "Home"
    )
    
    object Statistics : BottomNavItem(
        route = Screen.Statistics.route,
        label = "Statistics"
    )
    
    object Settings : BottomNavItem(
        route = Screen.Settings.route,
        label = "Settings"
    )
}

@Composable
fun BottomNavigationBar(navController: NavController) {
    val items = listOf(
        BottomNavItem.Main,
        BottomNavItem.Statistics,
        BottomNavItem.Settings
    )
    
    val navBackStackEntry = navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry.value?.destination?.route
    
    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                icon = {
                    when (item) {
                        is BottomNavItem.Statistics -> {
                            Icon(
                                painter = painterResource(id = R.drawable.query_stats_24px),
                                contentDescription = item.label
                            )
                        }
                        is BottomNavItem.Main -> {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = item.label
                            )
                        }
                        is BottomNavItem.Settings -> {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = item.label
                            )
                        }
                    }
                },
                label = { Text(item.label) },
                selected = currentRoute == item.route,
                onClick = {
                    if (currentRoute != item.route) {
                        navController.navigate(item.route) {
                            // Pop up to the start destination of the graph to
                            // avoid building up a large stack of destinations
                            // on the back stack as users select items
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            // Avoid multiple copies of the same destination when
                            // reselecting the same item
                            launchSingleTop = true
                            // Restore state when reselecting a previously selected item
                            restoreState = true
                        }
                    }
                }
            )
        }
    }
}

