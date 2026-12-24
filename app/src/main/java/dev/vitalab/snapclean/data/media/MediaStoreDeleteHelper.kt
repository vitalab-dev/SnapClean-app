package dev.vitalab.snapclean.data.media

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface DeleteBatchOutcome {
    data class RequiresConfirmation(
        val intentSender: IntentSender,
        val pendingItems: List<MediaStoreScreenshot>,
        val alreadyDeletedIds: List<Long> = emptyList(),
        val alreadyFreedBytes: Long = 0L
    ) : DeleteBatchOutcome

    data class Completed(
        val deletedIds: List<Long>,
        val freedBytes: Long
    ) : DeleteBatchOutcome
}

class MediaStoreDeleteHelper(private val context: Context) {

    suspend fun deleteScreenshots(items: List<MediaStoreScreenshot>): DeleteBatchOutcome =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) {
                return@withContext DeleteBatchOutcome.Completed(emptyList(), 0L)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val uris: List<Uri> = items.map { it.contentUri }
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, uris)
                DeleteBatchOutcome.RequiresConfirmation(
                    intentSender = pendingIntent.intentSender,
                    pendingItems = items
                )
            } else {
                // Android 10 (API 29) fallback: delete one by one, handling RecoverableSecurityException
                val deletedIds = mutableListOf<Long>()
                var freedBytes = 0L
                val remaining = items.toMutableList()

                while (remaining.isNotEmpty()) {
                    val current = remaining.first()
                    try {
                        val rows = context.contentResolver.delete(current.contentUri, null, null)
                        if (rows > 0) {
                            deletedIds += current.mediaStoreId
                            freedBytes += current.sizeBytes
                        }
                        remaining.removeAt(0)
                    } catch (recoverable: RecoverableSecurityException) {
                        return@withContext DeleteBatchOutcome.RequiresConfirmation(
                            intentSender = recoverable.userAction.actionIntent.intentSender,
                            pendingItems = remaining.toList(),
                            alreadyDeletedIds = deletedIds,
                            alreadyFreedBytes = freedBytes
                        )
                    } catch (_: SecurityException) {
                        remaining.removeAt(0)
                    }
                }

                DeleteBatchOutcome.Completed(
                    deletedIds = deletedIds,
                    freedBytes = freedBytes
                )
            }
        }
}
