package dev.vitalab.snapclean.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.data.local.TimerOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ScreenshotActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val mediaStoreId = intent.getLongExtra(EXTRA_MEDIA_STORE_ID, -1L)
        val fileSizeBytes = intent.getLongExtra(EXTRA_FILE_SIZE_BYTES, 0L)
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (mediaStoreId <= 0L) return

        val app = context.applicationContext as? SnapCleanApp ?: return
        val pendingResult = goAsync()

        if (notificationId > 0) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_TRIAGE_SCHEDULE -> {
                        val optionName = intent.getStringExtra(EXTRA_TIMER_OPTION_NAME)
                        val option = TimerOption.entries.firstOrNull { it.name == optionName }
                            ?: TimerOption.THREE_DAYS
                        app.container.screenshotRepository.scheduleById(
                            mediaStoreId = mediaStoreId,
                            fileSizeBytes = fileSizeBytes,
                            timerOption = option
                        )
                    }
                    ACTION_TRIAGE_KEEP -> {
                        app.container.screenshotRepository.keepById(
                            mediaStoreId = mediaStoreId,
                            fileSizeBytes = fileSizeBytes
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_TRIAGE_SCHEDULE = "dev.vitalab.snapclean.ACTION_TRIAGE_SCHEDULE"
        const val ACTION_TRIAGE_KEEP = "dev.vitalab.snapclean.ACTION_TRIAGE_KEEP"

        private const val EXTRA_MEDIA_STORE_ID = "extra_media_store_id"
        private const val EXTRA_FILE_SIZE_BYTES = "extra_file_size_bytes"
        private const val EXTRA_TIMER_OPTION_NAME = "extra_timer_option_name"
        private const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun createScheduleIntent(
            context: Context,
            mediaStoreId: Long,
            fileSizeBytes: Long,
            timerOption: TimerOption,
            notificationId: Int
        ): Intent = Intent(context, ScreenshotActionReceiver::class.java).apply {
            action = ACTION_TRIAGE_SCHEDULE
            putExtra(EXTRA_MEDIA_STORE_ID, mediaStoreId)
            putExtra(EXTRA_FILE_SIZE_BYTES, fileSizeBytes)
            putExtra(EXTRA_TIMER_OPTION_NAME, timerOption.name)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }

        fun createKeepIntent(
            context: Context,
            mediaStoreId: Long,
            fileSizeBytes: Long,
            notificationId: Int
        ): Intent = Intent(context, ScreenshotActionReceiver::class.java).apply {
            action = ACTION_TRIAGE_KEEP
            putExtra(EXTRA_MEDIA_STORE_ID, mediaStoreId)
            putExtra(EXTRA_FILE_SIZE_BYTES, fileSizeBytes)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
    }
}
