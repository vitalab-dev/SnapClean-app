package dev.vitalab.snapclean.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.vitalab.snapclean.MainActivity
import dev.vitalab.snapclean.R
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.data.local.AppLanguage
import dev.vitalab.snapclean.util.Formatters
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.util.PermissionHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SnapCleanApp ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.preferences.first()

        if (!prefs.remindersEnabled || !PermissionHelper.hasNotificationPermission(applicationContext)) {
            return Result.success()
        }

        if (!PermissionHelper.hasMediaPermission(applicationContext)) {
            return Result.success()
        }

        val (expiredCount, expiredBytes) = container.screenshotRepository.getExpiredSummaryForWorker(
            System.currentTimeMillis()
        )

        if (expiredCount > 0) {
            ReminderNotificationHelper.showExpiredSummaryNotification(
                context = applicationContext,
                count = expiredCount,
                totalBytes = expiredBytes,
                appLanguage = prefs.appLanguage
            )
        }

        return Result.success()
    }
}

object ReminderNotificationHelper {
    const val CHANNEL_ID = "snapclean_reminders"
    private const val NOTIFICATION_ID = 1001

    fun ensureChannel(
        context: Context,
        appLanguage: AppLanguage = LocaleHelper.getCachedLanguage(context)
    ) {
        val localizedContext = LocaleHelper.localizedContext(context, appLanguage)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val channel = NotificationChannel(
            CHANNEL_ID,
            localizedContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = localizedContext.getString(R.string.notification_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    fun showExpiredSummaryNotification(
        context: Context,
        count: Int,
        totalBytes: Long,
        appLanguage: AppLanguage = LocaleHelper.getCachedLanguage(context)
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context, appLanguage)

        val localizedContext = LocaleHelper.localizedContext(context, appLanguage)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB_SCHEDULED, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sizeFormatted = Formatters.formatBytes(localizedContext, totalBytes)
        val bodyText = localizedContext.resources.getQuantityString(
            R.plurals.notification_expired_body,
            count,
            count,
            sizeFormatted
        )
        val notification = NotificationCompat.Builder(localizedContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_delete)
            .setContentTitle(localizedContext.getString(R.string.notification_expired_title))
            .setContentText(bodyText)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    const val EXTRA_OPEN_TAB_SCHEDULED = "extra_open_tab_scheduled"
}

object ReminderScheduler {
    private const val UNIQUE_WORK_NAME = "snapclean_daily_reminder"

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(12, TimeUnit.HOURS)
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
