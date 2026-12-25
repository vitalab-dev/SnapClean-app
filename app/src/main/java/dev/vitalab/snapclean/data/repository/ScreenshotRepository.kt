package dev.vitalab.snapclean.data.repository

import android.content.ContentResolver
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import dev.vitalab.snapclean.data.local.ScreenshotRuleDao
import dev.vitalab.snapclean.data.local.ScreenshotRuleEntity
import dev.vitalab.snapclean.data.local.ScreenshotStatus
import dev.vitalab.snapclean.data.local.TimerOption
import dev.vitalab.snapclean.data.local.UserPreferencesRepository
import dev.vitalab.snapclean.data.media.DeleteBatchOutcome
import dev.vitalab.snapclean.data.media.MediaStoreDeleteHelper
import dev.vitalab.snapclean.data.media.MediaStoreScreenshot
import dev.vitalab.snapclean.data.media.ScreenshotScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ScreenshotItem(
    val mediaStoreId: Long,
    val contentUri: Uri,
    val displayName: String,
    val capturedAtMillis: Long,
    val sizeBytes: Long,
    val relativePath: String,
    val status: ScreenshotStatus,
    val deleteAtTimestamp: Long?
) {
    fun isExpired(nowMillis: Long): Boolean =
        status == ScreenshotStatus.SCHEDULED &&
            deleteAtTimestamp != null &&
            deleteAtTimestamp <= nowMillis

    fun toMediaStoreScreenshot(): MediaStoreScreenshot = MediaStoreScreenshot(
        mediaStoreId = mediaStoreId,
        contentUri = contentUri,
        displayName = displayName,
        capturedAtMillis = capturedAtMillis,
        sizeBytes = sizeBytes,
        relativePath = relativePath
    )
}

class ScreenshotRepository(
    private val contentResolver: ContentResolver,
    private val scanner: ScreenshotScanner,
    private val deleteHelper: MediaStoreDeleteHelper,
    private val ruleDao: ScreenshotRuleDao,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val scannedMediaFlow = MutableStateFlow<List<MediaStoreScreenshot>>(emptyList())

    private var observerRegistered = false
    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scope.launch { refreshScreenshots() }
        }
    }

    val screenshotsFlow: Flow<List<ScreenshotItem>> = combine(
        scannedMediaFlow,
        ruleDao.observeAllRules()
    ) { mediaList, rules ->
        val ruleMap = rules.associateBy { it.mediaStoreId }
        mediaList.map { media ->
            val rule = ruleMap[media.mediaStoreId]
            ScreenshotItem(
                mediaStoreId = media.mediaStoreId,
                contentUri = media.contentUri,
                displayName = media.displayName,
                capturedAtMillis = media.capturedAtMillis,
                sizeBytes = media.sizeBytes,
                relativePath = media.relativePath,
                status = rule?.status ?: ScreenshotStatus.NEW,
                deleteAtTimestamp = rule?.deleteAtTimestamp
            )
        }
    }

    fun startObservingMediaStore() {
        if (observerRegistered) return
        runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
            observerRegistered = true
        }
    }

    suspend fun refreshScreenshots() = refreshMutex.withLock {
        val folderShots = scanner.scanScreenshots()
        val folderIds = folderShots.mapTo(HashSet()) { it.mediaStoreId }

        val existingRules = ruleDao.getAllRules()
        val extraRuleIds = existingRules
            .filter { it.mediaStoreId !in folderIds && it.status != ScreenshotStatus.NEW }
            .map { it.mediaStoreId }

        val extraMedia = if (extraRuleIds.isNotEmpty()) {
            scanner.queryExistingByIds(extraRuleIds)
        } else {
            emptyList()
        }
        val validExtraIds = extraMedia.mapTo(HashSet()) { it.mediaStoreId }

        // Prune rules whose underlying MediaStore files no longer exist
        val allValidIds = folderIds + validExtraIds
        val orphanIds = existingRules
            .map { it.mediaStoreId }
            .filter { it !in allValidIds }

        if (orphanIds.isNotEmpty()) {
            orphanIds.chunked(500).forEach { chunk ->
                ruleDao.deleteRulesByIds(chunk)
            }
        }

        val combined = (folderShots + extraMedia)
            .distinctBy { it.mediaStoreId }
            .sortedByDescending { it.capturedAtMillis }

        scannedMediaFlow.value = combined
    }

    suspend fun scheduleScreenshots(items: List<ScreenshotItem>, timerOption: TimerOption) {
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        val deleteAt = now + timerOption.durationMillis
        val entities = items.map { item ->
            ScreenshotRuleEntity(
                mediaStoreId = item.mediaStoreId,
                status = ScreenshotStatus.SCHEDULED,
                deleteAtTimestamp = deleteAt,
                fileSizeBytes = item.sizeBytes,
                updatedAt = now
            )
        }
        ruleDao.upsertRules(entities)
    }

    suspend fun scheduleMedia(media: MediaStoreScreenshot, timerOption: TimerOption) {
        val now = System.currentTimeMillis()
        ruleDao.upsertRule(
            ScreenshotRuleEntity(
                mediaStoreId = media.mediaStoreId,
                status = ScreenshotStatus.SCHEDULED,
                deleteAtTimestamp = now + timerOption.durationMillis,
                fileSizeBytes = media.sizeBytes,
                updatedAt = now
            )
        )
        refreshScreenshots()
    }

    suspend fun keepMedia(media: MediaStoreScreenshot) {
        val now = System.currentTimeMillis()
        ruleDao.upsertRule(
            ScreenshotRuleEntity(
                mediaStoreId = media.mediaStoreId,
                status = ScreenshotStatus.KEPT,
                deleteAtTimestamp = null,
                fileSizeBytes = media.sizeBytes,
                updatedAt = now
            )
        )
        refreshScreenshots()
    }

    suspend fun findNewFinishedScreenshotsSince(minAddedSeconds: Long): List<MediaStoreScreenshot> =
        scanner.scanNewFinishedScreenshotsSince(minAddedSeconds)

    suspend fun hasPendingScreenshotsSince(minAddedSeconds: Long): Boolean =
        scanner.hasPendingScreenshotsSince(minAddedSeconds)

    suspend fun registerNewScreenshotIfAbsent(media: MediaStoreScreenshot): Boolean {
        if (ruleDao.getRuleById(media.mediaStoreId) != null) return false
        val rowId = ruleDao.insertRuleIfAbsent(
            ScreenshotRuleEntity(
                mediaStoreId = media.mediaStoreId,
                status = ScreenshotStatus.NEW,
                deleteAtTimestamp = null,
                fileSizeBytes = media.sizeBytes,
                updatedAt = System.currentTimeMillis()
            )
        )
        return rowId != -1L
    }

    suspend fun scheduleById(mediaStoreId: Long, fileSizeBytes: Long, timerOption: TimerOption) {
        val now = System.currentTimeMillis()
        ruleDao.upsertRule(
            ScreenshotRuleEntity(
                mediaStoreId = mediaStoreId,
                status = ScreenshotStatus.SCHEDULED,
                deleteAtTimestamp = now + timerOption.durationMillis,
                fileSizeBytes = fileSizeBytes,
                updatedAt = now
            )
        )
        refreshScreenshots()
    }

    suspend fun keepById(mediaStoreId: Long, fileSizeBytes: Long) {
        val now = System.currentTimeMillis()
        ruleDao.upsertRule(
            ScreenshotRuleEntity(
                mediaStoreId = mediaStoreId,
                status = ScreenshotStatus.KEPT,
                deleteAtTimestamp = null,
                fileSizeBytes = fileSizeBytes,
                updatedAt = now
            )
        )
        refreshScreenshots()
    }

    suspend fun keepScreenshots(items: List<ScreenshotItem>) {
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        val entities = items.map { item ->
            ScreenshotRuleEntity(
                mediaStoreId = item.mediaStoreId,
                status = ScreenshotStatus.KEPT,
                deleteAtTimestamp = null,
                fileSizeBytes = item.sizeBytes,
                updatedAt = now
            )
        }
        ruleDao.upsertRules(entities)
    }

    suspend fun resetToNew(items: List<ScreenshotItem>) {
        if (items.isEmpty()) return
        items.map { it.mediaStoreId }.chunked(500).forEach { chunk ->
            ruleDao.deleteRulesByIds(chunk)
        }
    }

    suspend fun scheduleScreenshotsWithUndo(items: List<ScreenshotItem>, timerOption: TimerOption): Map<Long, ScreenshotRuleEntity?> {
        if (items.isEmpty()) return emptyMap()
        val previousStates = items.associate { item ->
            item.mediaStoreId to ruleDao.getRuleById(item.mediaStoreId)
        }
        scheduleScreenshots(items, timerOption)
        return previousStates
    }

    suspend fun keepScreenshotsWithUndo(items: List<ScreenshotItem>): Map<Long, ScreenshotRuleEntity?> {
        if (items.isEmpty()) return emptyMap()
        val previousStates = items.associate { item ->
            item.mediaStoreId to ruleDao.getRuleById(item.mediaStoreId)
        }
        keepScreenshots(items)
        return previousStates
    }

    suspend fun resetToNewWithUndo(items: List<ScreenshotItem>): Map<Long, ScreenshotRuleEntity?> {
        if (items.isEmpty()) return emptyMap()
        val previousStates = items.associate { item ->
            item.mediaStoreId to ruleDao.getRuleById(item.mediaStoreId)
        }
        resetToNew(items)
        return previousStates
    }

    suspend fun restoreRuleStates(states: Map<Long, ScreenshotRuleEntity?>) {
        if (states.isEmpty()) return
        val toUpsert = mutableListOf<ScreenshotRuleEntity>()
        val toDelete = mutableListOf<Long>()
        states.forEach { (id, entity) ->
            if (entity == null) {
                toDelete.add(id)
            } else {
                toUpsert.add(entity)
            }
        }
        if (toUpsert.isNotEmpty()) {
            ruleDao.upsertRules(toUpsert)
        }
        if (toDelete.isNotEmpty()) {
            toDelete.chunked(500).forEach { chunk ->
                ruleDao.deleteRulesByIds(chunk)
            }
        }
        refreshScreenshots()
    }

    suspend fun resolveSharedImage(uri: Uri): MediaStoreScreenshot? =
        scanner.resolveSharedImage(uri)

    suspend fun requestBatchDelete(items: List<MediaStoreScreenshot>): DeleteBatchOutcome =
        deleteHelper.deleteScreenshots(items)

    suspend fun onBatchDeletedConfirmed(deletedItems: List<MediaStoreScreenshot>) {
        if (deletedItems.isEmpty()) return
        val deletedIds = deletedItems.map { it.mediaStoreId }
        val totalFreed = deletedItems.sumOf { it.sizeBytes }
        deletedIds.chunked(500).forEach { chunk ->
            ruleDao.deleteRulesByIds(chunk)
        }
        preferencesRepository.addBytesFreedAndCount(totalFreed, deletedItems.size)
        refreshScreenshots()
    }

    suspend fun getExpiredSummaryForWorker(nowMillis: Long): Pair<Int, Long> {
        val rules = ruleDao.getRulesByStatus(ScreenshotStatus.SCHEDULED)
        val expiredRules = rules.filter { rule ->
            rule.deleteAtTimestamp != null && rule.deleteAtTimestamp <= nowMillis
        }
        if (expiredRules.isEmpty()) return 0 to 0L
        val existing = scanner.queryExistingByIds(expiredRules.map { it.mediaStoreId })
        val count = existing.size
        val bytes = existing.sumOf { it.sizeBytes }
        return count to bytes
    }
}
