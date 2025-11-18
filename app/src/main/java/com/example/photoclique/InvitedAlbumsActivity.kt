package com.example.photoclique

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.photoclique.notifications.NotificationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

/**
 * InvitedAlbumsActivity
 *
 * Screen that shows albums the current user was invited to (i.e. not owner).
 * - Lists all albums from UserMemberships
 * - Allows joining a new album via invitation code
 * - After joining, album appears in the invited list and logs activity
 */
class InvitedAlbumsActivity : AppCompatActivity() {

    // RecyclerView showing invited albums
    private lateinit var recycler: RecyclerView

    // Shared adapter type used for album lists
    private lateinit var adapter: AlbumsAdapter

    // Text shown when there are no invited albums
    private lateinit var tvEmpty: TextView

    // Firebase Auth instance
    private val auth by lazy { FirebaseAuth.getInstance() }

    /**
     * Called when the activity is created.
     * Sets up RecyclerView, adapter, join button and loads invited albums.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_invited_albums)

        recycler = findViewById(R.id.recyclerInvited)
        tvEmpty = findViewById(R.id.tvEmptyInvited)

        // Vertical list of invited albums
        recycler.layoutManager = LinearLayoutManager(this)

        // Clicking an album opens it in GuestAlbumPage
        adapter = AlbumsAdapter(mutableListOf()) { album ->
            startActivity(
                Intent(this, GuestAlbumPage::class.java)
                    .putExtra("albumId", album.albumId)
            )
        }
        recycler.adapter = adapter

        // Join album button: opens a dialog to enter a join code
        findViewById<Button>(R.id.btnJoinAlbum).setOnClickListener { showJoinDialog() }

        // Initial load of albums user is a member of
        loadInvitedAlbums()
    }

    /**
     * Loads all albums where the current user is a member (UserMemberships),
     * then fetches each album and displays them in the list.
     */
    private fun loadInvitedAlbums() {
        val uid = auth.currentUser?.uid ?: run {
            Toast.makeText(this, "Please sign in first", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        lifecycleScope.launch {
            try {
                // Map of albumId -> UserMembership
                val memberships = FirebaseRestApi.service.listMemberships(uid) ?: emptyMap()
                val albumIds = memberships.keys.toList()

                // If no memberships, show empty state
                if (albumIds.isEmpty()) {
                    adapter.replaceAll(emptyList())
                    tvEmpty.visibility = View.VISIBLE
                    return@launch
                }

                // Fetch full Album objects for each ID
                val results = mutableListOf<Album>()
                for (aid in albumIds) {
                    FirebaseRestApi.service.getAlbum(aid)?.let(results::add)
                }

                // Newest albums first
                results.sortByDescending { it.createdAt }
                adapter.replaceAll(results)
                tvEmpty.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
            } catch (e: Exception) {
                Toast.makeText(
                    this@InvitedAlbumsActivity,
                    "Load failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    /**
     * Shows a dialog where the user can enter an album invitation code.
     */
    private fun showJoinDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_join_album, null)
        val etCode = view.findViewById<EditText>(R.id.etJoinCode)
        val btnJoin = view.findViewById<Button>(R.id.btnJoinNow)

        // Create a transparent-background dialog with the custom view
        val dlg = AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(true)
            .create()
            .also {
                it.window?.setBackgroundDrawableResource(android.R.color.transparent)
                it.show()
            }

        // When user taps Join, validate and attempt to join via code
        btnJoin.setOnClickListener {
            val code = etCode.text.toString().trim()
            if (code.isEmpty()) {
                etCode.error = "Enter the invitation code"
                return@setOnClickListener
            }

            // Attempt REST join, then show result
            joinByCode(code) { ok, msg ->
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (ok) {
                    dlg.dismiss()
                    loadInvitedAlbums()
                }
            }
        }
    }

    /**
     * REST: find album by joinCode, write membership nodes, log activity,
     * and show a local popup notification once join succeeds.
     */
    private fun joinByCode(code: String, cb: (Boolean, String) -> Unit) {
        val user = auth.currentUser ?: return cb(false, "Please sign in.")
        val uid = user.uid
        val email = user.email ?: "unknown@user"
        val now = System.currentTimeMillis()

        lifecycleScope.launch {
            try {
                // Query albums where joinCode
                val found = FirebaseRestApi.service.findByJoinCode(
                    equalToQuoted = "\"$code\""
                ) ?: emptyMap()

                if (found.isEmpty()) {
                    cb(false, "Invalid code.")
                    return@launch
                }

                // We expect map of albumId to Album
                val albumId = found.keys.first()
                val album = found.values.firstOrNull()
                val albumName = album?.albumName ?: "your album"

                // 1) Membership under AlbumMembers
                FirebaseRestApi.service.putAlbumMember(
                    albumId = albumId,
                    uid = uid,
                    member = AlbumMember(
                        email = email,
                        role = "member",
                        joinedAt = now
                    )
                )

                // 2) Membership under UserMemberships
                FirebaseRestApi.service.putUserMembership(
                    uid = uid,
                    albumId = albumId,
                    membership = UserMembership(
                        albumId = albumId,
                        role = "member",
                        joinedAt = now
                    )
                )

                // 3) Log join activity for this album
                val eventId = System.currentTimeMillis().toString()
                FirebaseRestApi.service.putActivity(
                    albumId = albumId,
                    eventId = eventId,
                    event = AlbumActivityEvent(
                        eventId = eventId,
                        albumId = albumId,
                        type = "join",
                        actorEmail = email,
                        message = "$email joined your album",
                        createdAt = now
                    )
                )

                // 4) Local popup notification for join success
                NotificationHelper.showAlbumActivityNotification(
                    this@InvitedAlbumsActivity,
                    title = "Joined album",
                    body = "$email joined $albumName"
                )

                cb(true, "Joined 🎉")
            } catch (e: Exception) {
                cb(false, "Join failed: ${e.message}")
            }
        }
    }
}
