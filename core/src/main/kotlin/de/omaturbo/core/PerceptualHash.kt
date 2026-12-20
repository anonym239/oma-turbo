package de.omaturbo.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * DCT-based perceptual hash (pHash), 64 bits.
 * Images that look alike (resized, recompressed, slightly brighter) get hashes
 * that differ in only a few bits; different images differ in about half of them.
 */
object PerceptualHash {
    private const val N = 32
    private const val K = 8

    private val cosTable: Array<DoubleArray> = Array(K) { u ->
        DoubleArray(N) { x -> cos((2 * x + 1) * u * PI / (2 * N)) }
    }
    private val scale = DoubleArray(K) { if (it == 0) sqrt(1.0 / N) else sqrt(2.0 / N) }

    fun compute(image: GrayImage): Long {
        val img = image.resize(N, N)
        val coeffs = DoubleArray(K * K)
        // Separable DCT: first along x for every row, then along y.
        val rowPass = Array(N) { DoubleArray(K) }
        for (y in 0 until N) {
            for (u in 0 until K) {
                var s = 0.0
                val c = cosTable[u]
                for (x in 0 until N) s += img[x, y] * c[x]
                rowPass[y][u] = s
            }
        }
        for (v in 0 until K) {
            val c = cosTable[v]
            for (u in 0 until K) {
                var s = 0.0
                for (y in 0 until N) s += rowPass[y][u] * c[y]
                coeffs[v * K + u] = scale[u] * scale[v] * s
            }
        }
        // Median without the DC term (overall brightness).
        val sorted = coeffs.copyOfRange(1, coeffs.size).sorted()
        val median = sorted[sorted.size / 2]
        var hash = 0L
        for (i in 1 until coeffs.size) {
            if (coeffs[i] > median) hash = hash or (1L shl i)
        }
        return hash
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /**
     * Variance of the Laplacian: a simple sharpness measure.
     * Blurry photos score low, sharp ones high. Used to pick the best photo of a burst.
     */
    fun sharpness(image: GrayImage): Double {
        if (image.width < 3 || image.height < 3) return 0.0
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until image.height - 1) {
            for (x in 1 until image.width - 1) {
                val lap = 4 * image[x, y] - image[x - 1, y] - image[x + 1, y] - image[x, y - 1] - image[x, y + 1]
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        val mean = sum / count
        return sumSq / count - mean * mean
    }
}
