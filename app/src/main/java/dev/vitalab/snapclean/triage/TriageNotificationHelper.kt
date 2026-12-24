package dev.vitalab.snapclean.triage

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Size
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.vitalab.snapclean.MainActivity
import dev.vitalab.snapclean.R
import dev.vitalab.snapclean.data.local.AppLanguage
import dev.vitalab.snapclean.data.local.TimerOption
import dev.vitalab.snapclean.data.media.MediaStoreScreenshot
import dev.vitalab.snapclean.receiver.ScreenshotActionReceiver
import dev.vitalab.snapclean.util.Formatters
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.util.PermissionHelper

object TriageNotificationHelper {
    const val CHANNEL_ID = "snapclean_triage_headsup"

    fun ensureChannel(
        context: Context,
        appLanguage: AppLanguage = LocaleHelper.getCachedLanguage(context)
    ) {
        val localizedContext = LocaleHelper.localizedContext(context, appLanguage)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val channel = NotificationChannel(
            CHANNEL_ID,
            localizedContext.getString(R.string.triage_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = localizedContext.getString(R.string.triage_channel_desc)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun notificationIdFor(mediaStoreId: Long): Int =
        20_000 + ((mediaStoreId % 10_000L).toInt().let { if (it < 0) -it else it })

    fun showTriageNotification(
        context: Context,
        media: MediaStoreScreenshot,
        appLanguage: AppLanguage = LocaleHelper.getCachedLanguage(context)
    ) {
        if (!PermissionHelper.hasNotificationPermission(context)) return
        ensureChannel(context, appLanguage)

        val localizedContext = LocaleHelper.localizedContext(context, appLanguage)
        val notifId = notificationIdFor(media.mediaStoreId)
        val thumbnail: Bitmap? = runCatching {
            context.contentResolver.loadThumbnail(media.contentUri, Size(512, 512), null)
        }.getOrNull()

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(localizedContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_timer_delete)
            .setContentTitle(localizedContext.getString(R.string.triage_prompt_title))
            .setContentText("${media.displayName} · ${Formatters.formatBytes(localizedContext, media.sizeBytes)}")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (thumbnail != null) {
            builder.setLargeIcon(thumbnail)
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(thumbnail)
                    .bigLargeIcon(null as Bitmap?)
            )
        }

        val quickTimers = listOf(
            TimerOption.ONE_HOUR,
            TimerOption.ONE_DAY,
            TimerOption.THREE_DAYS
        )
        quickTimers.forEachIndexed { index, option ->
            val actionIntent = ScreenshotActionReceiver.createScheduleIntent(
                context = context,
                mediaStoreId = media.mediaStoreId,
                fileSizeBytes = media.sizeBytes,
                timerOption = option,
                notificationId = notifId
            )
            val pi = PendingIntent.getBroadcast(
                context,
                notifId * 10 + index + 1,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, localizedContext.getString(option.labelRes), pi)
        }

        val keepIntent = ScreenshotActionReceiver.createKeepIntent(
            context = context,
            mediaStoreId = media.mediaStoreId,
            fileSizeBytes = media.sizeBytes,
            notificationId = notifId
        )
        val keepPi = PendingIntent.getBroadcast(
            context,
            notifId * 10 + 9,
            keepIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, localizedContext.getString(R.string.action_keep), keepPi)

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }
}
