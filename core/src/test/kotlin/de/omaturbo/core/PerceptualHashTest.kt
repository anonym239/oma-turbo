package de.omaturbo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerceptualHashTest {
    private val t = DuplicateFinder.DEFAULT_SIMILAR_THRESHOLD
    private val original = TestImages.landscape(400, 300)
    private val hash = PerceptualHash.compute(original)

    private fun d(img: GrayImage) = PerceptualHash.distance(hash, PerceptualHash.compute(img))

    @Test
    fun sameImageHasDistanceZero() {
        assertEquals(0, d(TestImages.landscape(400, 300)))
    }

    @Test
    fun resizedCopyIsSimilar() {
        // like a copy sent through a messenger: smaller resolution
        val dist = d(TestImages.landscape(160, 120))
        assertTrue("Abstand $dist", dist <= t)
    }

    @Test
    fun brighterCopyIsSimilar() {
        val dist = d(TestImages.brighter(original, 25.0))
        assertTrue("Abstand $dist", dist <= t)
    }

    @Test
    fun noisyCopyIsSimilar() {
        val dist = d(TestImages.noisy(original, 12.0))
        assertTrue("Abstand $dist", dist <= t)
    }

    @Test
    fun differentImagesAreFarApart() {
        val d1 = d(TestImages.checkerboard(400, 300))
        val d2 = d(TestImages.portrait(400, 300))
        val d3 = PerceptualHash.distance(
            PerceptualHash.compute(TestImages.checkerboard(400, 300)),
            PerceptualHash.compute(TestImages.portrait(400, 300)),
        )
        assertTrue("Abstände $d1 $d2 $d3", d1 > 2 * t && d2 > 2 * t && d3 > 2 * t)
    }

    @Test
    fun distanceCountsDifferingBits() {
        assertEquals(0, PerceptualHash.distance(0L, 0L))
        assertEquals(64, PerceptualHash.distance(0L, -1L))
        assertEquals(3, PerceptualHash.distance(0b1011L, 0b0000L))
    }

    @Test
    fun sharpPhotoScoresHigherThanBlurredOne() {
        val img = TestImages.landscape(64, 48)
        assertTrue(PerceptualHash.sharpness(img) > PerceptualHash.sharpness(TestImages.blurred(img)))
    }

    @Test
    fun resizeKeepsAverageBrightness() {
        val img = TestImages.landscape(300, 200)
        val small = img.resize(32, 32)
        assertEquals(img.pixels.average(), small.pixels.average(), 1.0)
    }

    @Test
    fun argbConversion() {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val g = GrayImage.fromArgb(intArrayOf(white, black, 0xFFFF0000.toInt(), 0xFF00FF00.toInt()), 2, 2)
        assertEquals(255.0, g[0, 0], 0.01)
        assertEquals(0.0, g[1, 0], 0.01)
        assertEquals(0.299 * 255, g[0, 1], 0.01)
        assertEquals(0.587 * 255, g[1, 1], 0.01)
    }
}
