package com.lunar.strikeassist

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import kotlin.math.hypot

class AimService : AccessibilityService() {
    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun snap(dx: Float, dy: Float) {
        val dist = hypot(dx, dy)
        if (dist < 8f) return

        val sens = State.aimSensitivity.coerceAtLeast(0.3f)
        val swipeDx = dx / sens
        val swipeDy = dy / sens

        val dw = resources.displayMetrics.widthPixels.toFloat()
        val dh = resources.displayMetrics.heightPixels.toFloat()

        val anchorX = dw * 0.75f
        val anchorY = dh * 0.5f

        val endX = (anchorX + swipeDx).coerceIn(dw * 0.35f, dw * 0.98f)
        val endY = (anchorY + swipeDy).coerceIn(dh * 0.05f, dh * 0.95f)

        val path = Path().apply {
            moveTo(anchorX, anchorY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 90))
            .build()
        dispatchGesture(gesture, null, null)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        var instance: AimService? = null
    }
}
