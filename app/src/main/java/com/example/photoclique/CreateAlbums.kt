package com.example.photoclique

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Screen that allows the user to create a new album:
 * - Enter name & description
 * - Choose a cover image
 * - Upload album info to Firebase via REST
 */
class CreateAlbums : AppCompatActivity() {

    // Input fields
    private lateinit var etName: TextInputEditText
    private lateinit var etDesc: TextInputEditText

    // Image preview for selected cover
    private lateinit var ivPreview: ImageView

    // Buttons to pick image & create album
    private lateinit var btnPick: MaterialButton
    private lateinit var btnCreate: MaterialButton

    // Progress bar shown while saving
    private lateinit var progress: ProgressBar

    // URI of the picked cover image (from Storage/Documents)
    private var pickedUri: Uri? = null

    // ActivityResult launcher to pick an image from storage
    private val pickImage =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri ?: return@registerForActivityResult
            // Persist read permission so we can use this URI later
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }

            pickedUri = uri
            ivPreview.setImageURI(uri)
            toast("Selected image.")
        }

    /**
     * Called when the activity is created.
     * Sets up views and click listeners for picking an image and creating an album.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_create_albums)

        // Bind views
        etName = findViewById(R.id.etAlbumName)
        etDesc = findViewById(R.id.etAlbumDescription)
        ivPreview = findViewById(R.id.ivCoverPreview)
        btnPick = findViewById(R.id.btnPickImage)
        btnCreate = findViewById(R.id.btnCreateAlbum)
        progress = findViewById(R.id.progress)

        // Settings button → go to SettingsActivity
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Open system picker to select an album cover image
        btnPick.setOnClickListener { pickImage.launch(arrayOf("image/*")) }

        // Create album when user taps "Create"
        btnCreate.setOnClickListener { createAlbum() }
    }

    /**
     * Validates the input and, if valid, creates a new album:
     * - Downscales & encodes the cover image
     * - Builds an Album object
     * - Sends it to the backend via REST
     */
    private fun createAlbum() {
        val name  = etName.text?.toString()?.trim().orEmpty()
        val desc  = etDesc.text?.toString()?.trim().orEmpty()
        val email = FirebaseAuth.getInstance().currentUser?.email

        // Basic validation checks
        if (email.isNullOrBlank()) { toast("Please sign in first"); return }
        if (name.isEmpty()) { etName.error = "Required"; return }
        if (pickedUri == null) { toast("Please choose a cover image"); return }

        // Disable UI while we work
        setBusy(true)

        // Do network + image work in a coroutine
        lifecycleScope.launch {
            try {
                // Decode and downscale image off the main thread
                val base64 = withContext(Dispatchers.IO) {
                    val bmp = decodeAndDownscale(pickedUri!!, 1024)
                    encodeBase64Jpeg(bmp, 70)
                }

                // Create album model with random ID + join code
                val albumId = UUID.randomUUID().toString()
                val joinCode = randomJoinCode(8)
                val album = Album(
                    albumId = albumId,
                    ownerUserEmail = email,
                    albumName = name,
                    albumDescription = desc,
                    coverImageBase64 = base64,
                    joinCode = joinCode,
                    createdAt = System.currentTimeMillis()
                )

                // Save album to backend
                FirebaseRestApi.service.putAlbum(albumId, album)

                setBusy(false)
                toast("Album created 🎉")
                finish() // Close screen after success
            } catch (e: Exception) {
                setBusy(false)
                toast("Failed to save album: ${e.message}")
            }
        }
    }

    /**
     * Opens an input stream for the given URI, decodes it as a Bitmap,
     * and downscales it so the largest side is at most maxSizePx.
     */
    private fun decodeAndDownscale(uri: Uri, maxSizePx: Int): Bitmap {
        val input: InputStream = contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Cannot open image")
        input.use {
            // Decode from stream into a Bitmap
            val original = BitmapFactory.decodeStream(it) ?: error("Failed to decode image")
            val w = original.width
            val h = original.height

            // Calculate scale factor based on largest dimension
            val scale = max(1.0, max(w, h) / maxSizePx.toDouble())

            // If already small enough, return original
            if (scale <= 1.0) return original

            // Otherwise compute new dimensions and create a scaled bitmap
            val newW = (w / scale).roundToInt().coerceAtLeast(1)
            val newH = (h / scale).roundToInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(original, newW, newH, true)
        }
    }

    /**
     * Encodes a Bitmap to a Base64-encoded JPEG.
     */
    private fun encodeBase64Jpeg(bitmap: Bitmap, quality: Int = 70): String {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Generates a random invite / join code using a restricted character set
     */
    private fun randomJoinCode(len: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..len).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    /**
     * Enables/disables main buttons and toggles the progress bar visibility.
     */
    private fun setBusy(b: Boolean) {
        btnCreate.isEnabled = !b
        btnPick.isEnabled = !b
        progress.visibility = if (b) View.VISIBLE else View.GONE
    }

    /**
     * Convenience helper to show a long Toast message.
     */
    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
