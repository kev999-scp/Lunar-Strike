package com.lunar.strikeassist

import android.app.*
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import kotlin.math.max

class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var vd: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private val bgHandler = Handler(HandlerThread("lunar-bg").looper)
    private val detector = Detector()
    private var lastFrameTime = 0L
    private val frameIntervalMs = 80L
    private val downscale = 4

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY
        val resultCode = intent.getIntExtra("resultCode", 0)
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra("data", Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra("data")
        }
        if (resultCode == 0 || data == null) return START_NOT_STICKY

        startForeground(1, buildNotification())
        val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = mgr.getMediaProjection(resultCode, data)

        val m: DisplayMetrics = resources.displayMetrics
        val sw = m.widthPixels
        val sh = m.heightPixels
        val dpi = m.densityDpi
        State.screenW = sw
        State.screenH = sh

        val cw = max(sw / downscale, 160)
        val ch = max(sh / downscale, 90)
        State.captureW = cw
        State.captureH = ch

        reader = ImageReader.newInstance(cw, ch, PixelFormat.RGBA_8888, 2)
        vd = projection?.createVirtualDisplay(
            "lunar", cw, ch, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, bgHandler
        )

        startService(Intent(this, OverlayService::class.java))

        reader?.setOnImageAvailableListener({ r ->
            val now = System.currentTimeMillis()
            if (now - lastFrameTime < frameIntervalMs) {
                try { r.acquireLatestImage()?.close() } catch (_: Exception) {}
                return@setOnImageAvailableListener
            }
            lastFrameTime = now

            val img = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
            try {
                val plane = img.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * img.width
                val bw = img.width + rowPadding / pixelStride
                val bmp = Bitmap.createBitmap(bw, img.height, Bitmap.Config.ARGB_8888)
                bmp.copyPixelsFromBuffer(buffer)
                val cropped = if (bw != img.width) Bitmap.createBitmap(bmp, 0, 0, img.width, img.height) else bmp
                onFrame(cropped)
            } catch (_: Exception) {
            } finally {
                try { img.close() } catch (_: Exception) {}
            }
        }, bgHandler)

        return START_STICKY
    }

    private fun onFrame(bmp: Bitmap) {
        if (!State.detectionsOn) {
            State.blobs = emptyList()
            return
        }
        val cx = bmp.width / 2f
        val cy = bmp.height / 2f
        val blobs = detector.detect(bmp, cx, cy)
        State.blobs = blobs
    }

    private fun buildNotification(): Notification {
        val ch = "lunar"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(ch, "Lunar Strike", NotificationManager.IMPORTANCE_LOW)
            )
        }
        return Notification.Builder(this, ch)
            .setContentTitle("Lunar Strike Assist")
            .setContentText("Capture + detection aktif")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
    }

    override fun onDestroy() {
        try { vd?.release() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        try { projection?.stop() } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
