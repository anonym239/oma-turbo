package de.omaturbo.core

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Synthetic test photos, so the tests need no image files. */
object TestImages {
    /** A "landscape": soft gradients, a sun and a hill. */
    fun landscape(w: Int, h: Int): GrayImage = GrayImage(w, h, DoubleArray(w * h) { i ->
        val x = (i % w).toDouble() / w
        val y = (i / w).toDouble() / h
        var v = 60 + 120 * y
        val dx = x - 0.7
        val dy = y - 0.25
        if (dx * dx + dy * dy < 0.012) v = 245.0
        if (y > 0.65 + 0.12 * sin(x * PI * 2)) v = 40.0 + 30 * x
        v
    })

    /** A completely different picture: a checkerboard with diagonal stripes. */
    fun checkerboard(w: Int, h: Int): GrayImage = GrayImage(w, h, DoubleArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val cell = ((x * 6 / w) + (y * 6 / h)) % 2
        (if (cell == 0) 30.0 else 220.0) + if ((x + y) % 17 < 3) 20 else 0
    })

    /** A portrait-like picture: bright ellipse in the middle, dark around. */
    fun portrait(w: Int, h: Int): GrayImage = GrayImage(w, h, DoubleArray(w * h) { i ->
        val x = (i % w).toDouble() / w - 0.5
        val y = (i / w).toDouble() / h - 0.45
        if (x * x / 0.06 + y * y / 0.1 < 1) 200.0 - 80 * y else 25.0 + 50 * (i % w).toDouble() / w
    })

    fun brighter(img: GrayImage, delta: Double) =
        GrayImage(img.width, img.height, DoubleArray(img.pixels.size) { (img.pixels[it] + delta).coerceIn(0.0, 255.0) })

    fun noisy(img: GrayImage, amount: Double, seed: Int = 42): GrayImage {
        val r = Random(seed)
        return GrayImage(img.width, img.height, DoubleArray(img.pixels.size) {
            (img.pixels[it] + (r.nextDouble() * 2 - 1) * amount).coerceIn(0.0, 255.0)
        })
    }

    /** Simple 3x3 box blur: a slightly shaky photo of the same scene. */
    fun blurred(img: GrayImage): GrayImage {
        val w = img.width
        val h = img.height
        return GrayImage(w, h, DoubleArray(w * h) { i ->
            val x = i % w
            val y = i / w
            var s = 0.0
            var c = 0
            for (dy in -2..2) for (dx in -2..2) {
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until w && yy in 0 until h) { s += img[xx, yy]; c++ }
            }
            s / c
        })
    }

    fun rotated90(img: GrayImage): GrayImage {
        val w = img.width
        val h = img.height
        return GrayImage(h, w, DoubleArray(w * h) { i ->
            val nx = i % h
            val ny = i / h
            img[ny, h - 1 - nx]
        })
    }
}
