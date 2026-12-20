package de.omaturbo.app.data

import android.content.Context
import android.graphics.Bitmap
import android.util.Size
import de.omaturbo.core.DuplicateFinder
import de.omaturbo.core.DuplicateGroup
import de.omaturbo.core.GrayImage
import de.omaturbo.core.PerceptualHash
import de.omaturbo.core.PhotoCandidate
import de.omaturbo.core.Sha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.coroutineContext

data class ScanResult(val groups: List<DuplicateGroup>, val photosById: Map<Long, MediaItem>, val scannedCount: Int)

/** Finds duplicate photos entirely on the phone. Nothing leaves the device. */
class PhotoScanner(private val context: Context, private val media: MediaRepository) {

    suspend fun scan(onProgress: (phase: String, done: Int, total: Int) -> Unit): ScanResult = withContext(Dispatchers.IO) {
        val photos = media.images()
        val total = photos.size
        onProgress("Fotos werden verglichen", 0, total)

        // 1. Perceptual hash + sharpness from a small thumbnail (fast, no full decode).
        val done = AtomicInteger()
        val limit = Semaphore(4)
        val candidates = coroutineScope {
            photos.map { item ->
                async {
                    limit.withPermit {
                        ensureActive()
                        val c = analyze(item)
                        val n = done.incrementAndGet()
                        if (n % 10 == 0 || n == total) onProgress("Fotos werden verglichen", n, total)
                        c
                    }
                }
            }.awaitAll()
        }

        // 2. SHA-256 only for photos that share their exact byte size with another photo.
        val needSha = DuplicateFinder.needsSha256(candidates)
        val shaById = HashMap<Long, String>()
        val itemsById = photos.associateBy { it.id }
        needSha.forEachIndexed { i, c ->
            coroutineContext.ensureActive()
            if (i % 5 == 0) onProgress("Exakte Kopien werden geprüft", i, needSha.size)
            val item = itemsById.getValue(c.id)
            runCatching { media.openStream(item.uri)?.use { Sha256.hex(it) } }.getOrNull()?.let { shaById[c.id] = it }
        }
        val withSha = candidates.map { c -> shaById[c.id]?.let { c.copy(sha256 = it) } ?: c }

        onProgress("Gruppen werden gebildet", total, total)
        val groups = DuplicateFinder.findGroups(withSha)
        ScanResult(groups, photos.associateBy { it.id }, total)
    }

    private fun analyze(item: MediaItem): PhotoCandidate {
        var phash: Long? = null
        var sharp: Double? = null
        try {
            val bmp = context.contentResolver.loadThumbnail(item.uri, Size(256, 256), null)
            val soft = if (bmp.config == Bitmap.Config.HARDWARE) bmp.copy(Bitmap.Config.ARGB_8888, false) else bmp
            val px = IntArray(soft.width * soft.height)
            soft.getPixels(px, 0, soft.width, 0, 0, soft.width, soft.height)
            val gray = GrayImage.fromArgb(px, soft.width, soft.height)
            phash = PerceptualHash.compute(gray)
            sharp = PerceptualHash.sharpness(gray.resize(64, 64))
            if (soft !== bmp) soft.recycle()
            bmp.recycle()
        } catch (_: Exception) {
            // Broken or unreadable image: it simply takes no part in "similar".
        }
        return PhotoCandidate(
            id = item.id,
            sizeBytes = item.sizeBytes,
            width = item.width,
            height = item.height,
            dateTakenMillis = item.dateTakenMillis,
            isFavorite = item.isFavorite,
            isCameraFolder = item.relativePath.startsWith("DCIM/Camera", ignoreCase = true),
            perceptualHash = phash,
            sharpness = sharp,
        )
    }
}
