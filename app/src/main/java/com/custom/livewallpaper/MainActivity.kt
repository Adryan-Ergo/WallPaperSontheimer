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
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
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
    private val repoName = "WallPaperSontheimer"
    private val githubApiUrl = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
    private lateinit var statusText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val wpPrefs = getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)
        val pInfo = packageManager.getPackageInfo(packageName, 0)
        val currentVersionName = pInfo.versionName ?: "1.0"
        val currentVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pInfo.versionCode
        }

        val scrollView = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121619"))
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(56, 64, 56, 64)
        }

        val title = TextView(this).apply {
            text = "Ergotherapie\nSontheimer"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 8)
        }

        val subtitle = TextView(this).apply {
            text = "Interaktiver Live-Hintergrund"
            setTextColor(Color.parseColor("#A0AAB2"))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 40)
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
            setPadding(48, 28, 48, 28)
            setOnClickListener { openLiveWallpaperSettings() }
        }

        val cardBg = GradientDrawable().apply {
            setColor(Color.parseColor("#1C2226"))
            cornerRadius = 32f
        }

        val settingsCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg
            setPadding(40, 36, 40, 40)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 40 }
        }

        val cardHeader = TextView(this).apply {
            text = "Hintergrund anpassen"
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(0, 0, 0, 24)
        }
        settingsCard.addView(cardHeader)

        settingsCard.addView(createLabel("Oberer Text:"))
        val topTextInput = createStyledEditText(wpPrefs.getString("top_text", "Ergotherapie") ?: "Ergotherapie")
        settingsCard.addView(topTextInput)

        settingsCard.addView(createLabel("Unterer Text:"))
        val bottomTextInput = createStyledEditText(wpPrefs.getString("bottom_text", "Sontheimer") ?: "Sontheimer")
        settingsCard.addView(bottomTextInput)

        settingsCard.addView(createLabel("Textfarbe (Hex-Code oder Schnellwahl):"))
        val colorInput = createStyledEditText(wpPrefs.getString("text_color", "#FFFFFF") ?: "#FFFFFF")
        settingsCard.addView(colorInput)

        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 12; bottomMargin = 20 }
        }

        val presetColors = listOf("#FFFFFF", "#F57C00", "#7CB342", "#4FC3F7", "#FFD54F", "#F06292")
        for (hex in presetColors) {
            val swatchBg = GradientDrawable().apply {
                setColor(Color.parseColor(hex))
                cornerRadius = 24f
                setStroke(3, Color.parseColor("#455A64"))
            }
            val swatchBtn = Button(this).apply {
                background = swatchBg
                layoutParams = LinearLayout.LayoutParams(0, 72, 1f).apply {
                    setMargins(6, 0, 6, 0)
                }
                setOnClickListener { colorInput.setText(hex) }
            }
            colorRow.addView(swatchBtn)
        }
        settingsCard.addView(colorRow)

        val savedSizePct = wpPrefs.getInt("figure_size_pct", 41)
        val sizeLabel = createLabel("Figurengröße: $savedSizePct %")
        settingsCard.addView(sizeLabel)

        val sizeSeekBar = SeekBar(this).apply {
            max = 60
            progress = (savedSizePct - 20).coerceIn(0, 60)
            setPadding(0, 8, 0, 24)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    sizeLabel.text = "Figurengröße: ${p + 20} %"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        settingsCard.addView(sizeSeekBar)

        val savedAlphaPct = wpPrefs.getInt("figure_alpha_pct", 100)
        val alphaLabel = createLabel("Deckkraft der Figuren: $savedAlphaPct % (100% = voll sichtbar)")
        settingsCard.addView(alphaLabel)

        val alphaSeekBar = SeekBar(this).apply {
            max = 90
            progress = (savedAlphaPct - 10).coerceIn(0, 90)
            setPadding(0, 8, 0, 32)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    alphaLabel.text = "Deckkraft der Figuren: ${p + 10} %"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        settingsCard.addView(alphaSeekBar)

        val orangeBg = GradientDrawable().apply {
            setColor(Color.parseColor("#EF6C00"))
            cornerRadius = 28f
        }

        val saveButton = Button(this).apply {
            text = "Einstellungen speichern"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            background = orangeBg
            setPadding(32, 26, 32, 26)
            setOnClickListener {
                val rawColor = colorInput.text.toString().trim()
                val validColor = try {
                    val formatted = if (rawColor.startsWith("#")) rawColor else "#$rawColor"
                    Color.parseColor(formatted)
                    formatted
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Ungültiger Farbcode, Weiß wird verwendet.", Toast.LENGTH_SHORT).show()
                    "#FFFFFF"
                }

                wpPrefs.edit()
                    .putString("top_text", topTextInput.text.toString())
                    .putString("bottom_text", bottomTextInput.text.toString())
                    .putString("text_color", validColor)
                    .putInt("figure_size_pct", sizeSeekBar.progress + 20)
                    .putInt("figure_alpha_pct", alphaSeekBar.progress + 10)
                    .apply()

                Toast.makeText(this@MainActivity, "Gespeichert! Live-Hintergrund aktualisiert.", Toast.LENGTH_SHORT).show()
            }
        }
        settingsCard.addView(saveButton)

        val greyBg = GradientDrawable().apply {
            setColor(Color.parseColor("#263238"))
            cornerRadius = 32f
        }

        val updateButton = Button(this).apply {
            text = "Nach Updates suchen"
            setTextColor(Color.WHITE)
            textSize = 14f
            background = greyBg
            setPadding(48, 22, 48, 22)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 36 }
            setOnClickListener { checkForUpdates(currentVersionCode, manual = true) }
        }

        statusText = TextView(this).apply {
            text = "Version $currentVersionName (Build $currentVersionCode)"
            setTextColor(Color.parseColor("#78909C"))
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 0)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(activateButton)
        root.addView(settingsCard)
        root.addView(updateButton)
        root.addView(statusText)
        scrollView.addView(root)
        setContentView(scrollView)

        val prefs = getSharedPreferences("updater_prefs", Context.MODE_PRIVATE)
        val skipUntil = prefs.getLong("skip_until", 0L)
        if (System.currentTimeMillis() > skipUntil) {
            checkForUpdates(currentVersionCode, manual = false)
        }
    }

    private fun createLabel(textStr: String): TextView {
        return TextView(this).apply {
            text = textStr
            setTextColor(Color.parseColor("#CFD8DC"))
            textSize = 14f
            setPadding(0, 12, 0, 6)
        }
    }

    private fun createStyledEditText(initialValue: String): EditText {
        val inputBg = GradientDrawable().apply {
            setColor(Color.parseColor("#263238"))
            cornerRadius = 20f
        }
        return EditText(this).apply {
            setText(initialValue)
            setTextColor(Color.WHITE)
            textSize = 15f
            background = inputBg
            setPadding(28, 22, 28, 22)
            isSingleLine = true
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
                    val tagName = json.getString("tag_name")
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
            .setPositiveButton("Ja") { _, _ -> downloadAndInstallApk(apkUrl) }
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
