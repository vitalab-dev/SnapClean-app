package dev.vitalab.snapclean.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MediaStoreScreenshot(
    val mediaStoreId: Long,
    val contentUri: Uri,
    val displayName: String,
    val capturedAtMillis: Long,
    val sizeBytes: Long,
    val relativePath: String
)

class ScreenshotScanner(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    suspend fun scanScreenshots(): List<MediaStoreScreenshot> = withContext(Dispatchers.IO) {
        val results = mutableListOf<MediaStoreScreenshot>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.RELATIVE_PATH
        )

        val selection = "${MediaStore.Images.Media.IS_PENDING} = 0 AND (" +
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
            "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
            "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?)"
        val selectionArgs = arrayOf("Pictures/Screenshots%", "DCIM/Screenshots%", "Screenshots")
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "screenshot_$id.png"
                    val dateAddedSec = cursor.getLong(addedCol)
                    val dateTakenMs = cursor.getLong(takenCol)
                    val capturedAt = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val relPath = cursor.getString(pathCol) ?: ""

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    results += MediaStoreScreenshot(
                        mediaStoreId = id,
                        contentUri = contentUri,
                        displayName = name,
                        capturedAtMillis = capturedAt,
                        sizeBytes = size,
                        relativePath = relPath
                    )
                }
            }
        }

        results.sortedByDescending { it.capturedAtMillis }
    }

    suspend fun scanNewFinishedScreenshotsSince(minAddedSeconds: Long): List<MediaStoreScreenshot> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<MediaStoreScreenshot>()
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.RELATIVE_PATH
            )

            val selection = "${MediaStore.Images.Media.IS_PENDING} = 0 AND " +
                "${MediaStore.Images.Media.DATE_ADDED} >= ? AND (" +
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
                "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?)"
            val selectionArgs = arrayOf(
                minAddedSeconds.toString(),
                "Pictures/Screenshots%",
                "DCIM/Screenshots%",
                "Screenshots"
            )
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

            runCatching {
                resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                    val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "screenshot_$id.png"
                        val dateAddedSec = cursor.getLong(addedCol)
                        val dateTakenMs = cursor.getLong(takenCol)
                        val capturedAt = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val relPath = cursor.getString(pathCol) ?: ""

                        results += MediaStoreScreenshot(
                            mediaStoreId = id,
                            contentUri = ContentUris.withAppendedId(collection, id),
                            displayName = name,
                            capturedAtMillis = capturedAt,
                            sizeBytes = size,
                            relativePath = relPath
                        )
                    }
                }
            }
            results
        }

    suspend fun hasPendingScreenshotsSince(minAddedSeconds: Long): Boolean =
        withContext(Dispatchers.IO) {
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val projection = arrayOf(MediaStore.Images.Media._ID)
            val selection = "${MediaStore.Images.Media.IS_PENDING} = 1 AND " +
                "${MediaStore.Images.Media.DATE_ADDED} >= ? AND (" +
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ? OR " +
                "${MediaStore.Images.Media.BUCKET_DISPLAY_NAME} = ?)"
            val selectionArgs = arrayOf(
                minAddedSeconds.toString(),
                "Pictures/Screenshots%",
                "DCIM/Screenshots%",
                "Screenshots"
            )
            runCatching {
                resolver.query(collection, projection, selection, selectionArgs, null)?.use { cursor ->
                    return@withContext cursor.moveToFirst()
                }
            }
            false
        }

    suspend fun queryExistingByIds(ids: List<Long>): List<MediaStoreScreenshot> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val found = mutableListOf<MediaStoreScreenshot>()
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.RELATIVE_PATH
        )

        ids.chunked(400).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val selection = "${MediaStore.Images.Media._ID} IN ($placeholders)"
            val args = chunk.map { it.toString() }.toTypedArray()

            runCatching {
                resolver.query(collection, projection, selection, args, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                    val takenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                    val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "screenshot_$id.png"
                        val dateAddedSec = cursor.getLong(addedCol)
                        val dateTakenMs = cursor.getLong(takenCol)
                        val capturedAt = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L
                        val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                        val relPath = cursor.getString(pathCol) ?: ""

                        found += MediaStoreScreenshot(
                            mediaStoreId = id,
                            contentUri = ContentUris.withAppendedId(collection, id),
                            displayName = name,
                            capturedAtMillis = capturedAt,
                            sizeBytes = size,
                            relativePath = relPath
                        )
                    }
                }
            }
        }
        found
    }

    suspend fun resolveSharedImage(uri: Uri): MediaStoreScreenshot? = withContext(Dispatchers.IO) {
        val candidateMediaUri = if (uri.authority == MediaStore.AUTHORITY) {
            uri
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getMediaUri(context, uri) }.getOrNull()
        } else {
            null
        }

        if (candidateMediaUri != null) {
            val directId = runCatching { ContentUris.parseId(candidateMediaUri) }.getOrNull()
            if (directId != null && directId > 0L) {
                queryExistingByIds(listOf(directId)).firstOrNull()?.let { return@withContext it }
            }
        }

        // Fallback: read DISPLAY_NAME & SIZE from the shared URI and match in MediaStore
        var sharedName: String? = null
        var sharedSize: Long? = null
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) sharedName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sharedSize = cursor.getLong(sizeIdx)
                }
            }
        }

        val name = sharedName ?: uri.lastPathSegment?.substringAfterLast('/')
        if (name.isNullOrBlank()) return@withContext null

        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.RELATIVE_PATH
        )

        val selection = if (sharedSize != null && sharedSize > 0L) {
            "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.SIZE} = ?"
        } else {
            "${MediaStore.Images.Media.DISPLAY_NAME} = ?"
        }
        val args = if (sharedSize != null && sharedSize > 0L) {
            arrayOf(name, sharedSize.toString())
        } else {
            arrayOf(name)
        }

        runCatching {
            resolver.query(
                collection,
                projection,
                selection,
                args,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID))
                    val dispName = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)) ?: name
                    val dateAddedSec = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED))
                    val dateTakenMs = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN))
                    val capturedAt = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L
                    val size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)).coerceAtLeast(0L)
                    val relPath = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.RELATIVE_PATH)) ?: ""

                    return@withContext MediaStoreScreenshot(
                        mediaStoreId = id,
                        contentUri = ContentUris.withAppendedId(collection, id),
                        displayName = dispName,
                        capturedAtMillis = capturedAt,
                        sizeBytes = size,
                        relativePath = relPath
                    )
                }
            }
        }
        null
    }
}
