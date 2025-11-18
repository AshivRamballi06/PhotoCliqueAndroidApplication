package com.example.photoclique

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.*
import com.google.firebase.database.FirebaseDatabase

/**
 * SignInActivity
 *
 * Handles:
 * - Email/password sign-in
 * - Google sign-in
 * - Biometric (fingerprint) sign-in using stored encrypted password
 * - Password reset
 */
class SignInActivity : AppCompatActivity() {

    // Firebase Auth instance
    private lateinit var auth: FirebaseAuth

    // Google sign-in client
    private lateinit var gClient: GoogleSignInClient

    // UI views
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var btnSignIn: Button
    private lateinit var btnFingerprintSignIn: Button
    private lateinit var progressBar: ProgressBar

    // Keystore alias used for biometric cryptography
    private val BIOMETRIC_KEY_NAME = "photoclique_biometric_key"

    // Google Sign-In launcher
    // Uses Activity Result API to handle Google sign-in intent result
    /** (Firebase, n.d) */
    private val googleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            if (account == null || account.idToken.isNullOrEmpty()) {
                Toast.makeText(
                    this,
                    "No ID token. Check SHA-1 & google-services.json",
                    Toast.LENGTH_LONG
                ).show()
                return@registerForActivityResult
            }
            // Authenticate with Firebase using the retrieved ID token
            firebaseAuthWithGoogle(account.idToken!!)
        } catch (e: ApiException) {
            val code = e.statusCode
            Toast.makeText(
                this,
                "Google sign-in failed: code=$code",
                Toast.LENGTH_LONG
            ).show()

            // More detailed messages for common error codes
            when (code) {
                7 -> Toast.makeText(
                    this,
                    "NETWORK_ERROR: check internet.",
                    Toast.LENGTH_SHORT
                ).show()

                10 -> Toast.makeText(
                    this,
                    "DEVELOPER_ERROR: SHA-1 / client ID mismatch.",
                    Toast.LENGTH_SHORT
                ).show()

                12500 -> Toast.makeText(
                    this,
                    "Sign in failed (client config).",
                    Toast.LENGTH_SHORT
                ).show()

                12501 -> Toast.makeText(
                    this,
                    "Canceled by user.",
                    Toast.LENGTH_SHORT
                ).show()

                12502 -> Toast.makeText(
                    this,
                    "Sign-in already in progress.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Google sign-in failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /**
     * Sets up UI, Firebase auth, Google sign-in, and click listeners.
     */
    /**(Softacom Information , 2024)*/
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sign_in)

        auth = FirebaseAuth.getInstance()

        // --- Configure Google Sign-In ---
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id)) // from google-services.json
            .requestEmail()
            .build()
        gClient = GoogleSignIn.getClient(this, gso)

        // Bind UI views
        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        btnSignIn = findViewById(R.id.btnSignIn)
        btnFingerprintSignIn = findViewById(R.id.btnFingerprintSignIn)
        progressBar = findViewById(R.id.progressBar)

        // Normal email/password sign in
        btnSignIn.setOnClickListener {
            signInWithEmailPassword()
        }

        // Go to create account screen
        findViewById<TextView>(R.id.tvCreateAccount).setOnClickListener {
            startActivity(Intent(this, CreateAccount::class.java))
        }

        // Forgot password: sends Firebase reset email
        findViewById<TextView>(R.id.tvForgotPassword)?.setOnClickListener {
            val email = etEmail.text.toString().trim()
            if (email.isEmpty()) {
                Toast.makeText(this, "Enter email first", Toast.LENGTH_SHORT).show()
            } else {
                auth.sendPasswordResetEmail(email)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Toast.makeText(
                                this,
                                "Password reset email sent",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            Toast.makeText(
                                this,
                                "Failed: ${task.exception?.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            }
        }

        // Google Sign-In Button
        val btnGoogle = findViewById<Button>(R.id.btnGoogle)
        btnGoogle.setOnClickListener {
            // Optional: sign out cached account so user can choose each time
            gClient.signOut().addOnCompleteListener {
                googleLauncher.launch(gClient.signInIntent)
            }
        }

        // Fingerprint sign-in – requires typed email & previously enrolled biometric
        btnFingerprintSignIn.setOnClickListener {
            startBiometricLogin()
        }
    }

    /**
     * Reads email & password from EditTexts and validates them
     * before proceeding with sign-in.
     */
    private fun signInWithEmailPassword() {
        val email = etEmail.text.toString().trim()
        val password = etPassword.text.toString().trim()

        if (email.isEmpty()) {
            etEmail.error = "Email required"
            etEmail.requestFocus()
            return
        }
        if (password.isEmpty()) {
            etPassword.error = "Password required"
            etPassword.requestFocus()
            return
        }

        signInWithCredentials(email, password)
    }

    /**
     * Shared sign-in logic used by:
     * - normal email/password sign-in
     * - biometric sign-in (decrypted password)
     *
     * On success, it verifies that a UserAccounts profile exists.
     */
    private fun signInWithCredentials(email: String, password: String) {
        // Show loading state
        progressBar.visibility = View.VISIBLE
        btnSignIn.isEnabled = false
        btnFingerprintSignIn.isEnabled = false

        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                // Restore UI state
                progressBar.visibility = View.GONE
                btnSignIn.isEnabled = true
                btnFingerprintSignIn.isEnabled = true

                if (task.isSuccessful) {
                    // After successful sign-in, verify user exists in Realtime DB
                    verifyProfileOrBlock {
                        Toast.makeText(this, "Signed in ✅", Toast.LENGTH_SHORT).show()
                        goHome()
                    }
                } else {
                    Toast.makeText(
                        this,
                        task.exception?.localizedMessage ?: "Sign-in failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
    }

    /**
     * Starts the biometric login flow:
     * - Requires the user to type the email first
     * - Loads encrypted password for that email (if stored)
     * - Shows BiometricPrompt to decrypt and then calls signInWithCredentials
     */
    private fun startBiometricLogin() {
        val typedEmail = etEmail.text.toString().trim()

        // Require email to be typed so we know which stored password to use
        if (typedEmail.isEmpty()) {
            Toast.makeText(
                this,
                "Enter the email linked to your fingerprint first.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        // Load encrypted password wrapper for THIS email
        val wrapper = BiometricStorage.load(this, typedEmail)
        if (wrapper == null) {
            Toast.makeText(
                this,
                "No fingerprint login configured for $typedEmail. Enable it in Settings.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        // Prepare cipher for decryption using stored IV
        val cipher = BiometricCryptographyManager.getCipherForDecryption(
            BIOMETRIC_KEY_NAME,
            wrapper.initializationVector
        )
        val cryptoObject = BiometricPrompt.CryptoObject(cipher)

        // Create BiometricPrompt with success callback
        val biometricPrompt = BiometricPromptUtils.createBiometricPrompt(
            activity = this
        ) { result ->
            val authCipher = result.cryptoObject?.cipher
            if (authCipher != null) {
                // Decrypt password using cipher tied to successful biometric auth
                val password =
                    BiometricCryptographyManager.decryptData(wrapper, authCipher)

                // Use typed email + decrypted password to sign in
                signInWithCredentials(typedEmail, password)
            } else {
                Toast.makeText(
                    this,
                    "No cipher from biometric result",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        // Configure and show the biometric prompt UI
        val promptInfo = BiometricPromptUtils.createPromptInfoForLogin(this)
        biometricPrompt.authenticate(promptInfo, cryptoObject)
    }

    // Google sign-n helpers

    /**
     * Verifies that the signed-in Firebase user also exists in the Realtime Database
     * under /UserAccounts/<uid>. If not, signs out and blocks access.
     *
     * @param onAllowed callback to run if profile exists (defaults to goHome()).
     */
    private fun verifyProfileOrBlock(onAllowed: () -> Unit = { goHome() }) {
        val user = FirebaseAuth.getInstance().currentUser
        val uid = user?.uid
        if (uid.isNullOrEmpty()) {
            Toast.makeText(this, "Auth error: missing user.", Toast.LENGTH_LONG).show()
            return
        }

        FirebaseDatabase.getInstance()
            .getReference("UserAccounts")
            .child(uid)
            .get()
            .addOnSuccessListener { snap ->
                if (snap.exists()) {
                    onAllowed()
                } else {
                    // If no profile node, block access and sign out
                    FirebaseAuth.getInstance().signOut()
                    gClient.signOut()
                    Toast.makeText(
                        this,
                        "You do not have an account. Please create an account first.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .addOnFailureListener { e ->
                // On error, also sign out and block
                FirebaseAuth.getInstance().signOut()
                gClient.signOut()
                Toast.makeText(
                    this,
                    "Sign-in check failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    /**
     * Authenticates the Google user with Firebase using the provided ID token,
     * then checks the Realtime Database profile.
     */
    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        FirebaseAuth.getInstance().signInWithCredential(credential)
            .addOnSuccessListener {
                // After Firebase sign-in, confirm that a UserAccounts profile exists
                verifyProfileOrBlock()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Google sign-in failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    /**
     * Navigates to the HomePage activity and finishes this sign-in screen
     * so the user can't go back to it via back button.
     */
    private fun goHome() {
        startActivity(Intent(this, HomePage::class.java))
        finish()
    }
}
//References
//Firebase, n.d. Authenticate with Google on Android. [Online]
//Available at: https://firebase.google.com/docs/auth/android/google-signin
//[Accessed 26 September 2025].
//Softacom Information , 2024. How To Use The Firebase API To Add, Read, and Delete Data In A Realtime Document-Oriented Database. [Online]
//Available at: https://blogs.embarcadero.com/how-to-use-the-firebase-api-to-add-read-and-delete-data-in-a-realtime-document-oriented-database/
//[Accessed 26 September 2025].