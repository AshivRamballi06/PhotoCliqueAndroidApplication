package com.example.photoclique

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Default MainActivity created by the template.
 *
 * Currently just sets a simple layout and applies edge-to-edge insets.
 * (You are using other activities like HomePage as your real entry point.)
 */
class MainActivity : AppCompatActivity() {

    /**
     * Called when the activity is created.
     * Enables edge-to-edge drawing and adjusts padding for system bars.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable drawing behind system bars (status bar, navigation bar)
        enableEdgeToEdge()

        // Inflate the activity_main layout
        setContentView(R.layout.activity_main)

        // Apply padding so content is not hidden behind system bars
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
    }
}
