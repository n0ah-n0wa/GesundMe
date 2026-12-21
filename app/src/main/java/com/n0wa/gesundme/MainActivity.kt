package com.n0wa.gesundme

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.collectAsState
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.n0wa.gesundme.presentation.components.BottomNavigationBar
import com.n0wa.gesundme.presentation.navigation.AppRootScaffold
import com.n0wa.gesundme.presentation.navigation.NavGraph
import com.n0wa.gesundme.presentation.navigation.Screen
import com.n0wa.gesundme.presentation.util.BiometricAuthHelper
import com.n0wa.gesundme.presentation.util.ReminderReconciler
import com.n0wa.gesundme.presentation.viewmodel.SettingsViewModel
import com.n0wa.gesundme.ui.theme.GesundMeTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var reminderReconciler: ReminderReconciler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GesundMeTheme {
                PrivacyProtectedContent()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        CoroutineScope(Dispatchers.IO).launch {
            reminderReconciler.reconcile()
        }
    }
}

@Composable
private fun PrivacyProtectedContent() {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    
    // Get settings to check privacy
    val settingsViewModel: SettingsViewModel = hiltViewModel()
    val settingsState by settingsViewModel.uiState.collectAsState()
    
    var isAuthenticated by remember { mutableStateOf(false) }
    var isCheckingAuth by remember { mutableStateOf(true) }
    
    // Wait for settings to load, then check if privacy is enabled and authenticate if needed
    LaunchedEffect(settingsState.isLoading, settingsState.privacyEnabled) {
        // Don't proceed until settings are loaded
        if (settingsState.isLoading) {
            return@LaunchedEffect
        }
        
        if (settingsState.privacyEnabled) {
            if (activity != null && BiometricAuthHelper.isAuthenticationAvailable(activity)) {
                isCheckingAuth = false
                BiometricAuthHelper.authenticate(
                    activity = activity,
                    title = "Authentication Required",
                    subtitle = "Please authenticate to access the app",
                    negativeButtonText = "Cancel",
                    onSuccess = {
                        isAuthenticated = true
                    },
                    onError = { error ->
                        // On error, keep showing auth prompt
                        isAuthenticated = false
                    },
                    onCancel = {
                        // User cancelled - keep showing auth prompt
                        isAuthenticated = false
                    }
                )
            } else {
                // Authentication not available, allow access
                isAuthenticated = true
                isCheckingAuth = false
            }
        } else {
            // Privacy not enabled, allow access
            isAuthenticated = true
            isCheckingAuth = false
        }
    }
    
    // Determine if content should be shown
    // Content should only be shown when:
    // 1. Settings have finished loading
    // 2. We're not checking authentication
    // 3. Either privacy is disabled OR (privacy is enabled AND user is authenticated)
    val shouldShowContent = !settingsState.isLoading && 
                           !isCheckingAuth && 
                           (!settingsState.privacyEnabled || isAuthenticated)
    
    // Show loading or auth prompt - completely hide content until authenticated
    // Use Surface with opaque background to ensure nothing is visible behind it
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = androidx.compose.material3.MaterialTheme.colorScheme.background
    ) {
        if (shouldShowContent) {
            // Only compose content when we're absolutely sure it should be visible
            AppContent()
        } else {
            // Show loading indicator while checking auth or waiting for settings
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    
    // Show bottom navigation only on main screens
    val showBottomNav = currentRoute in listOf(
        Screen.Main.route,
        Screen.Statistics.route,
        Screen.Settings.route
    )
    
    AppRootScaffold(
        showBottomNav = showBottomNav,
        bottomBar = { BottomNavigationBar(navController = navController) }
    ) {
        NavGraph(
            navController = navController,
            modifier = Modifier.fillMaxSize()
        )
    }
}