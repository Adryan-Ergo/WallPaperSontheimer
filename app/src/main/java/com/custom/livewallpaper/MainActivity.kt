package com.custom.livewallpaper

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#121619"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "Ergotherapie\nSontheimer"
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }

        val subtitle = TextView(this).apply {
            text = "Interaktiver Live-Hintergrund"
            setTextColor(Color.parseColor("#A0AAB2"))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 64)
        }

        val buttonBg = GradientDrawable().apply {
            setColor(Color.parseColor("#2E7D32"))
            cornerRadius = 32f
        }

        val activateButton = Button(this).apply {
            text = "Live-Hintergrund aktivieren"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = buttonBg
            setPadding(48, 32, 48, 32)
            setOnClickListener {
                openLiveWallpaperSettings()
            }
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(activateButton)
        setContentView(root)
    }

    private fun openLiveWallpaperSettings() {
        try {
            val directIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(this@MainActivity, InteractiveWallpaperService::class.java)
                )
            }
            startActivity(directIntent)
        } catch (e: Exception) {
            try {
                val chooserIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
                startActivity(chooserIntent)
            } catch (e2: Exception) {
                Toast.makeText(
                    this,
                    "Bitte unter Einstellungen -> Hintergrundbild und Stil -> Hintergrundbilder ändern -> Live-Hintergründe auswählen.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
