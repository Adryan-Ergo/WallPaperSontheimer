package com.custom.livewallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import kotlin.random.Random

class InteractiveWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = InteractiveEngine()

    inner class InteractiveEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var visible = false
        private val paint = Paint().apply { isAntiAlias = true }
        private val particles = mutableListOf<Particle>()

        data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, var alpha: Int, val color: Int)

        private val drawRunner = object : Runnable {
            override fun run() {
                draw()
                if (visible) handler.postDelayed(this, 16) // ~60 FPS
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                // Erzeugt leuchtende Partikel bei Berührung
                val colors = listOf(Color.CYAN, Color.MAGENTA, Color.YELLOW, Color.GREEN)
                repeat(5) {
                    particles.add(
                        Particle(
                            x = event.x,
                            y = event.y,
                            vx = Random.nextFloat() * 10 - 5,
                            vy = Random.nextFloat() * 10 - 5,
                            alpha = 255,
                            color = colors.random()
                        )
                    )
                }
            }
            super.onTouchEvent(event)
        }

        private fun draw() {
            val holder: SurfaceHolder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    canvas.drawColor(Color.parseColor("#0D1117")) // Dunkler AMOLED-Hintergrund
                    val iterator = particles.iterator()
                    while (iterator.hasNext()) {
                        val p = iterator.next()
                        p.x += p.vx
                        p.y += p.vy
                        p.alpha -= 6
                        if (p.alpha <= 0) {
                            iterator.remove()
                        } else {
                            paint.color = p.color
                            paint.alpha = p.alpha
                            canvas.drawCircle(p.x, p.y, 14f, paint)
                        }
                    }
                }
            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas)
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
