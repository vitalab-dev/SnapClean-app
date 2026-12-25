package dev.vitalab.snapclean

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.vitalab.snapclean.ui.main.MainUiEvent
import dev.vitalab.snapclean.ui.main.MainViewModel
import dev.vitalab.snapclean.ui.main.ScreenshotTab
import dev.vitalab.snapclean.ui.screens.MainScreen
import dev.vitalab.snapclean.ui.screens.SettingsScreen
import dev.vitalab.snapclean.ui.theme.SnapCleanTheme
import dev.vitalab.snapclean.util.Formatters
import dev.vitalab.snapclean.util.LocaleHelper
import dev.vitalab.snapclean.util.PermissionHelper
import dev.vitalab.snapclean.worker.ReminderNotificationHelper

private const val ROUTE_MAIN = "main"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory(application)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val navController = rememberNavController()
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            var hasOverlayPermission by remember {
                mutableStateOf(PermissionHelper.hasOverlayPermission(context))
            }
            var pendingNotifAction by remember { mutableStateOf<String?>(null) }

            val mediaPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                viewModel.onPermissionResult(granted)
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                val action = pendingNotifAction
                pendingNotifAction = null
                when (action) {
                    "reminders" -> if (granted) viewModel.setRemindersEnabled(true)
                    "triage" -> {
                        if (granted || PermissionHelper.hasOverlayPermission(context)) {
                            viewModel.setInstantTriageEnabled(true)
                        }
                    }
                }
            }

            val deleteSenderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartIntentSenderForResult()
            ) { result ->
                viewModel.onDeleteIntentResult(result.resultCode == Activity.RESULT_OK)
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        val hasPerm = PermissionHelper.hasMediaPermission(context)
                        viewModel.onPermissionResult(hasPerm)
                        hasOverlayPermission = PermissionHelper.hasOverlayPermission(context)
                        viewModel.syncPlatformLanguage()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is MainUiEvent.LaunchDeleteSender -> {
                            val request = IntentSenderRequest.Builder(event.intentSender).build()
                            deleteSenderLauncher.launch(request)
                        }
                        is MainUiEvent.ShowDeletedMessage -> {
                            snackbarHostState.showSnackbar(
                                context.getString(
                                    R.string.cleanup_success_toast,
                                    event.count,
                                    Formatters.formatBytes(context, event.freedBytes)
                                )
                            )
                        }
                        MainUiEvent.ShowDeleteCancelled -> {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.cleanup_cancelled_toast)
                            )
                        }
                        is MainUiEvent.LaunchSystemShare -> {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/*"
                                putExtra(Intent.EXTRA_STREAM, event.item.contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            val chooser = Intent.createChooser(
                                sendIntent,
                                context.getString(R.string.action_share)
                            )
                            context.startActivity(chooser)
                        }
                        is MainUiEvent.ShowUndoSnackbar -> {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = event.message,
                                actionLabel = context.getString(R.string.snackbar_undo),
                                duration = androidx.compose.material3.SnackbarDuration.Short
                            )
                            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                viewModel.restoreUndoStates(event.undoStates)
                            }
                        }
                    }
                }
            }

            SnapCleanTheme(
                themeMode = state.preferences.themeMode,
                accentColor = state.preferences.accentColor
            ) {
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MAIN
                ) {
                    composable(ROUTE_MAIN) {
                        BackHandler(enabled = state.selectedIds.isNotEmpty()) {
                            viewModel.clearSelection()
                        }

                        MainScreen(
                            state = state,
                            snackbarHostState = snackbarHostState,
                            onRequestPermission = {
                                mediaPermissionLauncher.launch(PermissionHelper.requiredMediaPermission())
                            },
                            onOpenAppSettings = {
                                val settingsIntent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", packageName, null)
                                )
                                startActivity(settingsIntent)
                            },
                            onRefresh = viewModel::refresh,
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onSelectTab = viewModel::selectTab,
                            onToggleSelection = viewModel::toggleSelection,
                            onSelectAll = viewModel::selectAllInActiveTab,
                            onClearSelection = viewModel::clearSelection,
                            onOpenPreview = viewModel::openPreview,
                            onClosePreview = viewModel::closePreview,
                            onScheduleItem = viewModel::scheduleItem,
                            onKeepItem = viewModel::keepItem,
                            onResetToNew = viewModel::resetItemToNew,
                            onShareAndSchedule = viewModel::shareAndSchedule,
                            onScheduleSelected = viewModel::scheduleSelected,
                            onKeepSelected = viewModel::keepSelected,
                            onResetSelectedToNew = viewModel::resetSelectedToNew,
                            onDeleteSelected = viewModel::requestDeleteSelected,
                            onCleanupExpired = viewModel::requestCleanupExpired,
                            onDeleteSingle = viewModel::requestDeleteSingle,
                            onConfirmAndroid10Delete = viewModel::confirmAndroid10Delete,
                            onDismissAndroid10Delete = viewModel::dismissAndroid10DeleteDialog,
                            onSelectSortMode = viewModel::setSortMode
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            preferences = state.preferences,
                            hasOverlayPermission = hasOverlayPermission,
                            onBack = { navController.popBackStack() },
                            onSelectDefaultDays = viewModel::setDefaultTimerDays,
                            onToggleReminders = { enable ->
                                if (enable &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !PermissionHelper.hasNotificationPermission(context)
                                ) {
                                    pendingNotifAction = "reminders"
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setRemindersEnabled(enable)
                                }
                            },
                            onToggleInstantTriage = { enable ->
                                if (!enable) {
                                    viewModel.setInstantTriageEnabled(false)
                                } else if (!PermissionHelper.hasMediaPermission(context)) {
                                    Toast.makeText(
                                        context,
                                        getString(R.string.settings_triage_needs_media),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    mediaPermissionLauncher.launch(PermissionHelper.requiredMediaPermission())
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !PermissionHelper.hasNotificationPermission(context)
                                ) {
                                    pendingNotifAction = "triage"
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.setInstantTriageEnabled(true)
                                }
                            },
                            onToggleOverlay = viewModel::setOverlayEnabled,
                            onSelectPopupDelaySeconds = viewModel::setPopupDelaySeconds,
                            onOpenOverlayPermissionSettings = {
                                viewModel.setOverlayEnabled(true)
                                val overlayIntent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:$packageName")
                                )
                                startActivity(overlayIntent)
                            },
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSelectAccentColor = viewModel::setAccentColor,
                            onSelectAppLanguage = { language ->
                                val changed = language != state.preferences.appLanguage
                                viewModel.setAppLanguage(language)
                                if (changed && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    this@MainActivity.recreate()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ReminderNotificationHelper.EXTRA_OPEN_TAB_SCHEDULED, false) == true) {
            viewModel.selectTab(ScreenshotTab.SCHEDULED)
        }
    }
}
