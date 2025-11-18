package com.example.photoclique.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PhotoCliqueMessagingService : FirebaseMessagingService() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseDatabase.getInstance().reference }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "New FCM token: $token")

        // Save the token under the current user so the server can send notifications
        val uid = auth.currentUser?.uid ?: return
        db.child("UserAccounts").child(uid).child("fcmToken").setValue(token)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        // We expect FCM v1 messages to carry notification + data
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "Album update"

        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "There was an update in one of your albums."

        NotificationHelper.showAlbumActivityNotification(
            context = this,
            title = title,
            body = body
        )
    }
}
