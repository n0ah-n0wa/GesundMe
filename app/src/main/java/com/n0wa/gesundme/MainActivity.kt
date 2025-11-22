package com.n0wa.gesundme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.n0wa.gesundme.presentation.navigation.NavGraph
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
                NavGraph(navController = navController)
            }
        }
    }
}