package com.lunar.strikeassist

import android.graphics.Bitmap

class Detector {
    var redRMin = 170
    var redGMax = 95
    var redBMax = 95
    var minBlobArea = 12
    var maxBlobArea = 4000
    var minAspect = 1.2f
    var maxAspect = 12f
    var minH = 2
    var maxH = 40

    fun detect(bmp: Bitmap, crossCenterX: Float, crossCenterY: Float): List<Blob> {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        val visited = BooleanArray(w * h)
        val blobs = mutableListOf<Blob>()

        for (i in pixels.indices) {
            if (visited[i]) continue
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (r < redRMin || g > redGMax || b > redBMax) continue

            val queue = ArrayDeque<Int>()
            queue.add(i); visited[i] = true
            var minX = w; var minY = h; var maxX = 0; var maxY = 0; var count = 0

            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                val x = idx % w; val y = idx / w
                count++
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y

                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx; val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val ni = ny * w + nx
                    if (visited[ni]) continue
                    val np = pixels[ni]
                    val nr = (np shr 16) and 0xFF
                    val ng = (np shr 8) and 0xFF
                    val nb = np and 0xFF
                    if (nr >= redRMin && ng <= redGMax && nb <= redBMax) {
                        visited[ni] = true
                        queue.add(ni)
                    }
                }
            }

            if (count < minBlobArea || count > maxBlobArea) continue

            val bw = maxX - minX + 1
            val bh = maxY - minY + 1
            if (bh < minH || bh > maxH) continue
            val aspect = bw.toFloat() / bh
            if (aspect < minAspect || aspect > maxAspect) continue

            val cx = (minX + maxX) / 2f
            val cy = (minY + maxY) / 2f
            if (cy < h * 0.12f || cy > h * 0.88f) continue
            if (cx < w * 0.08f || cx > w * 0.92f) continue

            blobs.add(Blob(cx, cy, bw.toFloat(), bh.toFloat(), count))
        }

        return blobs.sortedBy { Math.hypot((it.cx - crossCenterX).toDouble(),
                                           (it.cy - crossCenterY).toDouble()) }
    }
}2
