package dev.vitalab.snapclean.ui.main

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.data.local.AppLanguage
import dev.vitalab.snapclean.data.local.ScreenshotRuleEntity
import dev.vitalab.snapclean.data.local.ScreenshotStatus
import dev.vitalab.snapclean.data.local.ThemeMode
import dev.vitalab.snapclean.data.local.TimerOption
import dev.vitalab.snapclean.data.local.UserPreferences
import dev.vitalab.snapclean.data.media.DeleteBatchOutcome
import dev.vitalab.snapclean.data.media.MediaStoreScreenshot
import dev.vitalab.snapclean.data.repository.ScreenshotItem
import dev.vitalab.snapclean.ui.theme.AccentColor
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.util.PermissionHelper
import dev.vitalab.snapclean.worker.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ScreenshotTab {
    NEW,
    SCHEDULED,
    KEPT
}

sealed interface MainUiEvent {
    data class LaunchDeleteSender(val intentSender: IntentSender) : MainUiEvent
    data class ShowDeletedMessage(val count: Int, val freedBytes: Long) : MainUiEvent
    data object ShowDeleteCancelled : MainUiEvent
    data class LaunchSystemShare(val item: ScreenshotItem) : MainUiEvent
    data class ShowUndoSnackbar(val message: String, val undoStates: Map<Long, ScreenshotRuleEntity?>) : MainUiEvent
}

data class PendingDeleteSession(
    val pendingItems: List<MediaStoreScreenshot>,
    val alreadyDeletedIds: List<Long>,
    val alreadyFreedBytes: Long
)

data class MainUiState(
    val hasMediaPermission: Boolean = false,
    val isRefreshing: Boolean = false,
    val activeTab: ScreenshotTab = ScreenshotTab.NEW,
    val newItems: List<ScreenshotItem> = emptyList(),
    val scheduledItems: List<ScreenshotItem> = emptyList(),
    val keptItems: List<ScreenshotItem> = emptyList(),
    val expiredItems: List<ScreenshotItem> = emptyList(),
    val expiredTotalBytes: Long = 0L,
    val selectedIds: Set<Long> = emptySet(),
    val previewItem: ScreenshotItem? = null,
    val showAndroid10DeleteDialog: Boolean = false,
    val pendingAndroid10Items: List<ScreenshotItem> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val preferences: UserPreferences = UserPreferences()
) {
    val activeItems: List<ScreenshotItem>
        get() = when (activeTab) {
            ScreenshotTab.NEW -> newItems
            ScreenshotTab.SCHEDULED -> scheduledItems
            ScreenshotTab.KEPT -> keptItems
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SnapCleanApp
    private val repository = app.container.screenshotRepository
    private val preferencesRepository = app.container.preferencesRepository

    private val hasPermissionFlow = MutableStateFlow(PermissionHelper.hasMediaPermission(application))
    private val isRefreshingFlow = MutableStateFlow(false)
    private val activeTabFlow = MutableStateFlow(ScreenshotTab.NEW)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val previewIdFlow = MutableStateFlow<Long?>(null)
    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())
    private val android10DialogItemsFlow = MutableStateFlow<List<ScreenshotItem>>(emptyList())

    private var activeDeleteSession: PendingDeleteSession? = null

    private val _events = MutableSharedFlow<MainUiEvent>()
    val events: SharedFlow<MainUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        hasPermissionFlow,
        isRefreshingFlow,
        activeTabFlow,
        repository.screenshotsFlow,
        preferencesRepository.preferences,
        selectedIdsFlow,
        previewIdFlow,
        nowMillisFlow,
        android10DialogItemsFlow
    ) { values ->
        val hasPerm = values[0] as Boolean
        val refreshing = values[1] as Boolean
        val tab = values[2] as ScreenshotTab
        @Suppress("UNCHECKED_CAST")
        val allItems = values[3] as List<ScreenshotItem>
        val prefs = values[4] as UserPreferences
        @Suppress("UNCHECKED_CAST")
        val selectedIds = values[5] as Set<Long>
        val previewId = values[6] as Long?
        val nowMillis = values[7] as Long
        @Suppress("UNCHECKED_CAST")
        val dialogItems = values[8] as List<ScreenshotItem>

        val comparator = when (prefs.sortMode) {
            dev.vitalab.snapclean.data.local.ScreenshotSortMode.NEWEST -> compareByDescending<ScreenshotItem> { it.capturedAtMillis }
            dev.vitalab.snapclean.data.local.ScreenshotSortMode.OLDEST -> compareBy { it.capturedAtMillis }
            dev.vitalab.snapclean.data.local.ScreenshotSortMode.LARGEST -> compareByDescending { it.sizeBytes }
        }
        val newList = allItems.filter { it.status == ScreenshotStatus.NEW }.sortedWith(comparator)
        val scheduledRaw = allItems.filter { it.status == ScreenshotStatus.SCHEDULED }
        val expiredGroup = scheduledRaw.filter { it.isExpired(nowMillis) }.sortedWith(comparator)
        val activeGroup = scheduledRaw.filter { !it.isExpired(nowMillis) }.sortedWith(comparator)
        val scheduledList = expiredGroup + activeGroup
        val keptList = allItems.filter { it.status == ScreenshotStatus.KEPT }.sortedWith(comparator)
        val expiredList = expiredGroup

        val visibleIds = when (tab) {
            ScreenshotTab.NEW -> newList
            ScreenshotTab.SCHEDULED -> scheduledList
            ScreenshotTab.KEPT -> keptList
        }.mapTo(HashSet()) { it.mediaStoreId }

        val validSelection = selectedIds.intersect(visibleIds)

        MainUiState(
            hasMediaPermission = hasPerm,
            isRefreshing = refreshing,
            activeTab = tab,
            newItems = newList,
            scheduledItems = scheduledList,
            keptItems = keptList,
            expiredItems = expiredList,
            expiredTotalBytes = expiredList.sumOf { it.sizeBytes },
            selectedIds = validSelection,
            previewItem = previewId?.let { id -> allItems.firstOrNull { it.mediaStoreId == id } },
            showAndroid10DeleteDialog = dialogItems.isNotEmpty(),
            pendingAndroid10Items = dialogItems,
            nowMillis = nowMillis,
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(hasMediaPermission = PermissionHelper.hasMediaPermission(application))
    )

    init {
        if (PermissionHelper.hasMediaPermission(application)) {
            repository.startObservingMediaStore()
            refresh()
        }
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                nowMillisFlow.value = System.currentTimeMillis()
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        val current = PermissionHelper.hasMediaPermission(getApplication()) || granted
        hasPermissionFlow.value = current
        if (current) {
            repository.startObservingMediaStore()
            refresh()
        }
    }

    fun refresh() {
        if (!PermissionHelper.hasMediaPermission(getApplication())) return
        viewModelScope.launch {
            isRefreshingFlow.value = true
            nowMillisFlow.value = System.currentTimeMillis()
            repository.refreshScreenshots()
            isRefreshingFlow.value = false
        }
    }

    fun selectTab(tab: ScreenshotTab) {
        activeTabFlow.value = tab
        selectedIdsFlow.value = emptySet()
    }

    fun toggleSelection(mediaStoreId: Long) {
        selectedIdsFlow.update { current ->
            if (mediaStoreId in current) current - mediaStoreId else current + mediaStoreId
        }
    }

    fun selectAllInActiveTab() {
        val activeIds = uiState.value.activeItems.mapTo(HashSet()) { it.mediaStoreId }
        selectedIdsFlow.value = activeIds
    }

    fun clearSelection() {
        selectedIdsFlow.value = emptySet()
    }

    fun openPreview(item: ScreenshotItem) {
        previewIdFlow.value = item.mediaStoreId
    }

    fun closePreview() {
        previewIdFlow.value = null
    }

    fun scheduleItem(item: ScreenshotItem, timerOption: TimerOption) {
        viewModelScope.launch {
            nowMillisFlow.value = System.currentTimeMillis()
            val undoStates = repository.scheduleScreenshotsWithUndo(listOf(item), timerOption)
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_status_changed), undoStates))
        }
    }

    fun keepItem(item: ScreenshotItem) {
        viewModelScope.launch {
            val undoStates = repository.keepScreenshotsWithUndo(listOf(item))
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_status_changed), undoStates))
        }
    }

    fun resetItemToNew(item: ScreenshotItem) {
        viewModelScope.launch {
            val undoStates = repository.resetToNewWithUndo(listOf(item))
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_status_changed), undoStates))
        }
    }

    fun scheduleSelected(timerOption: TimerOption) {
        val selected = uiState.value.activeItems.filter { it.mediaStoreId in uiState.value.selectedIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            nowMillisFlow.value = System.currentTimeMillis()
            val undoStates = repository.scheduleScreenshotsWithUndo(selected, timerOption)
            selectedIdsFlow.value = emptySet()
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_batch_updated, selected.size), undoStates))
        }
    }

    fun keepSelected() {
        val selected = uiState.value.activeItems.filter { it.mediaStoreId in uiState.value.selectedIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val undoStates = repository.keepScreenshotsWithUndo(selected)
            selectedIdsFlow.value = emptySet()
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_batch_updated, selected.size), undoStates))
        }
    }

    fun resetSelectedToNew() {
        val selected = uiState.value.activeItems.filter { it.mediaStoreId in uiState.value.selectedIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            val undoStates = repository.resetToNewWithUndo(selected)
            selectedIdsFlow.value = emptySet()
            _events.emit(MainUiEvent.ShowUndoSnackbar(getApplication<SnapCleanApp>().getString(dev.vitalab.snapclean.R.string.snackbar_batch_updated, selected.size), undoStates))
        }
    }

    fun restoreUndoStates(states: Map<Long, dev.vitalab.snapclean.data.local.ScreenshotRuleEntity?>) {
        viewModelScope.launch {
            repository.restoreRuleStates(states)
        }
    }

    fun setSortMode(mode: dev.vitalab.snapclean.data.local.ScreenshotSortMode) {
        viewModelScope.launch {
            preferencesRepository.setSortMode(mode)
        }
    }

    fun shareAndSchedule(item: ScreenshotItem) {
        viewModelScope.launch {
            if (item.status != ScreenshotStatus.SCHEDULED) {
                val defaultOption = TimerOption.fromDefaultDays(uiState.value.preferences.defaultTimerDays)
                repository.scheduleScreenshots(listOf(item), defaultOption)
            }
            _events.emit(MainUiEvent.LaunchSystemShare(item))
        }
    }

    fun requestCleanupExpired() {
        val expired = uiState.value.expiredItems
        if (expired.isEmpty()) return
        requestCleanupItems(expired)
    }

    fun requestDeleteSelected() {
        val selected = uiState.value.activeItems.filter { it.mediaStoreId in uiState.value.selectedIds }
        if (selected.isEmpty()) return
        requestCleanupItems(selected)
    }

    fun requestDeleteSingle(item: ScreenshotItem) {
        previewIdFlow.value = null
        requestCleanupItems(listOf(item))
    }

    private fun requestCleanupItems(items: List<ScreenshotItem>) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
            android10DialogItemsFlow.value = items
        } else {
            executeDeleteMedia(items.map { it.toMediaStoreScreenshot() }, alreadyDeleted = emptyList(), alreadyFreed = 0L)
        }
    }

    fun dismissAndroid10DeleteDialog() {
        android10DialogItemsFlow.value = emptyList()
    }

    fun confirmAndroid10Delete() {
        val items = android10DialogItemsFlow.value
        android10DialogItemsFlow.value = emptyList()
        if (items.isNotEmpty()) {
            executeDeleteMedia(items.map { it.toMediaStoreScreenshot() }, alreadyDeleted = emptyList(), alreadyFreed = 0L)
        }
    }

    private fun executeDeleteMedia(
        pendingItems: List<MediaStoreScreenshot>,
        alreadyDeleted: List<Long>,
        alreadyFreed: Long
    ) {
        viewModelScope.launch {
            when (val outcome = repository.requestBatchDelete(pendingItems)) {
                is DeleteBatchOutcome.RequiresConfirmation -> {
                    activeDeleteSession = PendingDeleteSession(
                        pendingItems = outcome.pendingItems,
                        alreadyDeletedIds = alreadyDeleted + outcome.alreadyDeletedIds,
                        alreadyFreedBytes = alreadyFreed + outcome.alreadyFreedBytes
                    )
                    _events.emit(MainUiEvent.LaunchDeleteSender(outcome.intentSender))
                }
                is DeleteBatchOutcome.Completed -> {
                    val allDeletedIds = (alreadyDeleted + outcome.deletedIds).toSet()
                    val deletedMedia = pendingItems.filter { it.mediaStoreId in allDeletedIds }
                    val totalFreed = alreadyFreed + outcome.freedBytes
                    if (allDeletedIds.isNotEmpty()) {
                        repository.onBatchDeletedConfirmed(deletedMedia)
                        selectedIdsFlow.value = emptySet()
                        _events.emit(MainUiEvent.ShowDeletedMessage(allDeletedIds.size, totalFreed))
                    }
                    activeDeleteSession = null
                }
            }
        }
    }

    fun onDeleteIntentResult(approved: Boolean) {
        val session = activeDeleteSession ?: return
        activeDeleteSession = null

        viewModelScope.launch {
            if (!approved) {
                if (session.alreadyDeletedIds.isNotEmpty()) {
                    // Android 10 partial progress before cancellation
                    repository.refreshScreenshots()
                }
                _events.emit(MainUiEvent.ShowDeleteCancelled)
                return@launch
            }

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                // MediaStore.createDeleteRequest already deleted all pendingItems
                repository.onBatchDeletedConfirmed(session.pendingItems)
                selectedIdsFlow.value = emptySet()
                _events.emit(
                    MainUiEvent.ShowDeletedMessage(
                        count = session.pendingItems.size,
                        freedBytes = session.pendingItems.sumOf { it.sizeBytes }
                    )
                )
            } else {
                // Android 10: retry deleting remaining items (first one now has permission)
                executeDeleteMedia(
                    pendingItems = session.pendingItems,
                    alreadyDeleted = session.alreadyDeletedIds,
                    alreadyFreed = session.alreadyFreedBytes
                )
            }
        }
    }

    fun setDefaultTimerDays(days: Int) {
        viewModelScope.launch {
            preferencesRepository.setDefaultTimerDays(days)
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRemindersEnabled(enabled)
            ReminderScheduler.syncSchedule(getApplication(), enabled)
        }
    }

    fun setInstantTriageEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setInstantTriageEnabled(enabled)
            dev.vitalab.snapclean.service.ScreenshotMonitorService.sync(getApplication(), enabled)
        }
    }

    fun setOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setOverlayEnabled(enabled)
        }
    }

    fun setPopupDelaySeconds(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setPopupDelaySeconds(seconds)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setAccentColor(accentColor: AccentColor) {
        viewModelScope.launch {
            preferencesRepository.setAccentColor(accentColor)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        LocaleHelper.saveCachedLanguage(getApplication(), language)
        viewModelScope.launch {
            preferencesRepository.setAppLanguage(language)
        }
        LocaleHelper.applyPlatformLocale(getApplication(), language)
    }

    fun syncPlatformLanguage() {
        val platformLanguage = LocaleHelper.readPlatformAppLanguage(getApplication()) ?: return
        viewModelScope.launch {
            val current = preferencesRepository.preferences.first().appLanguage
            if (current != platformLanguage) {
                LocaleHelper.saveCachedLanguage(getApplication(), platformLanguage)
                preferencesRepository.setAppLanguage(platformLanguage)
            }
        }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(application) as T
                }
            }
    }
}
