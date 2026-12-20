package de.omaturbo.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateFinderTest {
    private val landscape = PerceptualHash.compute(TestImages.landscape(400, 300))
    private val landscapeSmall = PerceptualHash.compute(TestImages.landscape(200, 150))
    private val checker = PerceptualHash.compute(TestImages.checkerboard(400, 300))
    private val portrait = PerceptualHash.compute(TestImages.portrait(300, 400))

    private fun photo(
        id: Long,
        size: Long = 1_000_000,
        w: Int = 4000,
        h: Int = 3000,
        phash: Long? = null,
        sha: String? = null,
        favorite: Boolean = false,
        camera: Boolean = true,
        date: Long = 1_700_000_000_000 + id,
        sharp: Double? = null,
    ) = PhotoCandidate(id, size, w, h, date, favorite, camera, phash, sharp, sha)

    @Test
    fun onlyPhotosWithSharedSizeNeedSha256() {
        val photos = listOf(photo(1, size = 100), photo(2, size = 100), photo(3, size = 200), photo(4, size = 0), photo(5, size = 0))
        assertEquals(setOf(1L, 2L), DuplicateFinder.needsSha256(photos).map { it.id }.toSet())
    }

    @Test
    fun exactDuplicatesAreGroupedAndPreselected() {
        val photos = listOf(
            photo(1, phash = landscape, sha = "aaa"),
            photo(2, phash = landscape, sha = "aaa", camera = false),
            photo(3, phash = landscape, sha = "aaa", camera = false),
            photo(4, phash = checker, sha = "bbb"),
        )
        val groups = DuplicateFinder.findGroups(photos)
        assertEquals(1, groups.size)
        val g = groups[0]
        assertEquals(GroupKind.EXACT, g.kind)
        assertEquals(1L, g.keeperId) // the copy in the camera folder stays
        assertEquals(setOf(2L, 3L), g.preselectedIds)
        assertEquals(2_000_000L, g.preselectedBytes)
    }

    @Test
    fun similarPhotosAreGroupedButNotPreselected() {
        val photos = listOf(
            photo(1, w = 4000, h = 3000, phash = landscape),
            photo(2, w = 1600, h = 1200, size = 300_000, phash = landscapeSmall),
            photo(3, phash = checker),
        )
        val groups = DuplicateFinder.findGroups(photos)
        assertEquals(1, groups.size)
        val g = groups[0]
        assertEquals(GroupKind.SIMILAR, g.kind)
        assertEquals(1L, g.keeperId) // the higher resolution wins
        assertTrue("Ähnliche Fotos dürfen nicht vorausgewählt sein", g.preselectedIds.isEmpty())
    }

    @Test
    fun keeperIsNeverPreselected() {
        val photos = (1L..5L).map { photo(it, phash = landscape, sha = "same") }
        val g = DuplicateFinder.findGroups(photos).single()
        assertFalse(g.keeperId in g.preselectedIds)
        assertEquals(4, g.preselectedIds.size)
    }

    @Test
    fun differentPhotosFormNoGroup() {
        val photos = listOf(photo(1, phash = landscape), photo(2, phash = checker), photo(3, w = 3000, h = 4000, phash = portrait))
        assertTrue(DuplicateFinder.findGroups(photos).isEmpty())
    }

    @Test
    fun differentAspectRatioIsNotSimilar() {
        // same hash, but a panorama vs. a normal photo: probably a crop, not a copy
        val photos = listOf(photo(1, w = 4000, h = 3000, phash = landscape), photo(2, w = 4000, h = 1500, phash = landscape))
        assertTrue(DuplicateFinder.findGroups(photos).isEmpty())
    }

    @Test
    fun rotatedCopyCountsAsSameAspect() {
        val photos = listOf(photo(1, w = 4000, h = 3000, phash = landscape), photo(2, w = 3000, h = 4000, phash = landscape))
        assertEquals(1, DuplicateFinder.findGroups(photos).size)
    }

    @Test
    fun favoriteIsAlwaysKept() {
        val photos = listOf(
            photo(1, w = 4000, h = 3000, phash = landscape, sha = "x"),
            photo(2, w = 4000, h = 3000, phash = landscape, sha = "x", favorite = true),
        )
        val g = DuplicateFinder.findGroups(photos).single()
        assertEquals(2L, g.keeperId)
        assertEquals(setOf(1L), g.preselectedIds)
    }

    @Test
    fun sharperPhotoOfBurstIsKept() {
        val photos = listOf(
            photo(1, phash = landscape, sharp = 50.0),
            photo(2, phash = landscape, sharp = 400.0),
            photo(3, phash = landscape, sharp = 120.0),
        )
        val g = DuplicateFinder.findGroups(photos).single()
        assertEquals(2L, g.keeperId)
        assertTrue(g.preselectedIds.isEmpty())
    }

    @Test
    fun mixedGroupPreselectsOnlyTheExactCopies() {
        // 1 = original, 2 = exact copy of 1, 3 = similar but re-compressed
        val photos = listOf(
            photo(1, phash = landscape, sha = "orig"),
            photo(2, phash = landscape, sha = "orig", camera = false),
            photo(3, w = 2000, h = 1500, size = 200_000, phash = landscapeSmall, sha = "other"),
        )
        val g = DuplicateFinder.findGroups(photos).single()
        assertEquals(GroupKind.SIMILAR, g.kind)
        assertEquals(1L, g.keeperId)
        assertEquals(setOf(2L), g.preselectedIds)
    }

    @Test
    fun choosingAnotherKeeperMovesThePreselection() {
        val photos = listOf(
            photo(1, phash = landscape, sha = "s"),
            photo(2, phash = landscape, sha = "s", camera = false),
        )
        val auto = DuplicateFinder.findGroups(photos).single()
        assertEquals(1L, auto.keeperId)
        val manual = DuplicateFinder.buildGroup(auto.items, keeperId = 2L)
        assertEquals(2L, manual.keeperId)
        assertEquals(setOf(1L), manual.preselectedIds)
        assertEquals(2L, manual.items.first().id)
    }

    @Test
    fun exactGroupsComeFirstThenBySavings() {
        val photos = listOf(
            photo(1, size = 5_000_000, phash = portrait, w = 3000, h = 4000),
            photo(2, size = 4_000_000, phash = portrait, w = 3000, h = 4000),
            photo(3, size = 100, phash = checker, sha = "c"),
            photo(4, size = 100, phash = checker, sha = "c"),
        )
        val groups = DuplicateFinder.findGroups(photos)
        assertEquals(listOf(GroupKind.EXACT, GroupKind.SIMILAR), groups.map { it.kind })
    }

    @Test
    fun photosWithoutHashAreIgnoredSafely() {
        val photos = listOf(photo(1), photo(2), photo(3, phash = landscape))
        assertTrue(DuplicateFinder.findGroups(photos).isEmpty())
    }

    @Test
    fun endToEndFromPixelsToGroups() {
        // Full pipeline as on the phone: pixels -> pHash -> groups
        fun cand(id: Long, img: GrayImage, size: Long) = PhotoCandidate(
            id = id, sizeBytes = size, width = img.width, height = img.height,
            perceptualHash = PerceptualHash.compute(img), sharpness = PerceptualHash.sharpness(img.resize(64, 48)),
        )
        val base = TestImages.landscape(640, 480)
        val photos = listOf(
            cand(1, base, 900_000),
            cand(2, TestImages.brighter(TestImages.landscape(320, 240), 15.0), 120_000),
            cand(3, TestImages.noisy(base, 8.0), 950_000),
            cand(4, TestImages.checkerboard(640, 480), 800_000),
            cand(5, TestImages.rotated90(TestImages.portrait(640, 480)), 700_000),
        )
        val groups = DuplicateFinder.findGroups(photos)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L, 3L), groups[0].items.map { it.id }.toSet())
        assertTrue(groups[0].preselectedIds.isEmpty())
    }
}
