package com.custom.livewallpaper

import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class InteractiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = ErgoEngine()

    inner class ErgoEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false

        private var leftFigure: Bitmap? = null
        private var rightFigure: Bitmap? = null
        private var logoWidth = 0
        private var logoHeight = 0

        // Animations-Zeiten
        private var isAnimating = false
        private var animStartTime = 0L
        private val jumpDuration = 1100L      // 1,1 Sek. für Sprung & Drehung
        private val fadeInDuration = 3000L    // 3,0 Sek. für Einblenden der Schrift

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

        private fun loadFigures(screenWidth: Int) {
            val rawLeft = BitmapFactory.decodeResource(resources, R.drawable.figur_links) ?: return
            val rawRight = BitmapFactory.decodeResource(resources, R.drawable.figur_rechts) ?: return

            val targetW = (screenWidth * 0.68f).toInt()
            val targetH = (targetW * (rawLeft.height.toFloat() / rawLeft.width)).toInt()

            logoWidth = targetW
            logoHeight = targetH

            leftFigure = Bitmap.createScaledBitmap(rawLeft, targetW, targetH, true)
            rightFigure = Bitmap.createScaledBitmap(rawRight, targetW, targetH, true)
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN) {
                triggerExplosionAndJump()
            }
            super.onTouchEvent(event)
        }

        private fun triggerExplosionAndJump() {
            val holder = surfaceHolder ?: return
            val rect = holder.surfaceFrame
            val cx = rect.width() / 2f
            val cy = rect.height() / 2f

            isAnimating = true
            animStartTime = System.currentTimeMillis()
            shards.clear()

            val topSize = rect.width() * 0.085f
            val bottomSize = rect.width() * 0.095f
            val topY = cy - (logoHeight / 2f) - topSize * 0.8f
            val bottomY = cy + (logoHeight / 2f) + bottomSize * 1.3f

            createWordShards("Ergotherapie", cx, topY, topSize)
            createWordShards("Sontheimer", cx, bottomY, bottomSize)
        }

        private fun createWordShards(word: String, centerX: Float, y: Float, size: Float) {
            textPaint.textSize = size
            val totalWidth = textPaint.measureText(word)
            var currentX = centerX - totalWidth / 2f

            for (ch in word) {
                val charStr = ch.toString()
                val charW = textPaint.measureText(charStr)
                val angle = Random.nextDouble(0.0, Math.PI * 2)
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

                if (leftFigure == null || rightFigure == null) {
                    loadFigures(w)
                }

                // Dunkler AMOLED-Hintergrund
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
                    val t = elapsed.toFloat() / jumpDuration
                    val jumpCurve = sin(t * Math.PI).toFloat()
                    jumpOffsetY = -jumpCurve * (h * 0.14f)
                    spreadX = jumpCurve * (w * 0.08f)

                    // Entgegengesetzte 360-Grad-Drehung
                    rotLeft = -360f * t
                    rotRight = 360f * t
                }

                // Linke Figur zeichnen
                leftFigure?.let { bmp ->
                    canvas.save()
                    val pivotX = cx - (logoWidth * 0.25f) - spreadX
                    val pivotY = cy + jumpOffsetY
                    canvas.translate(pivotX, pivotY)
                    canvas.rotate(rotLeft)
                    canvas.drawBitmap(bmp, -logoWidth * 0.25f, -logoHeight / 2f, bitmapPaint)
                    canvas.restore()
                }

                // Rechte Figur zeichnen
                rightFigure?.let { bmp ->
                    canvas.save()
                    val pivotX = cx + (logoWidth * 0.25f) + spreadX
                    val pivotY = cy + jumpOffsetY
                    canvas.translate(pivotX, pivotY)
                    canvas.rotate(rotRight)
                    canvas.drawBitmap(bmp, -logoWidth * 0.75f, -logoHeight / 2f, bitmapPaint)
                    canvas.restore()
                }

                // Schriftzug & Explosion
                val topSize = w * 0.085f
                val bottomSize = w * 0.095f
                val topY = cy - (logoHeight / 2f) - topSize * 0.8f
                val bottomY = cy + (logoHeight / 2f) + bottomSize * 1.3f

                if (!isAnimating) {
                    drawStaticText(canvas, cx, topY, bottomY, topSize, bottomSize, 255)
                } else {
                    val totalAnimTime = jumpDuration + fadeInDuration
                    if (elapsed < totalAnimTime) {
                        if (elapsed < jumpDuration) {
                            val shardAlpha = ((1f - (elapsed.toFloat() / jumpDuration)) * 255).toInt().coerceIn(0, 255)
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
                            // 3 Sekunden sanft einblenden
                            val fadeProgress = (elapsed - jumpDuration).toFloat() / fadeInDuration
                            val alpha = (fadeProgress * 255).toInt().coerceIn(0, 255)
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
            textPaint.textSize = topSize
            canvas.drawText("Ergotherapie", cx, topY, textPaint)

            textPaint.textSize = bottomSize
            canvas.drawText("Sontheimer", cx, bottomY, textPaint)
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
