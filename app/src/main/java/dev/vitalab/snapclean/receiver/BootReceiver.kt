package dev.vitalab.snapclean.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.service.ScreenshotMonitorService
import dev.vitalab.snapclean.util.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val app = context.applicationContext as? SnapCleanApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = app.container.preferencesRepository.preferences.first()
                if (prefs.instantTriageEnabled && PermissionHelper.hasMediaPermission(context)) {
                    ScreenshotMonitorService.start(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
