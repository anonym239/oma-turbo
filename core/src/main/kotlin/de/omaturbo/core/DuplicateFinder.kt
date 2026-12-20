package de.omaturbo.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What the duplicate finder needs to know about one photo. */
data class PhotoCandidate(
    val id: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateTakenMillis: Long = 0L,
    val isFavorite: Boolean = false,
    val isCameraFolder: Boolean = false,
    val perceptualHash: Long? = null,
    val sharpness: Double? = null,
    val sha256: String? = null,
)

enum class GroupKind { EXACT, SIMILAR }

/**
 * A group of photos that are copies of each other or look very much alike.
 * [items] starts with the keeper (the best photo, which is never preselected).
 */
data class DuplicateGroup(
    val kind: GroupKind,
    val items: List<PhotoCandidate>,
    val keeperId: Long,
    val preselectedIds: Set<Long>,
) {
    val keeper: PhotoCandidate get() = items.first { it.id == keeperId }
    val preselectedBytes: Long get() = items.filter { it.id in preselectedIds }.sumOf { it.sizeBytes }
    val possibleBytes: Long get() = items.filter { it.id != keeperId }.sumOf { it.sizeBytes }
}

object DuplicateFinder {
    /** Maximum number of differing pHash bits (of 64) for "very similar". Deliberately strict. */
    const val DEFAULT_SIMILAR_THRESHOLD = 8

    /** Maximum difference of the long-side/short-side ratio for two photos to count as similar. */
    private const val ASPECT_TOLERANCE = 0.10

    /**
     * Only photos with the same byte size can be byte-identical,
     * so only those need the (slow) SHA-256 over the whole file.
     */
    fun needsSha256(photos: List<PhotoCandidate>): List<PhotoCandidate> =
        photos.filter { it.sizeBytes > 0 }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size > 1 }
            .flatten()

    fun findGroups(
        photos: List<PhotoCandidate>,
        similarThreshold: Int = DEFAULT_SIMILAR_THRESHOLD,
    ): List<DuplicateGroup> {
        val uf = UnionFind(photos.size)

        // 1. Exact duplicates: same SHA-256.
        photos.indices
            .filter { photos[it].sha256 != null }
            .groupBy { photos[it].sha256 }
            .values
            .forEach { idx -> for (i in 1 until idx.size) uf.union(idx[0], idx[i]) }

        // 2. Very similar: perceptual hashes differ in only a few bits.
        val hashed = photos.indices.filter { photos[it].perceptualHash != null }
        for (a in hashed.indices) {
            val i = hashed[a]
            val hi = photos[i].perceptualHash!!
            for (b in a + 1 until hashed.size) {
                val j = hashed[b]
                if (PerceptualHash.distance(hi, photos[j].perceptualHash!!) <= similarThreshold &&
                    similarAspect(photos[i], photos[j])
                ) {
                    uf.union(i, j)
                }
            }
        }

        return photos.indices
            .groupBy { uf.find(it) }
            .values
            .filter { it.size > 1 }
            .map { idx -> buildGroup(idx.map { photos[it] }) }
            .sortedWith(
                compareBy<DuplicateGroup> { it.kind != GroupKind.EXACT }
                    .thenByDescending { it.possibleBytes },
            )
    }

    /**
     * Builds a group with the best photo as keeper (or the one the user chose).
     * Preselected are only exact copies; photos that are merely similar are never preselected.
     */
    fun buildGroup(items: List<PhotoCandidate>, keeperId: Long? = null): DuplicateGroup {
        require(items.isNotEmpty())
        val keeper = keeperId?.let { id -> items.firstOrNull { it.id == id } } ?: items.sortedWith(BestFirst).first()
        val preselected = mutableSetOf<Long>()
        items.filter { it.sha256 != null }
            .groupBy { it.sha256 }
            .values
            .filter { it.size > 1 }
            .forEach { copies ->
                val keep = copies.firstOrNull { it.id == keeper.id } ?: copies.sortedWith(BestFirst).first()
                copies.filter { it.id != keep.id }.forEach { preselected += it.id }
            }
        val first = items[0].sha256
        val kind = if (first != null && items.all { it.sha256 == first }) GroupKind.EXACT else GroupKind.SIMILAR
        val ordered = listOf(keeper) + items.filter { it.id != keeper.id }.sortedWith(BestFirst)
        return DuplicateGroup(kind, ordered, keeper.id, preselected)
    }

    private fun similarAspect(a: PhotoCandidate, b: PhotoCandidate): Boolean {
        if (a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0) return true
        // Orientation-independent, because rotated copies swap width and height.
        val ra = max(a.width, a.height).toDouble() / min(a.width, a.height)
        val rb = max(b.width, b.height).toDouble() / min(b.width, b.height)
        return abs(ra - rb) / max(ra, rb) <= ASPECT_TOLERANCE
    }

    /** Orders photos from best to worst. */
    object BestFirst : Comparator<PhotoCandidate> {
        override fun compare(a: PhotoCandidate, b: PhotoCandidate): Int {
            if (a.isFavorite != b.isFavorite) return if (a.isFavorite) -1 else 1
            val pa = a.width.toLong() * a.height
            val pb = b.width.toLong() * b.height
            if (!roughlyEqual(pa.toDouble(), pb.toDouble(), 0.05)) return if (pa > pb) -1 else 1
            val sa = a.sharpness
            val sb = b.sharpness
            if (sa != null && sb != null && !roughlyEqual(sa, sb, 0.10)) return if (sa > sb) -1 else 1
            if (a.isCameraFolder != b.isCameraFolder) return if (a.isCameraFolder) -1 else 1
            if (a.sizeBytes != b.sizeBytes) return if (a.sizeBytes > b.sizeBytes) -1 else 1
            val da = if (a.dateTakenMillis > 0) a.dateTakenMillis else Long.MAX_VALUE
            val db = if (b.dateTakenMillis > 0) b.dateTakenMillis else Long.MAX_VALUE
            if (da != db) return if (da < db) -1 else 1 // the original is usually the older one
            return a.id.compareTo(b.id)
        }

        private fun roughlyEqual(x: Double, y: Double, tolerance: Double): Boolean {
            val m = max(abs(x), abs(y))
            return m == 0.0 || abs(x - y) <= tolerance * m
        }
    }

    private class UnionFind(n: Int) {
        private val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var c = x
            while (parent[c] != r) {
                val next = parent[c]
                parent[c] = r
                c = next
            }
            return r
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[max(ra, rb)] = min(ra, rb)
        }
    }
}
