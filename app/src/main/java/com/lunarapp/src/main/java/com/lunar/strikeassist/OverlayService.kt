package com.lunar.strikeassist

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.hypot

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var espView: EspView? = null
    private var aimBtn: AimButton? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        installEsp()
        installAimButton()
    }

    private fun installEsp() {
        val v = EspView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(v, lp)
        espView = v
        val r = object : Runnable {
            override fun run() {
                v.invalidate()
                handler.postDelayed(this, 16)
            }
        }
        handler.post(r)
    }

    private fun installAimButton() {
        val btn = AimButton(this) { aimToNearest() }
        val size = dp(72)
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (State.screenW * 0.84).toInt()
            y = (State.screenH * 0.72).toInt()
        }
        wm.addView(btn, lp)
        aimBtn = btn
    }

    private fun aimToNearest() {
        val blobs = State.blobs
        if (blobs.isEmpty()) return
        val sw = State.screenW.toFloat()
        val sh = State.screenH.toFloat()
        val cx = sw / 2f
        val cy = sh / 2f
        val maxR = minOf(sw, sh) * State.aimMaxRadiusFrac

        val target = blobs
            .map { b ->
                val bx = b.cx * (sw / State.captureW.toFloat())
                val by = b.cy * (sh / State.captureH.toFloat()) + State.aimYOffsetPx
                Triple(b, bx, by)
            }
            .filter { (_, bx, by) -> hypot(bx - cx, by - cy) <= maxR }
            .minByOrNull { (_, bx, by) -> hypot(bx - cx, by - cy) }

        if (target != null) {
            AimService.instance?.snap(target.second - cx, target.third - cy)
        } else {
            val b = blobs.first()
            val bx = b.cx * (sw / State.captureW.toFloat())
            val by = b.cy * (sh / State.captureH.toFloat()) + State.aimYOffsetPx
            AimService.instance?.snap(bx - cx, by - cy)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        try { espView?.let { wm.removeView(it) } } catch (_: Exception) {}
        try { aimBtn?.let { wm.removeView(it) } } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class EspView(ctx: android.content.Context) : View(ctx) {
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF5252"); style = Paint.Style.STROKE; strokeWidth = 4f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEB3B"); strokeWidth = 3f
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEB3B"); textSize = 32f
    }
    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#90FFFFFF"); strokeWidth = 2f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!State.espOn) return
        val sw = width.toFloat()
        val sh = height.toFloat()
        if (sw == 0f || State.captureW == 0) return

        val scaleX = sw / State.captureW.toFloat()
        val scaleY = sh / State.captureH.toFloat()
        val cx = sw / 2f
        val cy = sh / 2f

        canvas.drawLine(cx - 20, cy, cx + 20, cy, crossPaint)
        canvas.drawLine(cx, cy - 20, cx, cy + 20, crossPaint)

        val blobs = State.blobs
        var idx = 0
        for (b in blobs.take(6)) {
            val bx = b.cx * scaleX
            val by = b.cy * scaleY
            val bw = b.w * scaleX
            val bh = b.h * scaleY

            canvas.drawRect(bx - bw/2, by - bh/2, bx + bw/2, by + bh/2, boxPaint)

            val headH = bh * 2.5f
            canvas.drawRect(bx - bw * 0.6f, by - bh/2, bx + bw * 0.6f, by - bh/2 + headH, boxPaint)

            if (idx == 0) canvas.drawLine(cx, cy, bx, by, linePaint)

            val dist = hypot(bx - cx, by - cy).toInt()
            canvas.drawText("$dist px · #${idx+1}", bx + bw/2 + 8, by, labelPaint)

            idx++
        }
    }
}

class AimButton(ctx: android.content.Context, private val onTap: () -> Unit) : View(ctx) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CCFF5252") }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 44f; textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawCircle(width / 2f, height / 2f, width / 2f - 4, bg)
        canvas.drawText("AIM", width / 2f, height / 2f + 15, text)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            onTap()
            return true
        }
        return true
    }
}
