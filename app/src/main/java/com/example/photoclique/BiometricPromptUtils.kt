package com.example.photoclique

import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

/**
 * Utility object with helper functions to create a BiometricPrompt
 * and its corresponding PromptInfo for enrollment and login flows.
 */
/*(Android Developer, n.d)*/
object BiometricPromptUtils {

    /**
     * Creates a BiometricPrompt with a simple success callback.
     *
     * @param activity The activity hosting the biometric dialog.
     * @param onSuccess Called when authentication succeeds.
     * @return A configured BiometricPrompt instance.
     */
    fun createBiometricPrompt(
        activity: AppCompatActivity,
        onSuccess: (BiometricPrompt.AuthenticationResult) -> Unit
    ): BiometricPrompt {
        // Executor that runs callbacks on the main thread
        val executor = ContextCompat.getMainExecutor(activity)

        // Callback for authentication events
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                // Forward the success result to the caller
                onSuccess(result)
            }
            // You can add logging for error / failed if you want
        }

        // Create and return the BiometricPrompt
        return BiometricPrompt(activity, executor, callback)
    }

    /**
     * Creates the PromptInfo shown when the user is enabling
     * biometric sign-in (enrollment flow).
     *
     * @param activity The hosting activity (not used in this builder,
     *                 but kept for consistency / possible future changes).
     * @return Configured BiometricPrompt.PromptInfo for enrollment.
     */
    fun createPromptInfoForEnrollment(activity: AppCompatActivity): BiometricPrompt.PromptInfo {
        return BiometricPrompt.PromptInfo.Builder()
            .setTitle("Confirm fingerprint")
            .setSubtitle("Use your fingerprint to enable quick sign-in")
            .setNegativeButtonText("Cancel")
            .build()
    }

    /**
     * Creates the PromptInfo shown when the user is logging in
     * using biometrics (login flow).
     *
     * @param activity The hosting activity (not used directly here).
     * @return Configured BiometricPrompt.PromptInfo for login.
     */
    fun createPromptInfoForLogin(activity: AppCompatActivity): BiometricPrompt.PromptInfo {
        return BiometricPrompt.PromptInfo.Builder()
            .setTitle("Sign in with fingerprint")
            .setSubtitle("Use your fingerprint to sign in")
            .setNegativeButtonText("Use password instead")
            .build()
    }
}
//References
//Android Developer, n.d. Show a biometric authentication dialog. [Online]
//Available at: https://developer.android.com/identity/sign-in/biometric-auth
//[Accessed 14\ November 2025].


