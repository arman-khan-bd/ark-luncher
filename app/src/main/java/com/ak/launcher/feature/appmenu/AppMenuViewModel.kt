package com.ak.launcher.feature.appmenu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.system.AppLayoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppMenuUiState(
    val searchQuery: String = "",
    val selectedCategory: AppCategory = AppCategory.ALL,
    val isTileView: Boolean = true,
    val gridColumns: Int = 4,
    val cyanTintedIcons: Boolean = true,
    val hiddenUnlocked: Boolean = false,
    val authNotice: String? = null,
    val visibleApps: List<InstalledApp> = emptyList(),
    val recentApps: List<InstalledApp> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val pinnedPackages: Set<String> = emptySet(),
    val selectedAppForMenu: InstalledApp? = null,
    val shortcutsResult: ShortcutsLoadResult? = null,
)

@HiltViewModel
class AppMenuViewModel @Inject constructor(
    private val appLayoutRepository: AppLayoutRepository,
    private val preferencesManager: PreferencesManager,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow(AppCategory.ALL)
    private val hiddenUnlocked = MutableStateFlow(false)
    private val authNotice = MutableStateFlow<String?>(null)
    private val selectedAppForMenu = MutableStateFlow<InstalledApp?>(null)
    private val shortcutsResult = MutableStateFlow<ShortcutsLoadResult?>(null)

    private data class FilterState(
        val query: String,
        val category: AppCategory,
        val unlocked: Boolean,
        val notice: String?,
    )

    private val filterFlow = combine(
        searchQuery,
        selectedCategory,
        hiddenUnlocked,
        authNotice,
    ) { query, cat, unlocked, notice ->
        FilterState(query, cat, unlocked, notice)
    }

    private val menuSelectionFlow = combine(
        selectedAppForMenu,
        shortcutsResult,
    ) { app, shortcuts ->
        app to shortcuts
    }

    val uiState: StateFlow<AppMenuUiState> = combine(
        appLayoutRepository.installedApps,
        appLayoutRepository.hiddenPackagesFlow,
        appLayoutRepository.recentStatsFlow,
        appLayoutRepository.pinnedAppsFlow,
        combine(preferencesManager.preferencesFlow, filterFlow, menuSelectionFlow) { prefs, filter, menu ->
            Triple(prefs, filter, menu)
        },
    ) { allApps, hiddenList, recentStats, pinnedList, (prefs, filter, menu) ->
        val hiddenSet = hiddenList.toSet()
        val pinnedSet = pinnedList.map { it.packageName }.toSet()
        val appsByPkg = allApps.associateBy { it.packageName }

        val recentApps = recentStats
            .mapNotNull { stat -> appsByPkg[stat.packageName] }
            .filter { it.packageName !in hiddenSet }
            .take(8)

        val baseList = when {
            filter.category == AppCategory.HIDDEN -> {
                if (filter.unlocked) allApps.filter { it.packageName in hiddenSet } else emptyList()
            }
            filter.category == AppCategory.RECENT -> recentApps
            filter.category == AppCategory.ALL -> allApps.filter { it.packageName !in hiddenSet }
            else -> allApps.filter { it.packageName !in hiddenSet && it.category == filter.category }
        }

        val cleanQuery = filter.query.trim()
        val visibleApps = if (cleanQuery.isEmpty()) {
            baseList
        } else {
            baseList.filter {
                it.label.contains(cleanQuery, ignoreCase = true) ||
                    it.packageName.contains(cleanQuery, ignoreCase = true)
            }
        }

        AppMenuUiState(
            searchQuery = filter.query,
            selectedCategory = filter.category,
            isTileView = prefs.appMenuTileView,
            gridColumns = (prefs.gridColumns + 1).coerceIn(3, 5),
            cyanTintedIcons = prefs.appMenuCyanTintedIcons,
            hiddenUnlocked = filter.unlocked,
            authNotice = filter.notice,
            visibleApps = visibleApps,
            recentApps = recentApps,
            hiddenPackages = hiddenSet,
            pinnedPackages = pinnedSet,
            selectedAppForMenu = menu.first,
            shortcutsResult = menu.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppMenuUiState(),
    )

    fun refreshApps() {
        viewModelScope.launch { appLayoutRepository.reconcileWithInstalledApps() }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun selectCategory(category: AppCategory) {
        authNotice.value = null
        selectedCategory.value = category
    }

    fun unlockHiddenAppsSuccess() {
        hiddenUnlocked.value = true
        authNotice.value = null
        selectedCategory.value = AppCategory.HIDDEN
    }

    fun onHiddenAuthFailure(message: String) {
        authNotice.value = message
    }

    fun lockHiddenApps() {
        hiddenUnlocked.value = false
        if (selectedCategory.value == AppCategory.HIDDEN) {
            selectedCategory.value = AppCategory.ALL
        }
    }

    fun toggleViewMode() {
        viewModelScope.launch {
            preferencesManager.setAppMenuTileView(!uiState.value.isTileView)
        }
    }

    fun toggleCyanTintedIcons() {
        viewModelScope.launch {
            preferencesManager.setAppMenuCyanTintedIcons(!uiState.value.cyanTintedIcons)
        }
    }

    fun launchApp(app: InstalledApp) {
        appLayoutRepository.launchApp(app)
    }

    fun openAppMenu(app: InstalledApp) {
        selectedAppForMenu.value = app
        shortcutsResult.value = null
        viewModelScope.launch {
            shortcutsResult.value = appLayoutRepository.loadAppShortcuts(app.packageName)
        }
    }

    fun closeAppMenu() {
        selectedAppForMenu.value = null
        shortcutsResult.value = null
    }

    fun launchShortcut(shortcut: AppShortcutItem) {
        closeAppMenu()
        appLayoutRepository.launchShortcut(shortcut)
    }

    fun addToHome(app: InstalledApp) {
        closeAppMenu()
        viewModelScope.launch { appLayoutRepository.addAppToHome(app) }
    }

    fun togglePinFavorite(app: InstalledApp) {
        val isPinned = app.packageName in uiState.value.pinnedPackages
        closeAppMenu()
        viewModelScope.launch { appLayoutRepository.togglePinFavorite(app, isPinned) }
    }

    fun toggleHideApp(app: InstalledApp) {
        val isHidden = app.packageName in uiState.value.hiddenPackages
        closeAppMenu()
        viewModelScope.launch { appLayoutRepository.setAppHidden(app.packageName, !isHidden) }
    }

    fun openAppInfo(app: InstalledApp) {
        closeAppMenu()
        appLayoutRepository.openAppDetails(app)
    }

    fun uninstallApp(app: InstalledApp) {
        closeAppMenu()
        appLayoutRepository.requestUninstall(app.packageName)
    }

    fun indexForLetter(letter: String, apps: List<InstalledApp>): Int {
        if (letter.isEmpty() || apps.isEmpty()) return -1
        if (letter == "#") {
            return apps.indexOfFirst { app ->
                val first = app.label.firstOrNull() ?: return@indexOfFirst false
                !first.isLetter()
            }.coerceAtLeast(0)
        }
        val target = letter.first().uppercaseChar()
        return apps.indexOfFirst { app ->
            app.label.firstOrNull()?.uppercaseChar() == target
        }
    }

    fun availableLetters(apps: List<InstalledApp>): Set<String> {
        return apps.mapNotNull { app ->
            val ch = app.label.firstOrNull()?.uppercaseChar() ?: return@mapNotNull null
            if (ch in 'A'..'Z') ch.toString() else "#"
        }.toSet()
    }
}
