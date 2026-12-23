package com.lunar.strikeassist

data class Blob(
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
    val area: Int
)

object State {
    @Volatile var blobs: List<Blob> = emptyList()
    @Volatile var captureW: Int = 0
    @Volatile var captureH: Int = 0
    @Volatile var screenW: Int = 0
    @Volatile var screenH: Int = 0
    @Volatile var detectionsOn: Boolean = true
    @Volatile var espOn: Boolean = true
    @Volatile var aimSensitivity: Float = 1.0f
    @Volatile var aimYOffsetPx: Float = 24f
    @Volatile var aimMaxRadiusFrac: Float = 0.35f
}a
