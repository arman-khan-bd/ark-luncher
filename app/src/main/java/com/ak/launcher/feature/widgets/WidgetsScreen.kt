package com.ak.launcher.feature.widgets

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar

@Composable
fun WidgetsScreen(
    onBack: () -> Unit,
    viewModel: WidgetsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()

    // Pause animations when off-screen, backgrounded, or covered by modal sheets
    val animationsActive = lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        !uiState.showPicker &&
        !uiState.showCityDialog &&
        !uiState.showNoteEditor

    val bindWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.onBindPermissionResult(result.resultCode == Activity.RESULT_OK, activity)
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.refreshCalendar()
    }

    val weatherLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) viewModel.refreshWeather()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.appWidgetHostManager.startListening()
                Lifecycle.Event.ON_RESUME -> viewModel.refreshUsage()
                Lifecycle.Event.ON_STOP -> viewModel.appWidgetHostManager.stopListening()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.appWidgetHostManager.startListening()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.appWidgetHostManager.stopListening()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "AK // TELEMETRY WIDGETS",
                statusTag = if (uiState.editMode) "EDITING" else "${uiState.widgets.size} ACTIVE",
                active = uiState.editMode,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onBack,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AkCommandRow(
                    command = "Add Widget",
                    metaTag = "PICKER",
                    leadingIcon = Icons.Outlined.Add,
                    active = true,
                    modifier = Modifier.weight(1f),
                    onClick = viewModel::openPicker,
                )
                AkCommandRow(
                    command = if (uiState.editMode) "Done" else "Move / Resize",
                    metaTag = if (uiState.editMode) "SAVE" else "EDIT",
                    leadingIcon = Icons.Outlined.Edit,
                    active = uiState.editMode,
                    modifier = Modifier.weight(1f),
                    onClick = viewModel::toggleEditMode,
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = uiState.widgets,
                    key = { it.id },
                    span = { GridItemSpan(it.colSpan.coerceIn(1, 2)) },
                ) { widget ->
                    ResizableWidgetCard(
                        widget = widget,
                        telemetry = uiState.telemetry,
                        appUsage = uiState.appUsage,
                        weather = uiState.weather,
                        calendar = uiState.calendar,
                        media = uiState.media,
                        quickNoteText = uiState.quickNoteText,
                        animationsActive = animationsActive,
                        editMode = uiState.editMode,
                        appWidgetHostManager = viewModel.appWidgetHostManager,
                        onLongPress = { viewModel.setEditMode(!uiState.editMode) },
                        onMoveUp = { viewModel.moveWidget(widget.id, -1) },
                        onMoveDown = { viewModel.moveWidget(widget.id, +1) },
                        onToggleColSpan = { viewModel.toggleWidgetColSpan(widget.id) },
                        onCycleHeight = { viewModel.cycleWidgetHeight(widget.id) },
                        onRemove = { viewModel.removeWidget(widget) },
                        onOpenUsageSettings = viewModel::openUsageAccessSettings,
                        onRefreshWeather = viewModel::refreshWeather,
                        onRequestLocationForWeather = {
                            weatherLocationLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                ),
                            )
                        },
                        onOpenCityPicker = viewModel::openCityDialog,
                        onRequestCalendarPermission = {
                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        onMediaPlayPause = viewModel::mediaPlayPause,
                        onMediaPrev = viewModel::mediaPrevious,
                        onMediaNext = viewModel::mediaNext,
                        onOpenMediaListenerSettings = {
                            runCatching {
                                val action = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP_MR1) {
                                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
                                } else {
                                    "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"
                                }
                                context.startActivity(
                                    Intent(action).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            }
                        },
                        onEditQuickNote = viewModel::openNoteEditor,
                    )
                }
            }
        }

        // Built-in & AppWidgetHost Picker Modal
        if (uiState.showPicker) {
            WidgetPickerModal(
                appWidgetHostManager = viewModel.appWidgetHostManager,
                onDismiss = viewModel::closePicker,
                onPickBuiltin = viewModel::addBuiltinWidget,
                onPickAppWidget = { info ->
                    viewModel.beginAddAppWidget(
                        info = info,
                        activity = activity,
                        onNeedBindPermission = { bindIntent ->
                            bindWidgetLauncher.launch(bindIntent)
                        },
                    )
                },
            )
        }

        // Open-Meteo City Entry Modal
        if (uiState.showCityDialog) {
            TextInputModal(
                title = "OPEN-METEO // SET CITY",
                initialValue = "",
                placeholder = "CITY NAME (E.G. TOKYO, LONDON)",
                confirmLabel = "FETCH",
                onDismiss = viewModel::closeCityDialog,
                onConfirm = viewModel::setWeatherCity,
            )
        }

        // Local Quick Note Editor Modal
        if (uiState.showNoteEditor) {
            TextInputModal(
                title = "QUICK NOTES // LOCAL",
                initialValue = uiState.quickNoteText,
                placeholder = "WRITE LOCAL NOTE...",
                confirmLabel = "SAVE",
                onDismiss = viewModel::closeNoteEditor,
                onConfirm = viewModel::saveQuickNote,
            )
        }
    }
}

@Composable
private fun WidgetPickerModal(
    appWidgetHostManager: com.ak.launcher.feature.widgets.data.AppWidgetHostManager,
    onDismiss: () -> Unit,
    onPickBuiltin: (BuiltinWidgetType) -> Unit,
    onPickAppWidget: (android.appwidget.AppWidgetProviderInfo) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var filter by remember { mutableStateOf("") }
    val providers = remember { appWidgetHostManager.getInstalledProviders() }
    val filteredProviders = remember(filter, providers) {
        if (filter.isBlank()) providers
        else providers.filter {
            appWidgetHostManager.getProviderLabel(it).contains(filter.trim(), ignoreCase = true) ||
                it.provider.packageName.contains(filter.trim(), ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "WIDGET PICKER",
                statusTag = "${BuiltinWidgetType.entries.size + filteredProviders.size}",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AkSearchBox(
                        query = filter,
                        onQueryChange = { filter = it },
                        placeholder = "SEARCH BUILT-IN OR APP WIDGETS",
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            Text(
                                text = "AK BUILT-IN WIDGETS",
                                style = styles.consoleCaption,
                                color = AkColors.Cyan,
                            )
                        }
                        val builtins = BuiltinWidgetType.entries.filter {
                            filter.isBlank() || it.displayName.contains(filter.trim(), ignoreCase = true)
                        }
                        items(builtins, key = { "b_${it.name}" }) { type ->
                            AkCommandRow(
                                command = type.displayName,
                                metaTag = "${type.defaultColSpan}C",
                                leadingIcon = Icons.Outlined.Widgets,
                                onClick = { onPickBuiltin(type) },
                            )
                        }

                        item {
                            Text(
                                text = "INSTALLED APP WIDGETS",
                                style = styles.consoleCaption,
                                color = AkColors.SoftCyan,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(filteredProviders, key = { it.provider.flattenToString() }) { info ->
                            val label = appWidgetHostManager.getProviderLabel(info)
                            AkCommandRow(
                                command = label,
                                metaTag = if (info.configure != null) "SETUP" else "APP",
                                leadingIcon = Icons.Outlined.Widgets,
                                onClick = { onPickAppWidget(info) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TextInputModal(
    title: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = title,
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AkSearchBox(
                        query = text,
                        onQueryChange = { text = it },
                        placeholder = placeholder,
                    )
                    AkCommandRow(
                        command = confirmLabel,
                        active = true,
                        onClick = { onConfirm(text) },
                    )
                }
            }
        }
    }
}
