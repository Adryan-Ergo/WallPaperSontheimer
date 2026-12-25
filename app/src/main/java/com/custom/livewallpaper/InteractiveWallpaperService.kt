package com.custom.livewallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class TextShard(
    val char: String,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var rot: Float,
    var vRot: Float,
    val textSize: Float
)

class InteractiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = ErgoEngine()

    inner class ErgoEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false

        private var rawLeft: Bitmap? = null
        private var rawRight: Bitmap? = null
        private var leftFigure: Bitmap? = null
        private var rightFigure: Bitmap? = null
        private var logoWidth = 0
        private var logoHeight = 0
        private var currentSizePct = -1

        private var topText = "Ergotherapie"
        private var bottomText = "Sontheimer"
        private var figureGapMm = 27f

        private var isAnimating = false
        private var animStartTime = 0L
        private val jumpDuration = 1100L
        private val fadeInDuration = 3000L

        private val shards = mutableListOf<TextShard>()

        private val textPaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bitmapPaint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
        }

        private val drawRunner = object : Runnable {
            override fun run() {
                draw()
                if (visible) handler.postDelayed(this, 16)
            }
        }

        private fun syncSettings(screenWidth: Int) {
            val prefs = applicationContext.getSharedPreferences("wallpaper_settings", Context.MODE_PRIVATE)

            topText = prefs.getString("top_text", "Ergotherapie") ?: "Ergotherapie"
            bottomText = prefs.getString("bottom_text", "Sontheimer") ?: "Sontheimer"

            val colorStr = prefs.getString("text_color", "#FFFFFF") ?: "#FFFFFF"
            textPaint.color = try {
                Color.parseColor(colorStr)
            } catch (e: Exception) {
                Color.WHITE
            }

            // UI 0%..100% -> Deckkraft 10%..100% (Standard: 100% = 100% Deckkraft)
            val uiAlphaPct = prefs.getInt("ui_alpha_pct", 100).coerceIn(0, 100)
            val realAlphaPct = 10 + (uiAlphaPct * 90) / 100
            bitmapPaint.alpha = (realAlphaPct * 255) / 100

            // UI 0%..100% -> Abstand 0 mm..54 mm (Standard: 50% = 27 mm)
            val uiGapPct = prefs.getInt("ui_gap_pct", 50).coerceIn(0, 100)
            figureGapMm = (uiGapPct / 100f) * 54f

            // UI 0%..100% -> Figurengröße 15%..41% Bildschirmbreite (Standard: 100% = 41%)
            val uiSizePct = prefs.getInt("ui_size_pct", 100).coerceIn(0, 100)
            val realSizePct = (15f + (uiSizePct / 100f) * 26f).roundToInt().coerceIn(15, 41)

            if (leftFigure == null || rightFigure == null || realSizePct != currentSizePct) {
                loadFigures(screenWidth, realSizePct)
            }
        }

        private fun loadFigures(screenWidth: Int, sizePct: Int) {
            if (rawLeft == null) {
                rawLeft = BitmapFactory.decodeResource(resources, R.drawable.figur_links)
            }
            if (rawRight == null) {
                rawRight = BitmapFactory.decodeResource(resources, R.drawable.figur_rechts)
            }
            val rLeft = rawLeft ?: return
            val rRight = rawRight ?: return

            val factor = sizePct / 100f
            val targetW = (screenWidth * factor).toInt().coerceAtLeast(10)
            val targetH = (targetW * (rLeft.height.toFloat() / rLeft.width.toFloat())).toInt().coerceAtLeast(10)

            logoWidth = targetW
            logoHeight = targetH
            currentSizePct = sizePct

            leftFigure = Bitmap.createScaledBitmap(rLeft, targetW, targetH, true)
            rightFigure = Bitmap.createScaledBitmap(rRight, targetW, targetH, true)
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN) {
                triggerExplosionAndJump()
            }
            super.onTouchEvent(event)
        }

        private fun triggerExplosionAndJump() {
            val rect = surfaceHolder.surfaceFrame
            val cx = rect.width() / 2f
            val cy = rect.height() / 2f

            isAnimating = true
            animStartTime = System.currentTimeMillis()
            shards.clear()

            val topSize = rect.width() * 0.085f
            val bottomSize = rect.width() * 0.095f
            val topY = cy - (logoHeight / 2f) - (topSize * 0.8f)
            val bottomY = cy + (logoHeight / 2f) + (bottomSize * 1.3f)

            if (topText.isNotEmpty()) {
                createWordShards(topText, cx, topY, topSize)
            }
            if (bottomText.isNotEmpty()) {
                createWordShards(bottomText, cx, bottomY, bottomSize)
            }
        }

        private fun createWordShards(word: String, centerX: Float, y: Float, size: Float) {
            textPaint.textSize = size
            val totalWidth = textPaint.measureText(word)
            var currentX = centerX - totalWidth / 2f

            for (ch in word) {
                val charStr = ch.toString()
                val charW = textPaint.measureText(charStr)
                val angle = Random.nextDouble(0.0, Math.PI * 2.0)
                val speed = Random.nextFloat() * 18f + 8f

                shards.add(
                    TextShard(
                        char = charStr,
                        x = currentX + charW / 2f,
                        y = y,
                        vx = (cos(angle) * speed).toFloat(),
                        vy = (sin(angle) * speed).toFloat() - 6f,
                        rot = 0f,
                        vRot = Random.nextFloat() * 24f - 12f,
                        textSize = size
                    )
                )
                currentX += charW
            }
        }

        private fun draw() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                val w = canvas.width
                val h = canvas.height

                syncSettings(w)

                canvas.drawColor(Color.parseColor("#121619"))

                val cx = w / 2f
                val cy = h / 2f
                val now = System.currentTimeMillis()
                val elapsed = if (isAnimating) now - animStartTime else 0L

                var jumpOffsetY = 0f
                var spreadX = 0f
                var rotLeft = 0f
                var rotRight = 0f

                if (isAnimating && elapsed < jumpDuration) {
                    val t = elapsed.toFloat() / jumpDuration.toFloat()
                    val jumpCurve = sin(t * Math.PI).toFloat()
                    jumpOffsetY = -jumpCurve * (h * 0.14f)
                    spreadX = jumpCurve * (w * 0.08f)

                    rotLeft = -360f * t
                    rotRight = 360f * t
                }

                val xdpi = resources.displayMetrics.xdpi.takeIf { it > 0f } ?: 420f
                val totalGapPx = (figureGapMm / 25.4f) * xdpi
                val halfGapPx = totalGapPx / 2f

                leftFigure?.let { bmp ->
                    canvas.save()
                    val pivotX = cx - (logoWidth * 0.25f) - halfGapPx - spreadX
                    val pivotY = cy + jumpOffsetY
                    canvas.translate(pivotX, pivotY)
                    canvas.rotate(rotLeft)
                    canvas.drawBitmap(bmp, -logoWidth * 0.25f, -logoHeight / 2f, bitmapPaint)
                    canvas.restore()
                }

                rightFigure?.let { bmp ->
                    canvas.save()
                    val pivotX = cx + (logoWidth * 0.25f) + halfGapPx + spreadX
                    val pivotY = cy + jumpOffsetY
                    canvas.translate(pivotX, pivotY)
                    canvas.rotate(rotRight)
                    canvas.drawBitmap(bmp, -logoWidth * 0.75f, -logoHeight / 2f, bitmapPaint)
                    canvas.restore()
                }

                val topSize = w * 0.085f
                val bottomSize = w * 0.095f
                val topY = cy - (logoHeight / 2f) - (topSize * 0.8f)
                val bottomY = cy + (logoHeight / 2f) + (bottomSize * 1.3f)

                if (!isAnimating) {
                    drawStaticText(canvas, cx, topY, bottomY, topSize, bottomSize, 255)
                } else {
                    val totalAnimTime = jumpDuration + fadeInDuration
                    if (elapsed < totalAnimTime) {
                        if (elapsed < jumpDuration) {
                            val shardAlpha = ((1f - (elapsed.toFloat() / jumpDuration.toFloat())) * 255f).toInt().coerceIn(0, 255)
                            for (s in shards) {
                                s.x += s.vx
                                s.y += s.vy
                                s.vy += 0.6f
                                s.rot += s.vRot
canvas.save()
canvas.translate(s.x, s.y)
canvas.rotate(s.rot)
textPaint.textSize = s.textSize
textPaint.alpha = shardAlpha
canvas.drawText(s.char, 0f, 0f, textPaint)
canvas.restore()
}
} else {
val fadeProgress = (elapsed - jumpDuration).toFloat() / fadeInDuration.toFloat()
val alpha = (fadeProgress * 255f).toInt().coerceIn(0, 255)
drawStaticText(canvas, cx, topY, bottomY, topSize, bottomSize, alpha)
}
} else {
isAnimating = false
drawStaticText(canvas, cx, topY, bottomY, topSize, bottomSize, 255)
}
}
} finally {
if (canvas != null) holder.unlockCanvasAndPost(canvas)
}
}
private fun drawStaticText(
canvas: Canvas,
cx: Float,
topY: Float,
bottomY: Float,
topSize: Float,
bottomSize: Float,
alpha: Int
) {
textPaint.alpha = alpha
if (topText.isNotEmpty()) {
textPaint.textSize = topSize
canvas.drawText(topText, cx, topY, textPaint)
}
if (bottomText.isNotEmpty()) {
textPaint.textSize = bottomSize
canvas.drawText(bottomText, cx, bottomY, textPaint)
}
}
override fun onVisibilityChanged(visible: Boolean) {
this.visible = visible
if (visible) handler.post(drawRunner) else handler.removeCallbacks(drawRunner)
}
override fun onSurfaceDestroyed(holder: SurfaceHolder) {
super.onSurfaceDestroyed(holder)
visible = false
handler.removeCallbacks(drawRunner)
}
}
}
