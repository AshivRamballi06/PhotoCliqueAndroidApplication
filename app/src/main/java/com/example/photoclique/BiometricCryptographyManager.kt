package com.example.photoclique

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.Charset
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Simple data holder for encrypted data.
 */
/*(Android Developer, n.d)*/
data class CiphertextWrapper(
    val ciphertext: ByteArray,
    val initializationVector: ByteArray
)

/**
 * Handles AES/GCM encryption and decryption using keys stored
 * in the Android Keystore and protected by biometrics / device credentials.
 */
object BiometricCryptographyManager {

    // Name of the Android Keystore
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    // Cipher transformation: AES in GCM mode with no padding
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    // Size of the AES key in bits
    private const val KEY_SIZE = 256

    /**
     * Creates and returns a Cipher instance initialised for ENCRYPTION.
     * If the key doesn't exist yet, it will be created in the Android Keystore.
     *
     * @param keyName Name of the key in the keystore.
     */
    fun getCipherForEncryption(keyName: String): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val secretKey = getOrCreateSecretKey(keyName)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher
    }

    /**
     * Creates and returns a Cipher instance initialised for DECRYPTION.
     * Uses the stored key + the IV that was used during encryption.
     */
    fun getCipherForDecryption(keyName: String, initializationVector: ByteArray): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val secretKey = getOrCreateSecretKey(keyName)
        val spec = GCMParameterSpec(128, initializationVector)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        return cipher
    }

    /**
     * Encrypts a plain text string using the provided cipher.
     */
    fun encryptData(plaintext: String, cipher: Cipher): CiphertextWrapper {
        val bytes = plaintext.toByteArray(Charset.forName("UTF-8"))
        val ciphertext = cipher.doFinal(bytes)
        return CiphertextWrapper(ciphertext, cipher.iv)
    }

    /**
     * Decrypts data using the provided cipher.
     */
    fun decryptData(wrapper: CiphertextWrapper, cipher: Cipher): String {
        val plaintext = cipher.doFinal(wrapper.ciphertext)
        return String(plaintext, Charset.forName("UTF-8"))
    }

    /**
     * Retrieves a SecretKey from the Android Keystore if it exists.
     * If it doesn't exist, a new AES key is generated and stored.
     */
    private fun getOrCreateSecretKey(keyName: String): SecretKey {
        // Load the keystore
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
            load(null)
        }

        // Reuse existing key if it exists
        (keyStore.getKey(keyName, null) as? SecretKey)?.let { return it }

        // Otherwise create a new key with the given parameters
        val params = KeyGenParameterSpec.Builder(
            keyName,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).apply {
            // Use GCM block mode with no padding
            setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            setKeySize(KEY_SIZE)

            // Key can only be used after user authentication
            // (biometrics or device credential, depending on system settings)
            setUserAuthenticationRequired(true)
        }.build()

        // Generate and store the key in the Android Keystore
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        keyGenerator.init(params)
        return keyGenerator.generateKey()
    }
}
//References
//Android Developer, n.d. Show a biometric authentication dialog. [Online]
//Available at: https://developer.android.com/identity/sign-in/biometric-auth
//[Accessed 14\ November 2025].


