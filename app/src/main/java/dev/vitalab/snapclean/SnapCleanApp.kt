package dev.vitalab.snapclean

import android.app.Application
import dev.vitalab.snapclean.data.local.SnapCleanDatabase
import dev.vitalab.snapclean.data.local.UserPreferencesRepository
import dev.vitalab.snapclean.data.media.MediaStoreDeleteHelper
import dev.vitalab.snapclean.data.media.ScreenshotScanner
import dev.vitalab.snapclean.data.repository.ScreenshotRepository
import dev.vitalab.snapclean.service.ScreenshotMonitorService
import dev.vitalab.snapclean.triage.TriageNotificationHelper
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.worker.ReminderNotificationHelper
import dev.vitalab.snapclean.worker.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database = SnapCleanDatabase.create(application)
    val preferencesRepository = UserPreferencesRepository(application)
    private val scanner = ScreenshotScanner(application)
    private val deleteHelper = MediaStoreDeleteHelper(application)

    val screenshotRepository = ScreenshotRepository(
        contentResolver = application.contentResolver,
        scanner = scanner,
        deleteHelper = deleteHelper,
        ruleDao = database.screenshotRuleDao(),
        preferencesRepository = preferencesRepository
    )
}

class SnapCleanApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        val cachedLanguage = LocaleHelper.getCachedLanguage(this)
        ReminderNotificationHelper.ensureChannel(this, cachedLanguage)
        TriageNotificationHelper.ensureChannel(this, cachedLanguage)
        appScope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            LocaleHelper.saveCachedLanguage(this@SnapCleanApp, prefs.appLanguage)
            ReminderNotificationHelper.ensureChannel(this@SnapCleanApp, prefs.appLanguage)
            TriageNotificationHelper.ensureChannel(this@SnapCleanApp, prefs.appLanguage)
            ReminderScheduler.syncSchedule(this@SnapCleanApp, prefs.remindersEnabled)
            if (prefs.instantTriageEnabled) {
                ScreenshotMonitorService.sync(this@SnapCleanApp, true)
            }
        }
    }
}
