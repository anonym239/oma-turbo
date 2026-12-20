package de.omaturbo.app.data

import android.app.PendingIntent
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import java.io.File

enum class MediaKind { IMAGE, VIDEO, AUDIO, OTHER }

data class MediaItem(
    val id: Long,
    /** URI in the matching MediaStore collection (images, videos, audio or files). */
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val dateTakenMillis: Long,
    val dateModifiedMillis: Long,
    val width: Int,
    val height: Int,
    val relativePath: String,
    val isFavorite: Boolean,
    val mimeType: String,
    val durationMs: Long,
    val kind: MediaKind,
    /** Absolute path, only known with "Zugriff auf alle Dateien". */
    val path: String? = null,
) {
    val isApk: Boolean get() = mimeType == APK_MIME || name.endsWith(".apk", ignoreCase = true)

    /** Only real photos/videos/music can go into Android's trash. */
    val canBeTrashed: Boolean get() = kind != MediaKind.OTHER
}

const val APK_MIME = "application/vnd.android.package-archive"

class MediaRepository(private val context: Context) {
    private val resolver get() = context.contentResolver

    private val imageCollection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    private val videoCollection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    private val audioCollection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    private val filesCollection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)

    fun images(selection: String? = null, args: Array<String>? = null): List<MediaItem> =
        query(imageCollection, MediaKind.IMAGE, selection, args, "${MediaStore.MediaColumns.DATE_TAKEN} DESC")

    fun screenshots(): List<MediaItem> = images(
        "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
        arrayOf("%Screenshots%"),
    ).sortedBy { it.dateTakenMillis.takeIf { d -> d > 0 } ?: it.dateModifiedMillis }

    fun largeVideos(minBytes: Long = 50_000_000L): List<MediaItem> = query(
        videoCollection, MediaKind.VIDEO,
        "${MediaStore.MediaColumns.SIZE} >= ?", arrayOf(minBytes.toString()),
        "${MediaStore.MediaColumns.SIZE} DESC",
    )

    /**
     * APK files anywhere and files in "Download" older than [olderThanDays] days.
     * Needs "Zugriff auf alle Dateien"; without it Android only shows Turbo its own files here.
     */
    fun oldDownloadsAndApks(olderThanDays: Int = 90): List<MediaItem> {
        val cutoffSec = System.currentTimeMillis() / 1000 - olderThanDays * 86_400L
        val selection = "(${MediaStore.MediaColumns.MIME_TYPE} = ? OR ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?) OR " +
            "(${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.DATE_MODIFIED} < ?)"
        val args = arrayOf(APK_MIME, "%.apk", "Download/%", cutoffSec.toString())
        return query(filesCollection, MediaKind.OTHER, selection, args, "${MediaStore.MediaColumns.SIZE} DESC")
            .filter { item -> item.sizeBytes > 0 && item.path?.let { File(it).isFile } != false }
            .sortedWith(compareByDescending<MediaItem> { it.isApk }.thenByDescending { it.sizeBytes })
    }

    private fun query(
        collection: Uri,
        defaultKind: MediaKind,
        selection: String?,
        args: Array<String>?,
        sortOrder: String,
    ): List<MediaItem> {
        val isFiles = collection == filesCollection
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.SIZE)
            add(MediaStore.MediaColumns.DATE_TAKEN)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.RELATIVE_PATH)
            add(MediaStore.MediaColumns.IS_FAVORITE)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DURATION)
            add(MediaStore.MediaColumns.ORIENTATION)
            if (isFiles) {
                add(MediaStore.Files.FileColumns.MEDIA_TYPE)
                @Suppress("DEPRECATION")
                add(MediaStore.MediaColumns.DATA)
            }
        }.toTypedArray()

        val result = ArrayList<MediaItem>()
        resolver.query(collection, projection, selection, args, sortOrder)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val iTaken = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val iMod = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val iW = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val iPath = c.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            val iFav = c.getColumnIndexOrThrow(MediaStore.MediaColumns.IS_FAVORITE)
            val iMime = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val iDur = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            val iOri = c.getColumnIndexOrThrow(MediaStore.MediaColumns.ORIENTATION)
            val iType = if (isFiles) c.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE) else -1
            @Suppress("DEPRECATION")
            val iData = if (isFiles) c.getColumnIndex(MediaStore.MediaColumns.DATA) else -1

            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val kind = if (isFiles) kindOf(c.intOrZero(iType)) else defaultKind
                val itemUri = ContentUris.withAppendedId(collectionFor(kind), id)
                var w = c.intOrZero(iW)
                var h = c.intOrZero(iH)
                val orientation = c.intOrZero(iOri)
                if (orientation == 90 || orientation == 270) { val t = w; w = h; h = t }
                result += MediaItem(
                    id = id,
                    uri = itemUri,
                    name = c.getString(iName) ?: "Unbenannt",
                    sizeBytes = c.longOrZero(iSize),
                    dateTakenMillis = c.longOrZero(iTaken),
                    dateModifiedMillis = c.longOrZero(iMod) * 1000,
                    width = w,
                    height = h,
                    relativePath = c.getString(iPath) ?: "",
                    isFavorite = c.intOrZero(iFav) == 1,
                    mimeType = c.getString(iMime) ?: "",
                    durationMs = c.longOrZero(iDur),
                    kind = kind,
                    path = if (iData >= 0) c.getString(iData) else null,
                )
            }
        }
        return result
    }

    private fun kindOf(mediaType: Int) = when (mediaType) {
        MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE -> MediaKind.IMAGE
        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> MediaKind.VIDEO
        MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO -> MediaKind.AUDIO
        else -> MediaKind.OTHER
    }

    private fun collectionFor(kind: MediaKind) = when (kind) {
        MediaKind.IMAGE -> imageCollection
        MediaKind.VIDEO -> videoCollection
        MediaKind.AUDIO -> audioCollection
        MediaKind.OTHER -> filesCollection
    }

    /**
     * Asks Android to move the items to its trash. Android shows its own confirmation dialog;
     * the items can be restored for 30 days (e.g. in the Gallery or Google Photos).
     */
    fun trashRequest(items: List<MediaItem>): IntentSender {
        val uris = items.filter { it.canBeTrashed }.map { it.uri }
        val pending: PendingIntent = MediaStore.createTrashRequest(resolver, uris, true)
        return pending.intentSender
    }

    /**
     * Deletes files that Android has no trash for (e.g. APK or PDF files).
     * Only called after the user confirmed a clear warning. Needs "Zugriff auf alle Dateien".
     * Returns the bytes that were really deleted.
     */
    fun deletePermanently(items: List<MediaItem>): Long {
        var freed = 0L
        for (item in items) {
            val deleted = runCatching { resolver.delete(item.uri, null, null) > 0 }.getOrDefault(false) ||
                (item.path?.let { runCatching { File(it).delete() }.getOrDefault(false) } ?: false)
            if (deleted) freed += item.sizeBytes
        }
        return freed
    }

    fun openStream(uri: Uri) = resolver.openInputStream(uri)

    private fun Cursor.intOrZero(i: Int) = if (i < 0 || isNull(i)) 0 else getInt(i)
    private fun Cursor.longOrZero(i: Int) = if (i < 0 || isNull(i)) 0L else getLong(i)
}
