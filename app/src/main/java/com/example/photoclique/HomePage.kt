package com.example.photoclique

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.photoclique.notifications.NotificationPermissionHelper
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * HomePage
 *
 * Main screen after sign-in where the user:
 * - Sees their own albums
 * - Navigates to create a new album
 * - Navigates to invited albums
 * - Opens Settings
 */
/*(Material Design, n.d)*/
class HomePage : AppCompatActivity() {

    // RecyclerView that displays the user's albums
    private lateinit var recycler: RecyclerView

    // Adapter for the albums list
    private lateinit var adapter: AlbumsAdapter

    // Text shown when the user has no albums
    private lateinit var tvEmpty: TextView

    /**
     * Called when the activity is created.
     * Sets up notification permissions, click listeners and album list.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_page)

        // Ask for notification permission on Android 13 or higher so album notifications can appear
        NotificationPermissionHelper.ensurePermission(this)

        // Settings button to go to Settings screen
        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // FAB to go to CreateAlbums screen
        findViewById<FloatingActionButton>(R.id.fabCreateAlbum).setOnClickListener {
            startActivity(Intent(this, CreateAlbums::class.java))
        }

        // "Invited albums" text to go to list of albums where user is a guest
        findViewById<TextView>(R.id.btnInvitedAlbums).setOnClickListener {
            startActivity(Intent(this, InvitedAlbumsActivity::class.java))
        }

        // Set up RecyclerView for albums
        recycler = findViewById(R.id.recyclerAlbums)
        recycler.layoutManager = LinearLayoutManager(this)

        // When an album is clicked, open AlbumPage for that album
        adapter = AlbumsAdapter(mutableListOf()) { album ->
            startActivity(
                Intent(this, AlbumPage::class.java)
                    .putExtra("albumId", album.albumId)
            )
        }
        recycler.adapter = adapter

        // Empty state label
        tvEmpty = findViewById(R.id.tvEmpty)

        // Load albums owned by the current user
        loadMyAlbums()
    }

    /**
     * Loads albums where the current user is the owner from Firebase Realtime Database,
     * and updates the RecyclerView + empty state.
     */
    private fun loadMyAlbums() {
        val email = FirebaseAuth.getInstance().currentUser?.email
        if (email.isNullOrBlank()) {
            // If user is not logged in, show message and empty state
            Toast.makeText(this, "Please sign in first", Toast.LENGTH_LONG).show()
            adapter.replaceAll(emptyList())
            tvEmpty.visibility = View.VISIBLE
            return
        }

        lifecycleScope.launch {
            try {
                val map = FirebaseRestApi.service.listOwnerAlbums(
                    equalToQuoted = "\"$email\""
                )

                // Sort albums by creation time (newest first)
                val list = map?.values?.sortedByDescending { it.createdAt } ?: emptyList()

                // Update adapter and toggle empty label
                adapter.replaceAll(list)
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                Toast.makeText(
                    this@HomePage,
                    "Load failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
//References
//Material Design, n.d. Android permissions. [Online]
//Available at: https://m2.material.io/design/platform-guidance/android-permissions.html
//[Accessed 15 November 2025].


