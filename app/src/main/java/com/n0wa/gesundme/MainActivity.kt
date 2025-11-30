package com.n0wa.gesundme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material3.Scaffold
import com.n0wa.gesundme.presentation.components.BottomNavigationBar
import com.n0wa.gesundme.presentation.navigation.NavGraph
import com.n0wa.gesundme.presentation.navigation.Screen
import com.n0wa.gesundme.ui.theme.GesundMeTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GesundMeTheme {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                
                // Show bottom navigation only on main screens
                val showBottomNav = currentRoute in listOf(
                    Screen.Main.route,
                    Screen.Statistics.route,
                    Screen.Settings.route
                )
                
                Scaffold(
                    bottomBar = {
                        if (showBottomNav) {
                            BottomNavigationBar(navController = navController)
                        }
                    }
                ) { paddingValues ->
                    NavGraph(
                        navController = navController,
                        modifier = Modifier
                    )
                }
            }
        }
    }
}