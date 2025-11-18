// app/src/main/java/com/example/photoclique/AlbumPage.kt
package com.example.photoclique

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import com.example.photoclique.notifications.NotificationHelper

/**
 * AlbumPage
 *
 * This screen shows all images in a specific album and allows the user to:
 * - View album images
 * - Add new images (with optional filters)
 * - Share invite code
 * - View album activity
 * - Delete or download images
 * - Handle online/offline uploads with background syncing
 */
class AlbumPage : AppCompatActivity() {

    // REST + Offline
    // Lazy-initialized REST API service
    private val rest by lazy { FirebaseRestApi.service }

    // Local Room database instance
    private val dbLocal by lazy { AppDatabase.get(applicationContext) }

    // Repository that handles offline upload queue + syncing
    private val repo by lazy { OfflineUploadRepository(dbLocal.pendingUploadDao(), rest, applicationContext) }

    // UI views
    private lateinit var tvTitle: TextView
    private lateinit var tvEmpty: TextView
    private lateinit var recycler: androidx.recyclerview.widget.RecyclerView
    private lateinit var adapter: AlbumImagesAdapter

    // Album metadata passed into the page
    private var albumId: String = ""
    private var joinCode: String = ""
    private var albumName: String = ""

    // Upload dialog state (for adding a new image)
    private var uploadDialog: AlertDialog? = null
    private var dialogImageView: ImageView? = null
    private var dialogUploadBtn: Button? = null
    private var dialogDesc: EditText? = null
    private var btnAddFilter: Button? = null

    // Currently selected image and filter state
    private var selectedImageUri: Uri? = null
    private var originalBitmap: Bitmap? = null
    private var filteredBitmap: Bitmap? = null

    // Image picker for upload dialog
    // Launches the system picker and returns an image URI
    private val pickImageForDialog =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                // Save the selected image, decode to Bitmap, and show in the preview
                selectedImageUri = uri
                originalBitmap = decodeUriToBitmap(uri)
                filteredBitmap = null
                dialogImageView?.setImageBitmap(originalBitmap)

                // Enable upload + filter buttons only when we have an image
                dialogUploadBtn?.isEnabled = originalBitmap != null
                btnAddFilter?.isEnabled = originalBitmap != null
            }
        }

    /**
     * Called when the activity is created.
     * Sets up views, reads albumId from the intent, and kicks off loading album data.
     */
    /**(Android Developers, n.d)*/
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_album_page)

        // Get albumId from intent, close if missing
        albumId = intent.getStringExtra("albumId") ?: ""
        if (albumId.isEmpty()) {
            Toast.makeText(this, "Missing albumId", Toast.LENGTH_LONG).show()
            finish(); return
        }

        // Bind views
        tvTitle = findViewById(R.id.tvAlbumTitle)
        tvEmpty = findViewById(R.id.tvEmpty)

        // Set up grid of images (2 columns)
        recycler = findViewById(R.id.recyclerImages)
        recycler.layoutManager = GridLayoutManager(this, 2)
        adapter = AlbumImagesAdapter(
            mutableListOf(),
            onItemClick = { /* optional preview (not used here) */ },
            onMoreClick = { image -> showImageOptions(image) }
        )
        recycler.adapter = adapter

        // Settings button → go to SettingsActivity
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Invite button → share album invite code
        findViewById<Button>(R.id.btnInvite).setOnClickListener { shareInvite() }

        // Add images button → open upload dialog
        findViewById<Button>(R.id.btnAddImages).setOnClickListener { showUploadDialog() }

        // View activity button → open AlbumActivityPage for this album
        findViewById<Button>(R.id.btnViewActivity).setOnClickListener {
            startActivity(Intent(this, AlbumActivityPage::class.java).apply {
                putExtra("albumId", albumId)
                putExtra("albumName", albumName)
            })
        }

        // Load album header (name + join code) and image list
        loadAlbumHeader()
        loadImages()
    }

    /**
     * Loads the album header information (name and join code)
     * from the backend and updates the title.
     */
    private fun loadAlbumHeader() {
        lifecycleScope.launch {
            try {
                val album = rest.getAlbum(albumId)
                albumName = album?.albumName ?: "Album"
                joinCode = album?.joinCode ?: ""
                tvTitle.text = albumName
            } catch (e: Exception) {
                Toast.makeText(this@AlbumPage, "Failed to load album: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Loads all images for this album from the backend,
     * sorts them by creation time (newest first) and shows them in the grid.
     * Also toggles the empty state label visibility.
     */
    private fun loadImages() {
        lifecycleScope.launch {
            try {
                val map = rest.listImages(albumId) ?: emptyMap()
                val list = map.values.sortedByDescending { it.createdAt }
                adapter.replaceAll(list)

                // Show "empty" text if there are no images
                tvEmpty.visibility =
                    if (list.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
            } catch (e: Exception) {
                Toast.makeText(this@AlbumPage, "Load failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Shares the album invite code via WhatsApp if available,
     * otherwise uses the generic share chooser.
     * Also copies the join code to the clipboard.
     */
    private fun shareInvite() {
        if (joinCode.isNotEmpty()) {
            // Copy join code to clipboard
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Join Code", joinCode))
            Toast.makeText(this, "Join code copied", Toast.LENGTH_SHORT).show()
        }

        // Create deeplink text to share
        val deeplink = "https://photoclique.app/join?code=$joinCode"
        val text = "Join my Photo Clique album \"$albumName\" with this code: $joinCode\n$deeplink"

        // Try share via WhatsApp first
        val whatsapp = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            `package` = "com.whatsapp"
        }

        if (whatsapp.resolveActivity(packageManager) != null) {
            startActivity(whatsapp)
        } else {
            // Fall back to generic share chooser
            startActivity(
                Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    },
                    "Share invite"
                )
            )
        }
    }

    //Upload dialog

    /**
     * Opens a dialog that lets the user:
     * - pick an image
     * - optionally apply a filter
     * - upload the image (online) or queue it (offline)
     */
    private fun showUploadDialog() {
        // Inflate dialog layout
        val view = layoutInflater.inflate(R.layout.dialog_upload_image, null, false)

        // Bind dialog views
        dialogImageView = view.findViewById(R.id.imgPreview)
        dialogUploadBtn = view.findViewById(R.id.btnUpload)
        dialogDesc = view.findViewById(R.id.etDescription)
        val btnOpenPicker = view.findViewById<Button>(R.id.btnOpenPicker)
        btnAddFilter = view.findViewById(R.id.btnAddFilter)

        // Reset image state for a fresh upload
        selectedImageUri = null
        originalBitmap = null
        filteredBitmap = null
        dialogUploadBtn?.isEnabled = false
        btnAddFilter?.isEnabled = false

        // Open gallery / image picker
        btnOpenPicker.setOnClickListener { pickImageForDialog.launch("image/*") }

        // Open filter dialog to edit the selected image
        btnAddFilter?.setOnClickListener {
            val base = filteredBitmap ?: originalBitmap
            if (base == null) {
                Toast.makeText(this, "Pick an image first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showFilterDialog(base)
        }

        // Upload button inside dialog
        dialogUploadBtn?.setOnClickListener {
            val bmp = filteredBitmap ?: originalBitmap
            if (bmp == null) {
                Toast.makeText(this, "Please choose an image", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val desc = dialogDesc?.text?.toString()?.trim().orEmpty()
            val base64 = bitmapToBase64(bmp)

            // Decide whether to upload now or queue for later
            uploadOrQueue(base64, desc)
            uploadDialog?.dismiss()
        }

        // Create and show dialog with transparent background
        uploadDialog = AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(true)
            .create()
            .also {
                it.window?.setBackgroundDrawableResource(android.R.color.transparent)
                it.show()
            }
    }

    /**
     * Shows a dialog that allows the user to apply simple filters
     * (none, black & white, sepia, contrast, brightness) to the selected image.
     * When user clicks Apply, updates the main upload dialog preview.
     */
    private fun showFilterDialog(source: Bitmap) {
        val view = layoutInflater.inflate(R.layout.dialog_filter_image, null, false)
        val preview = view.findViewById<ImageView>(R.id.imgPreviewFilter)
        val btnNone     = view.findViewById<Button>(R.id.btnNone)
        val btnBW       = view.findViewById<Button>(R.id.btnBW)
        val btnSepia    = view.findViewById<Button>(R.id.btnSepia)
        val btnContrast = view.findViewById<Button>(R.id.btnContrast)
        val btnBright   = view.findViewById<Button>(R.id.btnBright)
        val btnApply    = view.findViewById<Button>(R.id.btnApplyFilter)

        // Start with a copy of the original image
        var working = source.copy(Bitmap.Config.ARGB_8888, true)
        preview.setImageBitmap(working)

        // Each button applies a different filter
        btnNone.setOnClickListener {
            working = source.copy(Bitmap.Config.ARGB_8888, true)
            preview.setImageBitmap(working)
        }
        btnBW.setOnClickListener {
            working = applyColorMatrix(source, bwMatrix())
            preview.setImageBitmap(working)
        }
        btnSepia.setOnClickListener {
            working = applyColorMatrix(source, sepiaMatrix())
            preview.setImageBitmap(working)
        }
        btnContrast.setOnClickListener {
            working = applyColorMatrix(source, contrastMatrix(1.3f))
            preview.setImageBitmap(working)
        }
        btnBright.setOnClickListener {
            working = applyColorMatrix(source, brightnessMatrix(30f))
            preview.setImageBitmap(working)
        }

        // Show filter dialog
        val dlg = AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(true)
            .create()
            .also {
                it.window?.setBackgroundDrawableResource(android.R.color.transparent)
                it.show()
            }

        // Apply the chosen filter and update the main dialog image preview
        btnApply.setOnClickListener {
            filteredBitmap = working
            dialogImageView?.setImageBitmap(filteredBitmap)
            dlg.dismiss()
        }
    }

    /**
     * Uploads the image if the device is online, or queues it for offline
     * syncing if the device is offline or the upload fails.
     * Also logs activity and shows local notifications.
     */
    private fun uploadOrQueue(base64: String, description: String) {
        val email = FirebaseAuth.getInstance().currentUser?.email ?: "unknown@user"
        val now = System.currentTimeMillis()
        val imageId = now.toString()

        if (isOnline()) {
            // Online: try upload immediately
            lifecycleScope.launch {
                try {
                    // Upload the image to the album
                    rest.putImage(
                        albumId = albumId,
                        imageId = imageId,
                        image = AlbumImage(
                            albumImageId = imageId,
                            albumId = albumId,
                            uploaderUserEmail = email,
                            imageDescription = description,
                            imageBase64 = base64,
                            createdAt = now
                        )
                    )

                    // Log an "upload" activity for this album
                    //(Chugh, 2022)
                    rest.putActivity(
                        albumId = albumId,
                        eventId = "ev_$now",
                        event = AlbumActivityEvent(
                            eventId = "ev_$now",
                            albumId = albumId,
                            type = "upload",
                            actorEmail = email,
                            message = "$email added a memory to your album",
                            createdAt = now
                        )
                    )

                    // Local notification: upload succeeded
                    NotificationHelper.showAlbumActivityNotification(
                        this@AlbumPage,
                        title = "New memory added",
                        body = "$email added a memory to $albumName"
                    )

                    Toast.makeText(this@AlbumPage, "Image added", Toast.LENGTH_SHORT).show()
                    loadImages()
                } catch (e: Exception) {
                    // If upload fails while online, fall back to offline queue
                    queueOffline(base64, description, now, email)

                    // Local notification: saved offline
                    NotificationHelper.showAlbumActivityNotification(
                        this@AlbumPage,
                        title = "Memory saved offline",
                        body = "$email added a memory to $albumName (offline)"
                    )

                    Toast.makeText(
                        this@AlbumPage,
                        "Saved offline (will sync when online)",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            // Completely offline: directly queue upload for later
            queueOffline(base64, description, now, email)

            // Local notification: queued because no internet
            NotificationHelper.showAlbumActivityNotification(
                this@AlbumPage,
                title = "No internet",
                body = "$email added a memory to $albumName (queued offline)"
            )

            Toast.makeText(this, "No internet — saved offline", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Queues an upload in the local Room database and schedules a
     * WorkManager job that will sync when network is available.
     */
    private fun queueOffline(base64: String, description: String, createdAt: Long, email: String) {
        lifecycleScope.launch {
            // Insert into pending uploads table
            repo.enqueue(
                PendingUploadEntity(
                    id = 0L,
                    albumId = albumId,
                    uploaderEmail = email,
                    description = description,
                    base64 = base64,
                    createdAt = createdAt
                )
            )

            // Only run the worker when device has a network connection
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            // Enqueue a one-time sync worker
            WorkManager.getInstance(applicationContext)
                .enqueue(
                    OneTimeWorkRequestBuilder<SyncWorker>()
                        .setConstraints(constraints)
                        .build()
                )
        }
    }

    /**
     * Shows an options dialog for a single image:
     * - Delete image
     * - Download image to device storage
     */
    private fun showImageOptions(img: AlbumImage) {
        val options = arrayOf("Delete image", "Download image")
        AlertDialog.Builder(this)
            .setTitle("Photo options")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> deleteImage(img)
                    1 -> downloadImage(img)
                }
            }
            .show()
    }

    /**
     * Deletes an image from the album using the REST API,
     * then refreshes the list if successful.
     */
    private fun deleteImage(img: AlbumImage) {
        if (img.albumImageId.isBlank()) {
            Toast.makeText(this, "Invalid image id", Toast.LENGTH_LONG).show()
            return
        }

        lifecycleScope.launch {
            try {
                rest.deleteImage(albumId, img.albumImageId)
                Toast.makeText(this@AlbumPage, "Image deleted", Toast.LENGTH_SHORT).show()
                loadImages()
            } catch (e: Exception) {
                Toast.makeText(this@AlbumPage, "Delete failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Downloads an image (from Base64) and saves it to the device's
     * Photos / Pictures folder, under a "PhotoClique" directory.
     */
    private fun downloadImage(img: AlbumImage) {
        if (img.imageBase64.isBlank()) {
            Toast.makeText(this, "No image data", Toast.LENGTH_LONG).show()
            return
        }
        try {
            // Decode Base64 to bytes
            val bytes = Base64.decode(img.imageBase64, Base64.DEFAULT)

            // Build a file name based on album name + image ID
            val fileName = "${albumName}_${img.albumImageId.ifBlank { System.currentTimeMillis().toString() }}.jpg"

            // Insert into MediaStore so it appears in gallery
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + "/PhotoClique"
                    )
                }
            }

            val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            }
            Toast.makeText(this, "Saved to Photos", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Download failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    //Utils

    /**
     * Checks if the device currently has an active internet connection
     * over Wi-Fi, cellular, or Ethernet.
     */
    private fun isOnline(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    /**
     * Safely decodes a content Uri into a Bitmap,
     * or returns null if decoding fails.
     */
    private fun decodeUriToBitmap(uri: Uri): Bitmap? =
        try {
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } catch (_: Exception) {
            null
        }

    /**
     * Compresses a Bitmap to JPEG and converts it to a Base64 string.
     */
    private fun bitmapToBase64(bmp: Bitmap): String {
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, baos)
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Applies a ColorMatrix to a Bitmap and returns a new, filtered Bitmap.
     */
    private fun applyColorMatrix(src: Bitmap, matrix: ColorMatrix): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * ColorMatrix for a simple black & white / grayscale effect.
     */
    private fun bwMatrix() = ColorMatrix(
        floatArrayOf(
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0f,    0f,    0f,    1f, 0f
        )
    )

    /**
     * ColorMatrix for a sepia tone effect.
     */
    private fun sepiaMatrix() = ColorMatrix(
        floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f,     0f,     0f,     1f, 0f
        )
    )

    /**
     * ColorMatrix that adjusts overall contrast of the image.
     */
    private fun contrastMatrix(contrast: Float): ColorMatrix {
        val scale = contrast
        val translate = (-.5f * scale + .5f) * 255f
        return ColorMatrix(
            floatArrayOf(
                scale, 0f,    0f,    0f, translate,
                0f,    scale, 0f,    0f, translate,
                0f,    0f,    scale, 0f, translate,
                0f,    0f,    0f,    1f, 0f
            )
        )
    }

    /**
     * ColorMatrix that increases or decreases the brightness of the image
     */
    private fun brightnessMatrix(delta: Float) = ColorMatrix(
        floatArrayOf(
            1f, 0f, 0f, 0f, delta,
            0f, 1f, 0f, 0f, delta,
            0f, 0f, 1f, 0f, delta,
            0f, 0f, 0f, 1f, 0f
        )
    )
}
//References
//Android Developers, n.d. The activity lifecycle. [Online]
//Available at: https://developer.android.com/guide/components/activities/activity-lifecycle
//[Accessed 26 September 2025].
//Chugh, A., 2022. Kotlin Visibility Modifiers - public, protected, internal, private. [Online]
//Available at: https://www.digitalocean.com/community/tutorials/kotlin-visibility-modifiers-public-protected-internal-private
//[Accessed 28 September 2025].