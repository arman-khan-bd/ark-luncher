package com.ak.launcher.feature.widgets

import android.app.Activity
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.entity.HomeWidgetEntity
import com.ak.launcher.core.database.entity.HomeWidgetKind
import com.ak.launcher.core.database.entity.QuickNoteEntity
import com.ak.launcher.core.system.DeviceTelemetry
import com.ak.launcher.core.system.DeviceTelemetryRepository
import com.ak.launcher.feature.widgets.data.AppUsageRepository
import com.ak.launcher.feature.widgets.data.AppUsageUiState
import com.ak.launcher.feature.widgets.data.AppWidgetHostManager
import com.ak.launcher.feature.widgets.data.CalendarRepository
import com.ak.launcher.feature.widgets.data.CalendarUiState
import com.ak.launcher.feature.widgets.data.MediaControlRepository
import com.ak.launcher.feature.widgets.data.MediaControlState
import com.ak.launcher.feature.widgets.data.WeatherRepository
import com.ak.launcher.feature.widgets.data.WeatherUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WidgetsScreenUiState(
    val widgets: List<HomeWidgetEntity> = emptyList(),
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val appUsage: AppUsageUiState = AppUsageUiState.AccessRequired(emptyList()),
    val weather: WeatherUiState = WeatherUiState.Unconfigured,
    val calendar: CalendarUiState = CalendarUiState.PermissionRequired,
    val media: MediaControlState = MediaControlState(),
    val quickNoteText: String = "",
    val editMode: Boolean = false,
    val showPicker: Boolean = false,
    val showCityDialog: Boolean = false,
    val showNoteEditor: Boolean = false,
)

@HiltViewModel
class WidgetsViewModel @Inject constructor(
    private val widgetDao: HomeWidgetDao,
    telemetryRepository: DeviceTelemetryRepository,
    private val weatherRepository: WeatherRepository,
    private val calendarRepository: CalendarRepository,
    private val mediaControlRepository: MediaControlRepository,
    private val appUsageRepository: AppUsageRepository,
    val appWidgetHostManager: AppWidgetHostManager,
) : ViewModel() {

    private val calendarState = MutableStateFlow<CalendarUiState>(CalendarUiState.PermissionRequired)
    private val appUsageState = MutableStateFlow<AppUsageUiState>(AppUsageUiState.AccessRequired(emptyList()))
    private val mediaRefreshTrigger = MutableStateFlow(0L)
    private val editMode = MutableStateFlow(false)
    private val showPicker = MutableStateFlow(false)
    private val showCityDialog = MutableStateFlow(false)
    private val showNoteEditor = MutableStateFlow(false)

    private var pendingBindAppWidgetId: Int? = null
    private var pendingBindProvider: AppWidgetProviderInfo? = null

    private val mediaPollerFlow = combine(
        flow {
            while (true) {
                emit(Unit)
                delay(2_500L)
            }
        },
        mediaRefreshTrigger,
    ) { _, _ ->
        mediaControlRepository.readState()
    }

    init {
        viewModelScope.launch {
            seedDefaultsIfEmpty()
            refreshWeather()
            refreshCalendar()
            refreshUsage()
        }
    }

    private data class FlagsBundle(
        val edit: Boolean,
        val picker: Boolean,
        val cityDialog: Boolean,
        val noteEditor: Boolean,
    )

    private val flagsFlow = combine(editMode, showPicker, showCityDialog, showNoteEditor) { e, p, c, n ->
        FlagsBundle(e, p, c, n)
    }

    private val liveFeedsFlow = combine(
        telemetryRepository.telemetryFlow,
        weatherRepository.state,
        calendarState,
        mediaPollerFlow,
        appUsageState,
    ) { telemetry, weather, calendar, media, usage ->
        Quint(telemetry, weather, calendar, media, usage)
    }

    val uiState: StateFlow<WidgetsScreenUiState> = combine(
        widgetDao.observeWidgets(),
        widgetDao.observeQuickNote(),
        liveFeedsFlow,
        flagsFlow,
    ) { widgets, note, feeds, flags ->
        WidgetsScreenUiState(
            widgets = widgets,
            telemetry = feeds.first,
            appUsage = feeds.fifth,
            weather = feeds.second,
            calendar = feeds.third,
            media = feeds.fourth,
            quickNoteText = note?.content.orEmpty(),
            editMode = flags.edit,
            showPicker = flags.picker,
            showCityDialog = flags.cityDialog,
            showNoteEditor = flags.noteEditor,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(1_000),
        initialValue = WidgetsScreenUiState(),
    )

    private data class Quint<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
    )

    private suspend fun seedDefaultsIfEmpty() {
        if (widgetDao.countWidgets() > 0) return
        val defaults = BuiltinWidgetType.entries.mapIndexed { idx, type ->
            HomeWidgetEntity(
                id = "builtin_${type.name}",
                kind = HomeWidgetKind.BUILTIN,
                builtinType = type.name,
                label = type.displayName,
                colSpan = type.defaultColSpan,
                heightDp = type.defaultHeightDp,
                sortOrder = idx,
            )
        }
        widgetDao.upsertWidgets(defaults)
    }

    fun toggleEditMode() {
        editMode.value = !editMode.value
    }

    fun setEditMode(enabled: Boolean) {
        editMode.value = enabled
    }

    fun openPicker() {
        showPicker.value = true
    }

    fun closePicker() {
        showPicker.value = false
    }

    fun openCityDialog() {
        showCityDialog.value = true
    }

    fun closeCityDialog() {
        showCityDialog.value = false
    }

    fun openNoteEditor() {
        showNoteEditor.value = true
    }

    fun closeNoteEditor() {
        showNoteEditor.value = false
    }

    fun saveQuickNote(text: String) {
        showNoteEditor.value = false
        viewModelScope.launch {
            widgetDao.saveQuickNote(QuickNoteEntity(id = 1, content = text, updatedAtEpochMs = System.currentTimeMillis()))
        }
    }

    fun refreshWeather() {
        viewModelScope.launch { weatherRepository.refreshWeather() }
    }

    fun setWeatherCity(city: String) {
        showCityDialog.value = false
        viewModelScope.launch { weatherRepository.setCityAndRefresh(city) }
    }

    fun refreshCalendar() {
        viewModelScope.launch {
            calendarState.value = calendarRepository.loadUpcomingEvents()
        }
    }

    fun refreshUsage() {
        viewModelScope.launch {
            appUsageState.value = appUsageRepository.loadTodayUsage()
        }
    }

    fun openUsageAccessSettings() {
        appUsageRepository.openUsageAccessSettings()
    }

    fun mediaPlayPause() {
        mediaControlRepository.playPause()
        mediaRefreshTrigger.value = System.nanoTime()
    }

    fun mediaNext() {
        mediaControlRepository.next()
        mediaRefreshTrigger.value = System.nanoTime()
    }

    fun mediaPrevious() {
        mediaControlRepository.previous()
        mediaRefreshTrigger.value = System.nanoTime()
    }

    fun addBuiltinWidget(type: BuiltinWidgetType) {
        showPicker.value = false
        viewModelScope.launch {
            val current = widgetDao.getWidgetsOnce()
            val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
            widgetDao.upsertWidget(
                HomeWidgetEntity(
                    id = "builtin_${type.name}_${UUID.randomUUID().toString().take(4)}",
                    kind = HomeWidgetKind.BUILTIN,
                    builtinType = type.name,
                    label = type.displayName,
                    colSpan = type.defaultColSpan,
                    heightDp = type.defaultHeightDp,
                    sortOrder = nextOrder,
                ),
            )
        }
    }

    fun beginAddAppWidget(
        info: AppWidgetProviderInfo,
        activity: Activity?,
        onNeedBindPermission: (Intent) -> Unit,
    ) {
        showPicker.value = false
        val widgetId = appWidgetHostManager.allocateAppWidgetId()
        if (appWidgetHostManager.tryBindWidget(widgetId, info)) {
            proceedToConfigureOrSave(widgetId, info, activity)
        } else {
            pendingBindAppWidgetId = widgetId
            pendingBindProvider = info
            onNeedBindPermission(appWidgetHostManager.createBindPermissionIntent(widgetId, info))
        }
    }

    fun onBindPermissionResult(granted: Boolean, activity: Activity?) {
        val widgetId = pendingBindAppWidgetId ?: return
        val info = pendingBindProvider ?: return
        pendingBindAppWidgetId = null
        pendingBindProvider = null

        if (!granted) {
            appWidgetHostManager.deleteAppWidgetId(widgetId)
            return
        }
        proceedToConfigureOrSave(widgetId, info, activity)
    }

    private fun proceedToConfigureOrSave(
        widgetId: Int,
        info: AppWidgetProviderInfo,
        activity: Activity?,
    ) {
        if (appWidgetHostManager.needsConfiguration(info) && activity != null) {
            appWidgetHostManager.launchConfigureActivity(activity, widgetId) { configuredOk ->
                if (configuredOk) {
                    saveAppWidgetEntity(widgetId, info)
                } else {
                    appWidgetHostManager.deleteAppWidgetId(widgetId)
                }
            }
        } else {
            saveAppWidgetEntity(widgetId, info)
        }
    }

    private fun saveAppWidgetEntity(widgetId: Int, info: AppWidgetProviderInfo) {
        val label = appWidgetHostManager.getProviderLabel(info)
        viewModelScope.launch {
            val current = widgetDao.getWidgetsOnce()
            val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
            widgetDao.upsertWidget(
                HomeWidgetEntity(
                    id = "appwidget_$widgetId",
                    kind = HomeWidgetKind.APP_WIDGET,
                    appWidgetId = widgetId,
                    providerPackage = info.provider.packageName,
                    providerClass = info.provider.className,
                    label = label,
                    colSpan = 2,
                    heightDp = 172,
                    sortOrder = nextOrder,
                ),
            )
        }
    }

    fun moveWidget(widgetId: String, delta: Int) {
        viewModelScope.launch {
            val list = widgetDao.getWidgetsOnce().toMutableList()
            val idx = list.indexOfFirst { it.id == widgetId }
            if (idx == -1) return@launch
            val targetIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (idx == targetIdx) return@launch
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            val reindexed = list.mapIndexed { order, entity -> entity.copy(sortOrder = order) }
            widgetDao.upsertWidgets(reindexed)
        }
    }

    fun toggleWidgetColSpan(widgetId: String) {
        viewModelScope.launch {
            val widget = widgetDao.getWidgetsOnce().firstOrNull { it.id == widgetId } ?: return@launch
            val nextSpan = if (widget.colSpan >= 2) 1 else 2
            widgetDao.upsertWidget(widget.copy(colSpan = nextSpan))
        }
    }

    fun cycleWidgetHeight(widgetId: String) {
        viewModelScope.launch {
            val widget = widgetDao.getWidgetsOnce().firstOrNull { it.id == widgetId } ?: return@launch
            val nextHeight = when {
                widget.heightDp < 150 -> 172
                widget.heightDp < 210 -> 236
                else -> 118
            }
            widgetDao.upsertWidget(widget.copy(heightDp = nextHeight))
        }
    }

    fun removeWidget(widget: HomeWidgetEntity) {
        viewModelScope.launch {
            if (widget.kind == HomeWidgetKind.APP_WIDGET && widget.appWidgetId != null) {
                appWidgetHostManager.deleteAppWidgetId(widget.appWidgetId)
            }
            widgetDao.deleteWidget(widget.id)
        }
    }
}
