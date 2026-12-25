package dev.vitalab.snapclean.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.snapclean.R
import dev.vitalab.snapclean.data.local.TimerOption
import dev.vitalab.snapclean.data.repository.ScreenshotItem
import dev.vitalab.snapclean.ui.components.EmptyTabState
import dev.vitalab.snapclean.ui.components.PermissionRequestState
import dev.vitalab.snapclean.ui.components.ScreenshotCard
import dev.vitalab.snapclean.ui.components.ScreenshotPreviewDialog
import dev.vitalab.snapclean.ui.main.MainUiState
import dev.vitalab.snapclean.ui.main.ScreenshotTab
import dev.vitalab.snapclean.ui.theme.JetBrainsMonoFontFamily
import dev.vitalab.snapclean.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectTab: (ScreenshotTab) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenPreview: (ScreenshotItem) -> Unit,
    onClosePreview: () -> Unit,
    onScheduleItem: (ScreenshotItem, TimerOption) -> Unit,
    onKeepItem: (ScreenshotItem) -> Unit,
    onResetToNew: (ScreenshotItem) -> Unit,
    onShareAndSchedule: (ScreenshotItem) -> Unit,
    onScheduleSelected: (TimerOption) -> Unit,
    onKeepSelected: () -> Unit,
    onResetSelectedToNew: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCleanupExpired: () -> Unit,
    onDeleteSingle: (ScreenshotItem) -> Unit,
    onConfirmAndroid10Delete: () -> Unit,
    onDismissAndroid10Delete: () -> Unit,
    onSelectSortMode: (dev.vitalab.snapclean.data.local.ScreenshotSortMode) -> Unit
) {
    val context = LocalContext.current
    val isSelectionMode = state.selectedIds.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (isSelectionMode) {
                    TopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.selected_count, state.selectedIds.size),
                                style = MaterialTheme.typography.titleLarge
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onClearSelection,
                                modifier = Modifier.testTag("clear_selection_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_clear_selection)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.testTag("select_all_button")
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_select_all),
                                    contentDescription = stringResource(R.string.action_select_all)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                } else {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (state.preferences.totalBytesFreed > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = Formatters.formatBytes(context, state.preferences.totalBytesFreed),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            if (state.hasMediaPermission) {
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.action_refresh)
                                    )
                                }
                            }
                            var showSortMenu by remember { mutableStateOf(false) }
                            Box {
                                IconButton(
                                    onClick = { showSortMenu = true },
                                    modifier = Modifier.testTag("sort_menu_button")
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_expand_more),
                                        contentDescription = stringResource(R.string.sort_menu_title)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false }
                                ) {
                                    dev.vitalab.snapclean.data.local.ScreenshotSortMode.entries.forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(mode.labelRes)) },
                                            onClick = {
                                                onSelectSortMode(mode)
                                                showSortMenu = false
                                            },
                                            trailingIcon = {
                                                if (state.preferences.sortMode == mode) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("sort_option_${mode.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = stringResource(R.string.action_settings)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = isSelectionMode,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        BatchSelectionBar(
                            activeTab = state.activeTab,
                            onScheduleSelected = onScheduleSelected,
                            onKeepSelected = onKeepSelected,
                            onResetSelectedToNew = onResetSelectedToNew,
                            onDeleteSelected = onDeleteSelected
                        )
                    }

                    if (!useRail && !isSelectionMode) {
                        SnapCleanNavigationBar(
                            activeTab = state.activeTab,
                            newCount = state.newItems.size,
                            scheduledCount = state.scheduledItems.size,
                            keptCount = state.keptItems.size,
                            onSelectTab = onSelectTab
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    SnapCleanNavigationRail(
                        activeTab = state.activeTab,
                        newCount = state.newItems.size,
                        scheduledCount = state.scheduledItems.size,
                        keptCount = state.keptItems.size,
                        onSelectTab = onSelectTab
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (state.isRefreshing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    if (!state.hasMediaPermission) {
                        PermissionRequestState(
                            onRequestPermission = onRequestPermission,
                            onOpenAppSettings = onOpenAppSettings
                        )
                    } else {
                        val items = state.activeItems
                        val showCleanupBanner = state.activeTab == ScreenshotTab.SCHEDULED && state.expiredItems.isNotEmpty()

                        if (items.isEmpty()) {
                            EmptyTabState(tab = state.activeTab)
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = 24.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (showCleanupBanner) {
                                    item(key = "expired_cleanup_banner") {
                                        ExpiredCleanupBanner(
                                            expiredCount = state.expiredItems.size,
                                            expiredBytes = state.expiredTotalBytes,
                                            onCleanupClick = onCleanupExpired
                                        )
                                    }
                                }

                                items(
                                    items = items,
                                    key = { it.mediaStoreId }
                                ) { item ->
                                    ScreenshotCard(
                                        item = item,
                                        nowMillis = state.nowMillis,
                                        isSelected = item.mediaStoreId in state.selectedIds,
                                        isSelectionMode = isSelectionMode,
                                        onClickCard = { onToggleSelection(item.mediaStoreId) },
                                        onLongClickCard = { onToggleSelection(item.mediaStoreId) },
                                        onOpenPreview = { onOpenPreview(item) },
                                        onSchedule = { timer -> onScheduleItem(item, timer) },
                                        onKeep = { onKeepItem(item) },
                                        onResetToNew = { onResetToNew(item) },
                                        onShareAndSchedule = { onShareAndSchedule(item) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    state.previewItem?.let { preview ->
        ScreenshotPreviewDialog(
            item = preview,
            nowMillis = state.nowMillis,
            onDismiss = onClosePreview,
            onSchedule = { timer -> onScheduleItem(preview, timer) },
            onKeep = { onKeepItem(preview) },
            onShareAndSchedule = { onShareAndSchedule(preview) },
            onDeleteNow = { onDeleteSingle(preview) }
        )
    }

    if (state.showAndroid10DeleteDialog) {
        val totalBytes = state.pendingAndroid10Items.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = onDismissAndroid10Delete,
            title = { Text(stringResource(R.string.cleanup_confirm_title)) },
            text = {
                val deleteCount = state.pendingAndroid10Items.size
                Text(
                    pluralStringResource(
                        R.plurals.cleanup_confirm_body,
                        deleteCount,
                        deleteCount,
                        Formatters.formatBytes(context, totalBytes)
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmAndroid10Delete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_android10_delete")
                ) {
                    Text(stringResource(R.string.cleanup_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissAndroid10Delete) {
                    Text(stringResource(R.string.cleanup_cancel_action))
                }
            }
        )
    }
}

@Composable
private fun ExpiredCleanupBanner(
    expiredCount: Int,
    expiredBytes: Long,
    onCleanupClick: () -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Button(
                onClick = onCleanupClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("cleanup_expired_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_broom_clean),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.cleanup_expired_button,
                        expiredCount,
                        Formatters.formatBytes(context, expiredBytes)
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BatchSelectionBar(
    activeTab: ScreenshotTab,
    onScheduleSelected: (TimerOption) -> Unit,
    onKeepSelected: () -> Unit,
    onResetSelectedToNew: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimerOption.entries.forEach { option ->
                FilterChip(
                    selected = false,
                    onClick = { onScheduleSelected(option) },
                    label = {
                        Text(
                            text = stringResource(option.labelRes),
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                )
            }

            if (activeTab != ScreenshotTab.KEPT) {
                FilterChip(
                    selected = false,
                    onClick = onKeepSelected,
                    label = { Text(stringResource(R.string.action_keep)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_keep_bookmark),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            } else {
                FilterChip(
                    selected = false,
                    onClick = onResetSelectedToNew,
                    label = { Text(stringResource(R.string.action_unkeep_to_new)) }
                )
            }

            FilterChip(
                selected = false,
                onClick = onDeleteSelected,
                label = { Text(stringResource(R.string.action_delete_now)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    labelColor = MaterialTheme.colorScheme.onErrorContainer,
                    iconColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                border = null
            )
        }
    }
}

@Composable
private fun SnapCleanNavigationBar(
    activeTab: ScreenshotTab,
    newCount: Int,
    scheduledCount: Int,
    keptCount: Int,
    onSelectTab: (ScreenshotTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        NavigationBarItem(
            selected = activeTab == ScreenshotTab.NEW,
            onClick = { onSelectTab(ScreenshotTab.NEW) },
            modifier = Modifier.testTag("tab_new"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_inbox_screenshots,
                    count = newCount,
                    contentDescription = stringResource(R.string.tab_new)
                )
            },
            label = { Text(stringResource(R.string.tab_new)) }
        )

        NavigationBarItem(
            selected = activeTab == ScreenshotTab.SCHEDULED,
            onClick = { onSelectTab(ScreenshotTab.SCHEDULED) },
            modifier = Modifier.testTag("tab_scheduled"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_timer_delete,
                    count = scheduledCount,
                    contentDescription = stringResource(R.string.tab_scheduled)
                )
            },
            label = { Text(stringResource(R.string.tab_scheduled)) }
        )

        NavigationBarItem(
            selected = activeTab == ScreenshotTab.KEPT,
            onClick = { onSelectTab(ScreenshotTab.KEPT) },
            modifier = Modifier.testTag("tab_kept"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_keep_bookmark,
                    count = keptCount,
                    contentDescription = stringResource(R.string.tab_kept)
                )
            },
            label = { Text(stringResource(R.string.tab_kept)) }
        )
    }
}

@Composable
private fun SnapCleanNavigationRail(
    activeTab: ScreenshotTab,
    newCount: Int,
    scheduledCount: Int,
    keptCount: Int,
    onSelectTab: (ScreenshotTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        NavigationRailItem(
            selected = activeTab == ScreenshotTab.NEW,
            onClick = { onSelectTab(ScreenshotTab.NEW) },
            modifier = Modifier.testTag("rail_tab_new"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_inbox_screenshots,
                    count = newCount,
                    contentDescription = stringResource(R.string.tab_new)
                )
            },
            label = { Text(stringResource(R.string.tab_new)) }
        )

        NavigationRailItem(
            selected = activeTab == ScreenshotTab.SCHEDULED,
            onClick = { onSelectTab(ScreenshotTab.SCHEDULED) },
            modifier = Modifier.testTag("rail_tab_scheduled"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_timer_delete,
                    count = scheduledCount,
                    contentDescription = stringResource(R.string.tab_scheduled)
                )
            },
            label = { Text(stringResource(R.string.tab_scheduled)) }
        )

        NavigationRailItem(
            selected = activeTab == ScreenshotTab.KEPT,
            onClick = { onSelectTab(ScreenshotTab.KEPT) },
            modifier = Modifier.testTag("rail_tab_kept"),
            icon = {
                TabBadgeIcon(
                    iconRes = R.drawable.ic_keep_bookmark,
                    count = keptCount,
                    contentDescription = stringResource(R.string.tab_kept)
                )
            },
            label = { Text(stringResource(R.string.tab_kept)) }
        )
    }
}

@Composable
private fun TabBadgeIcon(
    iconRes: Int,
    count: Int,
    contentDescription: String
) {
    BadgedBox(
        badge = {
            if (count > 0) {
                Badge {
                    Text(
                        text = if (count > 99) "99+" else count.toString(),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
            }
        }
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            modifier = Modifier.size(22.dp)
        )
    }
}
