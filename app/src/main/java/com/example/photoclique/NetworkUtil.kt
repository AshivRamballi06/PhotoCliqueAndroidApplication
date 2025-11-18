package com.example.photoclique

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * Utility object for checking network connectivity status.
 */
object NetworkUtil {

    /**
     * Returns true if the device currently has an active network
     * with internet capability, otherwise false.
     */
    fun isOnline(context: Context): Boolean {
        // Get the ConnectivityManager, return false if it's not available
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false

        // Get the currently active network, or return false if there is none
        val net = cm.activeNetwork ?: return false

        // Get capabilities for this network, or return false if not available
        val caps = cm.getNetworkCapabilities(net) ?: return false

        // Check if the network has internet capability
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
