package com.example.photoclique

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import kotlinx.coroutines.launch

/**
 * Screen that shows the activity (logs / events) for a specific album.
 */
class AlbumActivityPage : AppCompatActivity() {

    // Adapter for the RecyclerView that displays the activity items
    private lateinit var adapter: ActivityAdapter

    // TextView shown when there is no activity to display
    private lateinit var tvEmpty: TextView

    // Current album's ID (used to load activity from backend)
    private var albumId: String = ""

    // Current album's name (used for the title)
    private var albumName: String = ""

    /**
     * Called when the activity is first created.
     * Sets up the UI, reads the album ID/name from the Intent,
     * and triggers loading of the album activity.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_album_activity)

        // Get album information from the Intent extras
        albumId = intent.getStringExtra("albumId") ?: ""
        albumName = intent.getStringExtra("albumName") ?: "Album"

        // Update the title to show which album's activity is being viewed
        findViewById<TextView>(R.id.tvActivityTitle).text = "$albumName – Activity"

        // Set up RecyclerView with a linear layout and empty adapter
        val recycler = findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerActivity)
        recycler.layoutManager = LinearLayoutManager(this)
        adapter = ActivityAdapter(mutableListOf())
        recycler.adapter = adapter

        // View shown when there is no activity
        tvEmpty = findViewById(R.id.tvEmptyActivity)

        // If no albumId was passed in, show an error and close the screen
        if (albumId.isBlank()) {
            Toast.makeText(this, "Missing albumId", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Load the activity log for this album
        loadActivity()
    }

    /**
     * Loads the activity log for the current album from the server.
     * Runs in a coroutine, updates the adapter and shows a message if loading fails.
     */
    /**(Agarwal, 2024)*/
    private fun loadActivity() {
        lifecycleScope.launch {
            try {
                // Request the activity map from the REST API
                val map = FirebaseRestApi.service.listActivity(albumId) ?: emptyMap()

                // Sort activities by creation time (newest first)
                val list = map.values.sortedByDescending { it.createdAt }

                // Update the RecyclerView with the new list
                adapter.replaceAll(list)

                // Show "empty" text if there are no activity items
                tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                // Show a toast if the load fails for any reason
                Toast.makeText(
                    this@AlbumActivityPage,
                    "Load failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
//References
//Agarwal, S., 2024. Firebase REST API: Loading & Querying Data Simplified 101. [Online]
//Available at: https://hevodata.com/learn/firebase-rest-api/
//[Accessed 27 September 2025].