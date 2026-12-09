package io.github.gamehacra.appscaler.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.gamehacra.appscaler.BuildConfig
import io.github.gamehacra.appscaler.R
import io.github.gamehacra.appscaler.compat.DownscaleChangeIds
import io.github.gamehacra.appscaler.compat.PrivilegeChecker
import io.github.gamehacra.appscaler.compat.PrivilegeStatus
import io.github.gamehacra.appscaler.data.AppFilter
import io.github.gamehacra.appscaler.data.LocaleHelper
import io.github.gamehacra.appscaler.data.ManagedApp
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScalerScreen(
    viewModel: AppScalerViewModel,
    onLanguageSelected: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.snackbarEvent) {
        val event = state.snackbarEvent ?: return@LaunchedEffect
        val message = when (event) {
            is SnackbarEvent.ApplyFailed ->
                context.getString(R.string.msg_apply_failed, event.errorMessage)
            is SnackbarEvent.Reapplied ->
                context.getString(R.string.msg_reapplied_summary, event.succeeded, event.total)
            SnackbarEvent.NothingToReapply ->
                context.getString(R.string.msg_nothing_to_reapply)
            is SnackbarEvent.ResetAllDone ->
                context.getString(R.string.msg_reset_all_done, event.count)
            is SnackbarEvent.LaunchFailed ->
                context.getString(R.string.msg_launch_failed, event.appLabel)
        }
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    if (searchExpanded) {
                        OutlinedTextField(
                            value = state.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.search_apps_hint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        viewModel.updateSearchQuery("")
                                        searchExpanded = false
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_clear_search)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                },
                actions = {
                    if (!searchExpanded) {
                        IconButton(onClick = { searchExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = stringResource(R.string.action_search)
                            )
                        }
                    }
                    IconButton(onClick = viewModel::openSettingsSheet) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.action_settings)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (state.isApplying) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            AnimatedVisibility(visible = !state.privilegeStatus.isReady) {
                PrivilegeWarningCard(
                    onOpenDiagnostics = viewModel::openDiagnostics,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // 4-category filter chips (User, System, Games, All)
            FilterRow(
                selectedFilter = state.selectedFilter,
                counts = state.filterCounts,
                onSelectFilter = viewModel::selectFilter
            )

            // Secondary row: Modified filter + native resolution pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FilterChip(
                    selected = state.onlyModified,
                    onClick = viewModel::toggleOnlyModified,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    },
                    label = {
                        Text(stringResource(R.string.filter_modified_count, state.modifiedCount))
                    }
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = stringResource(
                            R.string.screen_resolution_badge,
                            state.nativeWidth,
                            state.nativeHeight
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.filteredApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.empty_list_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.empty_list_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.filteredApps,
                        key = { it.packageName }
                    ) { app ->
                        AppRowCard(
                            app = app,
                            nativeWidth = state.nativeWidth,
                            nativeHeight = state.nativeHeight,
                            loadIcon = viewModel::loadIcon,
                            onClick = { viewModel.openScaleSheet(app) }
                        )
                    }
                }
            }
        }
    }

    state.selectedAppForSheet?.let { selectedApp ->
        ScalePickerBottomSheet(
            app = selectedApp,
            nativeWidth = state.nativeWidth,
            nativeHeight = state.nativeHeight,
            loadIcon = viewModel::loadIcon,
            onDismiss = viewModel::dismissScaleSheet,
            onApply = { percent -> viewModel.applyScale(selectedApp, percent) }
        )
    }

    state.launchPrompt?.let { prompt ->
        LaunchPromptDialog(
            prompt = prompt,
            nativeWidth = state.nativeWidth,
            nativeHeight = state.nativeHeight,
            onDismiss = viewModel::dismissLaunchPrompt,
            onLaunch = {
                viewModel.dismissLaunchPrompt()
                val launchIntent = context.packageManager
                    .getLaunchIntentForPackage(prompt.packageName)
                    ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                if (launchIntent != null) {
                    runCatching { context.startActivity(launchIntent) }
                        .onFailure {
                            viewModel.emitLaunchFailed(prompt.appLabel)
                        }
                } else {
                    viewModel.emitLaunchFailed(prompt.appLabel)
                }
            }
        )
    }

    if (state.showSettingsSheet) {
        SettingsBottomSheet(
            selectedLanguageTag = state.selectedLanguageTag,
            showNonLaunchable = state.showNonLaunchable,
            modifiedCount = state.modifiedCount,
            onDismiss = viewModel::dismissSettingsSheet,
            onOpenLanguagePicker = viewModel::openLanguageDialog,
            onToggleNonLaunchable = viewModel::toggleShowNonLaunchable,
            onReapplyAll = {
                viewModel.dismissSettingsSheet()
                viewModel.reapplyAllSaved()
            },
            onOpenDiagnostics = {
                viewModel.dismissSettingsSheet()
                viewModel.openDiagnostics()
            },
            onOpenResetAll = {
                viewModel.dismissSettingsSheet()
                viewModel.openResetAllDialog()
            }
        )
    }

    if (state.showLanguageDialog) {
        LanguagePickerDialog(
            selectedTag = state.selectedLanguageTag,
            onDismiss = viewModel::dismissLanguageDialog,
            onSelectLanguage = onLanguageSelected
        )
    }

    if (state.showDiagnosticsDialog) {
        DiagnosticsDialog(
            status = state.privilegeStatus,
            onDismiss = viewModel::dismissDiagnostics
        )
    }

    if (state.showResetAllDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissResetAllDialog,
            title = { Text(stringResource(R.string.reset_all_title)) },
            text = {
                Text(stringResource(R.string.reset_all_body, state.modifiedCount))
            },
            confirmButton = {
                Button(onClick = viewModel::confirmResetAll) {
                    Text(stringResource(R.string.btn_reset_all_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissResetAllDialog) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        )
    }
}

@Composable
private fun PrivilegeWarningCard(
    onOpenDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.priv_warning_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.priv_warning_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onOpenDiagnostics) {
                Text(
                    text = stringResource(R.string.priv_warning_action),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun FilterRow(
    selectedFilter: AppFilter,
    counts: Map<AppFilter, Int>,
    onSelectFilter: (AppFilter) -> Unit
) {
    val entries = listOf(
        Triple(AppFilter.USER, R.string.filter_user, Icons.Rounded.Person),
        Triple(AppFilter.SYSTEM, R.string.filter_system, Icons.Rounded.SettingsApplications),
        Triple(AppFilter.GAMES, R.string.filter_games, Icons.Rounded.SportsEsports),
        Triple(AppFilter.ALL, R.string.filter_all, Icons.Rounded.Apps)
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(entries, key = { it.first.name }) { (filter, labelRes, icon) ->
            val count = counts[filter] ?: 0
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                leadingIcon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize)
                    )
                },
                label = {
                    Text("${stringResource(labelRes)} ($count)")
                }
            )
        }
    }
}

@Composable
private fun AppRowCard(
    app: ManagedApp,
    nativeWidth: Int,
    nativeHeight: Int,
    loadIcon: suspend (String) -> Drawable?,
    onClick: () -> Unit
) {
    val isModified = app.scalePercent < 100
    val (targetW, targetH) = DownscaleChangeIds.scaledDimensions(
        nativeWidth,
        nativeHeight,
        app.scalePercent
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (isModified) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = app.packageName,
                loadIcon = loadIcon,
                modifier = Modifier.size(46.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (app.isGame || app.isSystem) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (app.isGame) {
                            SmallTagChip(
                                text = stringResource(R.string.badge_game),
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (app.isSystem) {
                            SmallTagChip(
                                text = stringResource(R.string.badge_system),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (isModified) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.scale_percent_format, app.scalePercent),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.resolution_dims_format, targetW, targetH),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.badge_native),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SmallTagChip(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScalePickerBottomSheet(
    app: ManagedApp,
    nativeWidth: Int,
    nativeHeight: Int,
    loadIcon: suspend (String) -> Drawable?,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val supportedScales = DownscaleChangeIds.SUPPORTED_SCALES_PERCENT
    val initialIndex = supportedScales.indexOf(
        DownscaleChangeIds.snapToSupportedPercent(app.scalePercent)
    ).coerceAtLeast(0)

    var selectedIndex by remember(app.packageName) { mutableIntStateOf(initialIndex) }
    val selectedPercent = supportedScales[selectedIndex]
    val (targetW, targetH) = DownscaleChangeIds.scaledDimensions(
        nativeWidth,
        nativeHeight,
        selectedPercent
    )
    val gpuReduction = DownscaleChangeIds.gpuPixelReductionPercent(selectedPercent)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconImage(
                    packageName = app.packageName,
                    loadIcon = loadIcon,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Resolution preview card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.sheet_scale_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.sheet_native_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    R.string.resolution_dims_format,
                                    nativeWidth,
                                    nativeHeight
                                ),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${stringResource(R.string.sheet_target_label)} ($selectedPercent%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(
                                    R.string.resolution_dims_format,
                                    targetW,
                                    targetH
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (selectedPercent >= 100) {
                            stringResource(R.string.sheet_native_mode_note)
                        } else {
                            stringResource(R.string.sheet_gpu_savings_format, gpuReduction)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Slider(
                value = selectedIndex.toFloat(),
                onValueChange = { raw ->
                    selectedIndex = raw.roundToInt().coerceIn(0, supportedScales.lastIndex)
                },
                valueRange = 0f..supportedScales.lastIndex.toFloat(),
                steps = (supportedScales.size - 2).coerceAtLeast(0)
            )
            Text(
                text = stringResource(R.string.sheet_slider_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.sheet_presets_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))

            val presets = listOf(50, 60, 70, 75, 80, 85, 90, 100)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                presets.forEach { preset ->
                    val idx = supportedScales.indexOf(preset)
                    if (idx >= 0) {
                        FilterChip(
                            selected = selectedPercent == preset,
                            onClick = { selectedIndex = idx },
                            label = {
                                Text(stringResource(R.string.scale_percent_format, preset))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onApply(100) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.btn_reset_native), maxLines = 1)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.btn_cancel), maxLines = 1)
                }
                Button(
                    onClick = { onApply(selectedPercent) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.btn_apply), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LaunchPromptDialog(
    prompt: LaunchPromptState,
    nativeWidth: Int,
    nativeHeight: Int,
    onDismiss: () -> Unit,
    onLaunch: () -> Unit
) {
    val isReset = prompt.scalePercent >= 100
    val (targetW, targetH) = DownscaleChangeIds.scaledDimensions(
        nativeWidth,
        nativeHeight,
        prompt.scalePercent
    )

    val title = if (isReset) {
        stringResource(R.string.launch_dialog_title_reset)
    } else {
        stringResource(R.string.launch_dialog_title_applied)
    }

    val body = when {
        !prompt.canLaunch -> stringResource(
            R.string.launch_dialog_body_no_launcher,
            prompt.appLabel,
            prompt.scalePercent
        )

        isReset -> stringResource(
            R.string.launch_dialog_body_reset,
            prompt.appLabel,
            targetW,
            targetH
        )

        else -> stringResource(
            R.string.launch_dialog_body_applied,
            prompt.appLabel,
            prompt.scalePercent,
            targetW,
            targetH
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            if (prompt.canLaunch) {
                Button(onClick = onLaunch) {
                    Text(stringResource(R.string.btn_open_app))
                }
            } else {
                Button(onClick = onDismiss) {
                    Text(stringResource(R.string.btn_ok))
                }
            }
        },
        dismissButton = {
            if (prompt.canLaunch) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.btn_later))
                }
            }
        }
    )
}

@Composable
private fun DiagnosticsDialog(
    status: PrivilegeStatus,
    onDismiss: () -> Unit
) {
    val permissions = listOf(
        PrivilegeChecker.PERM_OVERRIDE_COMPAT to status.canOverrideCompat,
        PrivilegeChecker.PERM_INTERACT_ACROSS_USERS to status.canInteractAcrossUsers,
        PrivilegeChecker.PERM_FORCE_STOP to status.canForceStop,
        PrivilegeChecker.PERM_READ_COMPAT to status.canReadCompat,
        PrivilegeChecker.PERM_LOG_COMPAT to status.canLogCompat,
        PrivilegeChecker.PERM_OVERRIDE_COMPAT_ALL to status.canOverrideCompatAll,
        PrivilegeChecker.PERM_MANAGE_GAME_MODE to status.canManageGameMode
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.diag_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (status.isReady) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (status.isReady) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.ErrorOutline
                            },
                            contentDescription = null,
                            tint = if (status.isReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (status.isReady) {
                                stringResource(R.string.diag_status_ready)
                            } else {
                                stringResource(R.string.diag_status_missing)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (status.isReady) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                }

                DiagnosticLine(
                    label = "OS",
                    value = stringResource(
                        R.string.diag_android_version,
                        status.androidRelease,
                        status.sdkInt
                    )
                )
                DiagnosticLine(
                    label = stringResource(R.string.diag_soc),
                    value = status.socInfo
                )
                DiagnosticLine(
                    label = stringResource(R.string.diag_priv_flag),
                    value = if (status.isPrivilegedApp) {
                        stringResource(R.string.diag_true)
                    } else {
                        stringResource(R.string.diag_false)
                    }
                )
                DiagnosticLine(
                    label = stringResource(R.string.diag_install_path),
                    value = status.installPath
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = stringResource(R.string.diag_permissions_header),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                permissions.forEach { (permName, granted) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = permName.substringAfterLast('.'),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (granted) {
                                stringResource(R.string.diag_yes)
                            } else {
                                stringResource(R.string.diag_no)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (granted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(stringResource(R.string.btn_ok))
            }
        }
    )
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    selectedLanguageTag: String,
    showNonLaunchable: Boolean,
    modifiedCount: Int,
    onDismiss: () -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onToggleNonLaunchable: () -> Unit,
    onReapplyAll: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onOpenResetAll: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentLanguageLabel = if (selectedLanguageTag.isBlank()) {
        stringResource(R.string.language_system_default)
    } else {
        LocaleHelper.findLanguage(selectedLanguageTag)?.nativeName
            ?: stringResource(R.string.language_system_default)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_language)) },
                supportingContent = { Text(currentLanguageLabel) },
                leadingContent = {
                    Icon(Icons.Rounded.Language, contentDescription = null)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clickable(onClick = onOpenLanguagePicker)
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.menu_show_non_launchable)) },
                supportingContent = { Text(stringResource(R.string.settings_non_launchable_subtitle)) },
                leadingContent = {
                    Icon(Icons.Rounded.Visibility, contentDescription = null)
                },
                trailingContent = {
                    Switch(
                        checked = showNonLaunchable,
                        onCheckedChange = { onToggleNonLaunchable() }
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clickable(onClick = onToggleNonLaunchable)
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.menu_reapply_all)) },
                leadingContent = {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clickable(onClick = onReapplyAll)
            )

            ListItem(
                headlineContent = { Text(stringResource(R.string.menu_diagnostics)) },
                leadingContent = {
                    Icon(Icons.Rounded.Build, contentDescription = null)
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.clickable(onClick = onOpenDiagnostics)
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            ListItem(
                headlineContent = {
                    Text(
                        text = stringResource(R.string.menu_reset_all),
                        color = if (modifiedCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                    )
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = if (modifiedCount > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        }
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = if (modifiedCount > 0) {
                    Modifier.clickable(onClick = onOpenResetAll)
                } else {
                    Modifier
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_about_format, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    selectedTag: String,
    onDismiss: () -> Unit,
    onSelectLanguage: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Language, contentDescription = null) },
        title = { Text(stringResource(R.string.settings_choose_language)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                LanguageOptionRow(
                    title = stringResource(R.string.language_system_default),
                    subtitle = null,
                    selected = selectedTag.isBlank(),
                    onClick = { onSelectLanguage("") }
                )
                LocaleHelper.SUPPORTED_LANGUAGES.forEach { lang ->
                    LanguageOptionRow(
                        title = lang.nativeName,
                        subtitle = lang.englishName,
                        selected = selectedTag.equals(lang.tag, ignoreCase = true),
                        onClick = { onSelectLanguage(lang.tag) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}

@Composable
private fun LanguageOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrBlank() && subtitle != title) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AppIconImage(
    packageName: String,
    loadIcon: suspend (String) -> Drawable?,
    modifier: Modifier = Modifier
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = loadIcon(packageName)?.toImageBitmap()
    }

    val loaded = iconBitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            modifier = modifier.clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

private fun Drawable.toImageBitmap(): ImageBitmap {
    if (this is BitmapDrawable && bitmap != null) {
        return bitmap.asImageBitmap()
    }
    val w = intrinsicWidth.takeIf { it > 0 } ?: 96
    val h = intrinsicHeight.takeIf { it > 0 } ?: 96
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bmp.asImageBitmap()
}
