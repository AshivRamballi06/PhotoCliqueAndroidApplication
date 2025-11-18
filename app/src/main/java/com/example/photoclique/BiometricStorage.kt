package com.example.photoclique

import android.content.Context
import android.util.Base64

/**
 * Stores encrypted passwords per email address using SharedPreferences.
 *
 * For each email we store:
 *   cipher_<email>  → Base64 of ciphertext
 *   iv_<email>      → Base64 of initialization vector
 */
object BiometricStorage {

    // Name of the SharedPreferences file
    private const val PREFS_NAME = "biometric_prefs"

    // Key used to store ciphertext for a given email
    private fun keyCipher(email: String) = "cipher_" + email.trim().lowercase()

    // Key used to store IV for a given email
    private fun keyIv(email: String) = "iv_" + email.trim().lowercase()

    /**
     * Saves the encrypted password + IV for the given email into SharedPreferences.
     */
    fun save(
        context: Context,
        email: String,
        wrapper: CiphertextWrapper
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Encode raw bytes as Base64 strings for storage
        val ciphertextBase64 =
            Base64.encodeToString(wrapper.ciphertext, Base64.NO_WRAP)
        val ivBase64 =
            Base64.encodeToString(wrapper.initializationVector, Base64.NO_WRAP)

        // Persist values in SharedPreferences
        prefs.edit()
            .putString(keyCipher(email), ciphertextBase64)
            .putString(keyIv(email), ivBase64)
            .apply()
    }

    /**
     * Loads the encrypted password + IV for the given email.
     */
    fun load(context: Context, email: String): CiphertextWrapper? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ciphertextBase64 = prefs.getString(keyCipher(email), null)
        val ivBase64 = prefs.getString(keyIv(email), null)

        // If either value is missing, treat as not configured
        if (ciphertextBase64.isNullOrBlank() || ivBase64.isNullOrBlank()) {
            return null
        }

        // Decode Base64 back into raw bytes
        val ciphertext = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)

        return CiphertextWrapper(ciphertext, iv)
    }

    /**
     * Clears stored encrypted data for the given email.
     */
    fun clear(context: Context, email: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(keyCipher(email))
            .remove(keyIv(email))
            .apply()
    }

    /**
     * Checks if biometric storage has been configured for this email.
     */
    fun isConfigured(context: Context, email: String): Boolean {
        return load(context, email) != null
    }
}
