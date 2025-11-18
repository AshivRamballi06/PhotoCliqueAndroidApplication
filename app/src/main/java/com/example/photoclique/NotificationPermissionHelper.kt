package com.example.photoclique.notifications

import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

/**
 * Helper for requesting the Android 13+ notification permission.
 */
object NotificationPermissionHelper {

    // Request code used in requestPermissions callback (if you handle it)
    private const val REQ_CODE_POST_NOTIFICATIONS = 1001

    /**
     * Ensures the POST_NOTIFICATIONS permission is granted on Android 13+
     */
    fun ensurePermission(activity: Activity) {
        // Notification runtime permission is only required on Android 13 (API 33)+
        if (Build.VERSION.SDK_INT < 33) return

        // Check if permission is already granted
        val granted = ContextCompat.checkSelfPermission(
            activity,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        // If not granted, request it from the user
        if (!granted) {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQ_CODE_POST_NOTIFICATIONS
            )
        }
    }
}
