package com.example.photoclique.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.photoclique.HomePage
import com.example.photoclique.R

/*(Gaur, 2025)*/
object NotificationHelper {

    // High-importance channel to heads-up banner + notification panel
    const val CHANNEL_ID_ALBUM_ACTIVITY = "album_activity_channel_v2"
    private const val CHANNEL_NAME = "Album activity"
    private const val CHANNEL_DESC =
        "Notifications when someone joins or adds a memory"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (manager.getNotificationChannel(CHANNEL_ID_ALBUM_ACTIVITY) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_ALBUM_ACTIVITY,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = CHANNEL_DESC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun showAlbumActivityNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
    ) {
        ensureChannel(context)

        // Open HomePage when user taps the notification
        val mainIntent = Intent(context, HomePage::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val mainPendingIntent = PendingIntent.getActivity(
            context,
            0,
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Large icon (full-colour app logo)
        // Change this if you prefer a different drawable
        val largeIcon = BitmapFactory.decodeResource(
            context.resources,
            R.drawable.photocliquelogo_landing  // or R.mipmap.ic_launcher
        )

        // Brand accent colour for the notification card
        val accentColor = ContextCompat.getColor(context, R.color.photo_clique_accent)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID_ALBUM_ACTIVITY)
            // This icon shows in status bar AND in the heads-up banner
            .setSmallIcon(R.drawable.photocliquelogo_landing)
            // This icon shows inside the notification itself when expanded
            .setLargeIcon(largeIcon)
            // Main text
            .setContentTitle("PhotoClique • $title")
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent)
            // Behaviour / “popup” style
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)  // sound + vibration
            .setShowWhen(true)
            // Visual styling → make it look more “pro”
            .setColor(accentColor)
            .setColorized(true)
            // Bigger, multi-line expanded layout in the shade + nicer heads-up
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle("PhotoClique • $title")
                    .bigText(body)
            )
            // Optional action button at the bottom of the notification
            .addAction(
                R.drawable.ic_notification,  // small glyph on the button
                "View activity",
                mainPendingIntent
            )

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }
}
//References
//Gaur, A., 2025. How FCM Push Notifications Work Internally in Android. [Online]
//Available at: https://medium.com/@anandgaur2207/how-fcm-push-notifications-work-internally-in-android-0ba8165cf369
//[Accessed 15 November 2025].


