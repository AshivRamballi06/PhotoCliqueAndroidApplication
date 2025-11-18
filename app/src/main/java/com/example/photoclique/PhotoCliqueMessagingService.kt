package com.example.photoclique.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Service that integrates Firebase Cloud Messaging (FCM) with PhotoClique.
 *
 * Responsibilities:
 * - Listen for new FCM registration tokens and store them under the user in Realtime DB
 * - Receive push messages and show them as local notifications
 */
class PhotoCliqueMessagingService : FirebaseMessagingService() {

    // Firebase Auth used to identify the current user
    private val auth by lazy { FirebaseAuth.getInstance() }

    // Root reference to Firebase Realtime Database
    private val db by lazy { FirebaseDatabase.getInstance().reference }

    /**
     * Called whenever a new FCM token is generated for this device.
     *
     * We store the token under /UserAccounts/{uid}/fcmToken so that a backend/server
     * can send direct notifications to this user.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "New FCM token: $token")

        // Only save the token if a user is currently logged in
        val uid = auth.currentUser?.uid ?: return
        db.child("UserAccounts").child(uid).child("fcmToken").setValue(token)
    }

    /**
     * Called when an FCM push message is received while the app is in the foreground
     * (and sometimes background, depending on message type).
     *
     * We read the title/body either from:
     * - the notification payload, or
     * - the data payload (for FCM v1 / custom messages),
     * and then show a local notification via NotificationHelper.
     */
    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        // Prefer notification payload; fall back to data payload; default text if missing
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Album update"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "There was an update in one of your albums."

        // Show a local notification for this message
        NotificationHelper.showAlbumActivityNotification(
            context = this,
            title = title,
            body = body
        )
    }
}
