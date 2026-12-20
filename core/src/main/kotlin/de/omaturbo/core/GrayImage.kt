package de.omaturbo.core

/** A grayscale image with brightness values 0..255, stored row by row. */
class GrayImage(val width: Int, val height: Int, val pixels: DoubleArray) {
    init {
        require(width > 0 && height > 0) { "Bildgröße muss positiv sein" }
        require(pixels.size == width * height) { "Pixelanzahl passt nicht zur Bildgröße" }
    }

    operator fun get(x: Int, y: Int): Double = pixels[y * width + x]

    /** Area-averaging resize. Every source pixel contributes by the share of its area. */
    fun resize(newWidth: Int, newHeight: Int): GrayImage {
        require(newWidth > 0 && newHeight > 0)
        if (newWidth == width && newHeight == height) return this
        val out = DoubleArray(newWidth * newHeight)
        val sx = width.toDouble() / newWidth
        val sy = height.toDouble() / newHeight
        for (ty in 0 until newHeight) {
            val y0 = ty * sy
            val y1 = y0 + sy
            for (tx in 0 until newWidth) {
                val x0 = tx * sx
                val x1 = x0 + sx
                var sum = 0.0
                var area = 0.0
                var y = y0.toInt()
                while (y < y1 && y < height) {
                    val wy = minOf(y + 1.0, y1) - maxOf(y.toDouble(), y0)
                    var x = x0.toInt()
                    while (x < x1 && x < width) {
                        val wx = minOf(x + 1.0, x1) - maxOf(x.toDouble(), x0)
                        val w = wx * wy
                        sum += this[x, y] * w
                        area += w
                        x++
                    }
                    y++
                }
                out[ty * newWidth + tx] = if (area > 0) sum / area else 0.0
            }
        }
        return GrayImage(newWidth, newHeight, out)
    }

    companion object {
        /** Converts packed ARGB pixels (as from android.graphics.Bitmap.getPixels) to brightness. */
        fun fromArgb(argb: IntArray, width: Int, height: Int): GrayImage {
            require(argb.size == width * height)
            val out = DoubleArray(argb.size)
            for (i in argb.indices) {
                val c = argb[i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                out[i] = 0.299 * r + 0.587 * g + 0.114 * b
            }
            return GrayImage(width, height, out)
        }
    }
}
