package com.example.verses

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        val padding = (24 * density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(padding, padding, padding, padding)
        }

        root.addView(TextView(this).apply {
            text = "Verse on Unlock\n\nSet this app as your live wallpaper. Every time your phone wakes, a fresh verse will appear on your home screen and lock screen."
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, padding)
        })

        root.addView(Button(this).apply {
            text = "Set Verse on Unlock wallpaper"
            setOnClickListener { openWallpaperPicker() }
        })

        root.addView(TextView(this).apply {
            text = "You can change or remove it anytime from your phone's wallpaper settings."
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, padding, 0, 0)
        })

        setContentView(root)
    }

    private fun openWallpaperPicker() {
        val component = ComponentName(this, VerseWallpaperService::class.java)
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }
}
