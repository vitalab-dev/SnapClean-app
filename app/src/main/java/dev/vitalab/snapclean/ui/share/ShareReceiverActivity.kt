package dev.vitalab.snapclean.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import dev.vitalab.snapclean.MainActivity
import dev.vitalab.snapclean.R
import dev.vitalab.snapclean.SnapCleanApp
import dev.vitalab.snapclean.data.local.TimerOption
import dev.vitalab.snapclean.data.local.UserPreferences
import dev.vitalab.snapclean.data.media.MediaStoreScreenshot
import dev.vitalab.snapclean.ui.theme.JetBrainsMonoFontFamily
import dev.vitalab.snapclean.ui.theme.SnapCleanTheme
import dev.vitalab.snapclean.util.Formatters
import dev.vitalab.snapclean.util.LocaleHelper
import kotlinx.coroutines.launch

class ShareReceiverActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val sharedUri: Uri? = if (intent?.action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            null
        }

        if (sharedUri == null) {
            Toast.makeText(this, getString(R.string.share_sheet_error_not_found), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val app = application as SnapCleanApp
        val repository = app.container.screenshotRepository
        val prefsRepository = app.container.preferencesRepository

        setContent {
            val prefs by prefsRepository.preferences.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            var resolvedMedia by remember { mutableStateOf<MediaStoreScreenshot?>(null) }
            var isLoading by remember { mutableStateOf(true) }
            val scope = rememberCoroutineScope()

            LaunchedEffect(sharedUri) {
                resolvedMedia = repository.resolveSharedImage(sharedUri)
                isLoading = false
            }

            SnapCleanTheme(
                themeMode = prefs.themeMode,
                accentColor = prefs.accentColor
            ) {
                ShareBottomSheetContent(
                    sharedUri = sharedUri,
                    isLoading = isLoading,
                    resolvedMedia = resolvedMedia,
                    defaultTimerDays = prefs.defaultTimerDays,
                    onSchedule = { option ->
                        val media = resolvedMedia
                        if (media == null) {
                            Toast.makeText(
                                this@ShareReceiverActivity,
                                getString(R.string.share_sheet_error_not_found),
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        } else {
                            scope.launch {
                                repository.scheduleMedia(media, option)
                                val label = getString(option.labelRes)
                                Toast.makeText(
                                    this@ShareReceiverActivity,
                                    getString(R.string.share_sheet_marked_toast, label),
                                    Toast.LENGTH_SHORT
                                ).show()
                                finish()
                            }
                        }
                    },
                    onKeep = {
                        val media = resolvedMedia
                        if (media != null) {
                            scope.launch {
                                repository.keepMedia(media)
                                Toast.makeText(
                                    this@ShareReceiverActivity,
                                    getString(R.string.share_sheet_kept_toast),
                                    Toast.LENGTH_SHORT
                                ).show()
                                finish()
                            }
                        } else {
                            finish()
                        }
                    },
                    onOpenApp = {
                        val launchMain = Intent(this@ShareReceiverActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(launchMain)
                        finish()
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareBottomSheetContent(
    sharedUri: Uri,
    isLoading: Boolean,
    resolvedMedia: MediaStoreScreenshot?,
    defaultTimerDays: Int,
    onSchedule: (TimerOption) -> Unit,
    onKeep: () -> Unit,
    onOpenApp: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultOption = TimerOption.fromDefaultDays(defaultTimerDays)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(68.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = sharedUri,
                        contentDescription = stringResource(R.string.preview_screenshot_desc),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.share_sheet_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else if (resolvedMedia != null) {
                        Text(
                            text = "${resolvedMedia.displayName} · ${Formatters.formatBytes(context, resolvedMedia.sizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.share_sheet_error_not_found),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.share_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isLoading && resolvedMedia != null) {
                Button(
                    onClick = { onSchedule(defaultOption) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("share_one_tap_schedule"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_timer_delete),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            R.string.share_sheet_primary_cta,
                            stringResource(defaultOption.labelRes)
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimerOption.entries.forEach { option ->
                        FilterChip(
                            selected = option == defaultOption,
                            onClick = { onSchedule(option) },
                            label = {
                                Text(
                                    text = stringResource(option.labelRes),
                                    fontFamily = JetBrainsMonoFontFamily
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = onKeep,
                        label = { Text(stringResource(R.string.action_keep)) }
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenApp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_open_snapclean"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(text = stringResource(R.string.share_sheet_open_app))
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
