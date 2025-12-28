package com.n0wa.gesundme.presentation.util

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricAuthHelper {
    
    /**
     * Get available authenticators as Int flags
     * Constants from androidx.biometric library:
     * BIOMETRIC_STRONG = 15 (0xF)
     * DEVICE_CREDENTIAL = 32768 (0x8000)
     */
    private fun getAvailableAuthenticators(context: Context): Int {
        val biometricManager = BiometricManager.from(context)
        
        // Try both biometric strong and device credential
        // Using the actual constants from BiometricManager.Authenticators
        // BIOMETRIC_STRONG = 15 (0xF)
        // DEVICE_CREDENTIAL = 32768 (0x8000)
        val BIOMETRIC_STRONG = 0xF  // 15
        val DEVICE_CREDENTIAL = 0x8000  // 32768
        val combinedAuth = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        
        val status = biometricManager.canAuthenticate(combinedAuth)
        
        return when (status) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                combinedAuth
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                // No biometric hardware or not enrolled, try device credentials only
                val deviceCredStatus = biometricManager.canAuthenticate(DEVICE_CREDENTIAL)
                if (deviceCredStatus == BiometricManager.BIOMETRIC_SUCCESS) {
                    DEVICE_CREDENTIAL
                } else {
                    0
                }
            }
            else -> 0
        }
    }
    
    /**
     * Check if any form of authentication (biometric or device credential) is available
     */
    fun isAuthenticationAvailable(context: Context): Boolean {
        return getAvailableAuthenticators(context) != 0
    }
    
    /**
     * Show biometric prompt for authentication
     */
    fun authenticate(
        activity: FragmentActivity,
        title: String = "Authentication Required",
        subtitle: String = "Please authenticate to access the app",
        negativeButtonText: String = "Cancel",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onCancel: () -> Unit
    ) {
        // Check if activity is in a valid state
        if (activity.isFinishing) {
            onError("Activity is not available")
            return
        }
        
        // Check if destroyed (API 17+)
        try {
            if (activity.isDestroyed) {
                onError("Activity is not available")
                return
            }
        } catch (e: NoSuchMethodError) {
            // isDestroyed might not be available on older APIs, but we're minSdk 28 so this shouldn't happen
        }
        
        val authenticators = getAvailableAuthenticators(activity)
        
        if (authenticators == 0) {
            onError("No authentication method available. Please set up a screen lock, PIN, pattern, password, or biometric authentication.")
            return
        }
        
        // Check if device credential is included
        // DEVICE_CREDENTIAL = 32768 (0x8000)
        val DEVICE_CREDENTIAL = 0x8000
        val includesDeviceCredential = (authenticators and DEVICE_CREDENTIAL) != 0
        
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val biometricPrompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        // Callback is already on main thread via executor
                        try {
                            onSuccess()
                        } catch (e: Exception) {
                            // Handle any exceptions in callback
                            onError("Authentication succeeded but failed to update state")
                        }
                    }
                    
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        // Callback is already on main thread via executor
                        try {
                            if (errorCode == BiometricPrompt.ERROR_USER_CANCELED || 
                                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                                onCancel()
                            } else {
                                onError(errString.toString())
                            }
                        } catch (e: Exception) {
                            // Handle any exceptions in callback
                            onError("Error during authentication: ${errString}")
                        }
                    }
                    
                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                        // Callback is already on main thread via executor
                        try {
                            onError("Authentication failed. Please try again.")
                        } catch (e: Exception) {
                            // Handle any exceptions in callback
                            onError("Authentication failed")
                        }
                    }
                }
            )
            
            val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(authenticators)
            
            // Only set negative button text if device credential is NOT included
            // When device credential is allowed, negative button text must not be set
            if (!includesDeviceCredential) {
                promptInfoBuilder.setNegativeButtonText(negativeButtonText)
            }
            
            val promptInfo = promptInfoBuilder.build()
            
            biometricPrompt.authenticate(promptInfo)
        } catch (e: IllegalStateException) {
            // Activity might not be in a valid state
            onError("Cannot start authentication. Please try again.")
        } catch (e: Exception) {
            // Handle any other exceptions
            onError("Failed to start authentication: ${e.message ?: "Unknown error"}")
        }
    }
}

