package dev.vitalab.snapclean.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.vitalab.snapclean.MainActivity
import dev.vitalab.snapclean.R
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.data.local.AppLanguage
import dev.vitalab.snapclean.data.local.ThemeMode
import dev.vitalab.snapclean.data.media.MediaStoreScreenshot
import dev.vitalab.snapclean.triage.FloatingTriageOverlay
import dev.vitalab.snapclean.triage.TriageNotificationHelper
import dev.vitalab.snapclean.ui.theme.AccentColor
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Collections

class ScreenshotMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkMutex = Mutex()
    private val processedIds: MutableSet<Long> = Collections.synchronizedSet(HashSet())

    private var serviceStartTimeMillis: Long = 0L
    private var pendingScanJob: Job? = null
    private var overlay: FloatingTriageOverlay? = null
    private var observerRegistered = false

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            scheduleScreenshotCheck()
        }
    }

    override fun onCreate() {
        super.onCreate()
        serviceStartTimeMillis = System.currentTimeMillis()
        overlay = FloatingTriageOverlay(this)

        val initialLanguage = LocaleHelper.getCachedLanguage(this)
        ensureMonitorChannel(initialLanguage)
        TriageNotificationHelper.ensureChannel(this, initialLanguage)

        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            MONITOR_NOTIFICATION_ID,
            buildOngoingNotification(initialLanguage),
            foregroundType
        )

        observeLanguageUpdates()
        registerObserverIfPermitted()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!PermissionHelper.hasMediaPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        registerObserverIfPermitted()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        if (observerRegistered) {
            runCatching { contentResolver.unregisterContentObserver(mediaObserver) }
            observerRegistered = false
        }
        pendingScanJob?.cancel()
        overlay?.dismiss()
        overlay = null
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeLanguageUpdates() {
        val app = application as? SnapCleanApp ?: return
        serviceScope.launch {
            app.container.preferencesRepository.preferences
                .map { it.appLanguage }
                .distinctUntilChanged()
                .drop(1)
                .collect { language ->
                    ensureMonitorChannel(language)
                    TriageNotificationHelper.ensureChannel(this@ScreenshotMonitorService, language)
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(MONITOR_NOTIFICATION_ID, buildOngoingNotification(language))
                }
        }
    }

    private fun registerObserverIfPermitted() {
        if (observerRegistered || !PermissionHelper.hasMediaPermission(this)) return
        runCatching {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
            observerRegistered = true
        }
    }

    private fun scheduleScreenshotCheck() {
        pendingScanJob?.cancel()
        pendingScanJob = serviceScope.launch {
            checkForNewScreenshots()
        }
    }

    private suspend fun checkForNewScreenshots() = checkMutex.withLock {
        if (!PermissionHelper.hasMediaPermission(this@ScreenshotMonitorService)) return@withLock
        val app = application as? SnapCleanApp ?: return@withLock
        val repository = app.container.screenshotRepository
        val prefsRepository = app.container.preferencesRepository

        val minAddedSeconds = (serviceStartTimeMillis / 1000L) - 2L

        var fresh = emptyList<MediaStoreScreenshot>()
        var attempts = 0
        while (attempts < 10) {
            val candidates = repository.findNewFinishedScreenshotsSince(minAddedSeconds)
            fresh = candidates.filter { media ->
                media.capturedAtMillis >= serviceStartTimeMillis - 2_000L &&
                    media.mediaStoreId !in processedIds
            }
            if (fresh.isNotEmpty()) break

            // Poll briefly at 250 ms only while a new screenshot row is still IS_PENDING == 1
            if (repository.hasPendingScreenshotsSince(minAddedSeconds)) {
                attempts++
                delay(250L)
            } else {
                break
            }
        }

        if (fresh.isEmpty()) return@withLock

        val prefs = prefsRepository.preferences.first()
        val delayMillis = prefs.popupDelaySeconds.coerceIn(0, 5) * 1000L
        var anyInserted = false

        for (media in fresh) {
            processedIds.add(media.mediaStoreId)
            val inserted = repository.registerNewScreenshotIfAbsent(media)
            if (inserted) {
                anyInserted = true
                serviceScope.launch {
                    if (delayMillis > 0L) {
                        delay(delayMillis)
                    }
                    triggerTriageUi(
                        media = media,
                        overlayEnabled = prefs.overlayEnabled,
                        themeMode = prefs.themeMode,
                        accentColor = prefs.accentColor,
                        appLanguage = prefs.appLanguage
                    )
                }
            }
        }

        if (anyInserted) {
            repository.refreshScreenshots()
        }
    }

    private suspend fun triggerTriageUi(
        media: MediaStoreScreenshot,
        overlayEnabled: Boolean,
        themeMode: ThemeMode,
        accentColor: AccentColor,
        appLanguage: AppLanguage
    ) {
        val app = application as? SnapCleanApp ?: return
        val repository = app.container.screenshotRepository

        if (overlayEnabled && PermissionHelper.hasOverlayPermission(this)) {
            withContext(Dispatchers.Main) {
                overlay?.show(
                    media = media,
                    themeMode = themeMode,
                    accentColor = accentColor,
                    appLanguage = appLanguage,
                    onSchedule = { option ->
                        serviceScope.launch {
                            repository.scheduleById(media.mediaStoreId, media.sizeBytes, option)
                        }
                    },
                    onKeep = {
                        serviceScope.launch {
                            repository.keepById(media.mediaStoreId, media.sizeBytes)
                        }
                    },
                    onDismiss = { }
                )
            }
        } else {
            TriageNotificationHelper.showTriageNotification(this, media, appLanguage)
        }
    }

    private fun ensureMonitorChannel(appLanguage: AppLanguage) {
        val localizedContext = LocaleHelper.localizedContext(this, appLanguage)
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val channel = NotificationChannel(
            MONITOR_CHANNEL_ID,
            localizedContext.getString(R.string.monitor_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = localizedContext.getString(R.string.monitor_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildOngoingNotification(appLanguage: AppLanguage): Notification {
        val localizedContext = LocaleHelper.localizedContext(this, appLanguage)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(localizedContext, MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_delete)
            .setContentTitle(localizedContext.getString(R.string.monitor_notification_title))
            .setContentText(localizedContext.getString(R.string.monitor_notification_body))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        private const val MONITOR_CHANNEL_ID = "snapclean_monitor_service"
        private const val MONITOR_NOTIFICATION_ID = 1002

        fun start(context: Context) {
            if (!PermissionHelper.hasMediaPermission(context)) return
            val intent = Intent(context, ScreenshotMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenshotMonitorService::class.java))
        }

        fun sync(context: Context, enabled: Boolean) {
            if (enabled && PermissionHelper.hasMediaPermission(context)) {
                start(context)
            } else {
                stop(context)
            }
        }
    }
}
