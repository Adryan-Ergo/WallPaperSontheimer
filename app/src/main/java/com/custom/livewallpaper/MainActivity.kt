package com.custom.livewallpaper

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private val repoOwner = "Adryan-Ergo"
    private val repoName = "DEIN-REPO-NAME" // <-- WICHTIG: Hier noch den exakten Namen deines Repos eintragen!
    private val githubApiUrl = "https://github.com"
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pInfo = packageManager.getPackageInfo(packageName, 0)
        val currentVersionName = pInfo.versionName ?: "1.0"
        val currentVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pInfo.versionCode
        }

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
            setPadding(0, 0, 0, 16)
        }

        val subtitle = TextView(this).apply {
            text = "Interaktiver Live-Hintergrund"
            setTextColor(Color.parseColor("#A0AAB2"))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 64)
        }

        val greenBg = GradientDrawable().apply {
            setColor(Color.parseColor("#2E7D32"))
            cornerRadius = 32f
        }

        val activateButton = Button(this).apply {
            text = "Live-Hintergrund aktivieren"
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = greenBg
            setPadding(48, 32, 48, 32)
            setOnClickListener { openLiveWallpaperSettings() }
        }

        val greyBg = GradientDrawable().apply {
            setColor(Color.parseColor("#263238"))
            cornerRadius = 32f
        }

        val updateButton = Button(this).apply {
            text = "Nach Updates suchen"
            setTextColor(Color.WHITE)
            textSize = 14f
            background = greyBg
            setPadding(48, 24, 48, 24)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 32 }
            layoutParams = params
            setOnClickListener { checkForUpdates(currentVersionCode, manual = true) }
        }

        statusText = TextView(this).apply {
            text = "Version $currentVersionName (Build $currentVersionCode)"
            setTextColor(Color.parseColor("#78909C"))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 0)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(activateButton)
        root.addView(updateButton)
        root.addView(statusText)
        setContentView(root)

        val prefs = getSharedPreferences("updater_prefs", Context.MODE_PRIVATE)
        val skipUntil = prefs.getLong("skip_until", 0L)
        if (System.currentTimeMillis() > skipUntil) {
            checkForUpdates(currentVersionCode, manual = false)
        }
    }

    private fun checkForUpdates(currentVersionCode: Int, manual: Boolean) {
        if (manual) statusText.text = "Suche nach Updates..."
        Thread {
            try {
                val conn = URL(githubApiUrl).openConnection() as HttpURLConnection
                conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
                conn.setRequestProperty("User-Agent", "ErgoSontheimerLiveApp")
                conn.connectTimeout = 8000
                conn.readTimeout = 8000

                if (conn.responseCode == 200) {
                    val response = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(response)
                    val tagName = json.getString("tag_name") // z.B. "v2"
                    val remoteVersionCode = tagName.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0

                    val assets = json.getJSONArray("assets")
                    var apkUrl: String? = null
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        if (asset.getString("name").endsWith(".apk")) {
                            apkUrl = asset.getString("browser_download_url")
                            break
                        }
                    }

                    runOnUiThread {
                        if (remoteVersionCode > currentVersionCode && apkUrl != null) {
                            statusText.text = "Neues Update verfügbar ($tagName)!"
                            showUpdateDialog(tagName, apkUrl)
                        } else if (manual) {
                            statusText.text = "Du nutzt bereits die neueste Version."
                            Toast.makeText(this, "Kein neues Update verfügbar.", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else if (manual) {
                    runOnUiThread { statusText.text = "Keine Releases gefunden." }
                }
            } catch (e: Exception) {
                if (manual) {
                    runOnUiThread { statusText.text = "Update-Prüfung fehlgeschlagen." }
                }
            }
        }.start()
    }

    private fun showUpdateDialog(versionTag: String, apkUrl: String) {
        AlertDialog.Builder(this)
            .setTitle("Update verfügbar ($versionTag)")
            .setMessage("Es ist eine neue Version von Ergotherapie Sontheimer Live verfügbar. Möchtest du das Update jetzt sofort ausführen?")
            .setCancelable(false)
            .setPositiveButton("Ja") { _, _ ->
                downloadAndInstallApk(apkUrl)
            }
            .setNegativeButton("Nein") { _, _ ->
                val in24Hours = System.currentTimeMillis() + (24L * 60L * 60L * 1000L)
                getSharedPreferences("updater_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putLong("skip_until", in24Hours)
                    .apply()
                Toast.makeText(this, "Erinnerung in 24 Stunden.", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun downloadAndInstallApk(apkUrl: String) {
        statusText.text = "Update wird heruntergeladen..."
        Toast.makeText(this, "Download gestartet, bitte warten...", Toast.LENGTH_SHORT).show()

        Thread {
            try {
                val url = URL(apkUrl)
                val conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.connect()

                val apkFile = File(cacheDir, "ErgoS-Live-update.apk")
                conn.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        input.copyTo(output)
                    }
                }

                runOnUiThread {
                    statusText.text = "Installation wird gestartet..."
                    val uri: Uri = FileProvider.getUriForFile(
                        this,
                        "$packageName.fileprovider",
                        apkFile
                    )
                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(installIntent)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusText.text = "Fehler beim Download."
                    Toast.makeText(this, "Download fehlgeschlagen: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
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
                startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
            } catch (e2: Exception) {
                Toast.makeText(
                    this,
                    "Bitte unter Einstellungen -> Hintergrundbild -> Live-Hintergründe auswählen.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
