package com.ak.launcher.core.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.ak.launcher.core.database.dao.AppLaunchStatDao
import com.ak.launcher.core.database.dao.HiddenAppDao
import com.ak.launcher.core.database.dao.HomeLayoutDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import com.ak.launcher.core.database.entity.AppLaunchStatEntity
import com.ak.launcher.core.database.entity.HiddenAppEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.feature.appmenu.AppCategory
import com.ak.launcher.feature.appmenu.AppShortcutItem
import com.ak.launcher.feature.appmenu.IconPackRepository
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.appmenu.ShortcutsLoadResult
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Maintains the real installed app list via [LauncherApps], caches icons, loads shortcuts,
 * tracks on-device launch recents, and keeps Room's layout synchronized across installs,
 * uninstalls, updates, and device restarts.
 */
@Singleton
class AppLayoutRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val homeLayoutDao: HomeLayoutDao,
    private val pinnedAppDao: PinnedAppDao,
    private val hiddenAppDao: HiddenAppDao,
    private val appLaunchStatDao: AppLaunchStatDao,
    private val iconPackRepository: IconPackRepository,
    private val preferencesManager: PreferencesManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val iconCache = LruCache<String, ImageBitmap>(120)
    private val reconcileMutex = Mutex()

    @Volatile
    private var activeIconPackPkg: String? = null

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    val tilesFlow: Flow<List<HomeTileEntity>> = homeLayoutDao.observeAllTiles()
    val foldersFlow: Flow<List<HomeFolderEntity>> = homeLayoutDao.observeAllFolders()
    val hiddenPackagesFlow: Flow<List<String>> = hiddenAppDao.observeHiddenPackages()
    val recentStatsFlow: Flow<List<AppLaunchStatEntity>> = appLaunchStatDao.observeRecentApps(limit = 16)
    val pinnedAppsFlow: Flow<List<PinnedAppEntity>> = pinnedAppDao.observePinnedApps()

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            scope.launch { handlePackageRemoved(packageName) }
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            scope.launch { handlePackageAddedOrChanged(packageName) }
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            scope.launch { handlePackageAddedOrChanged(packageName) }
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            scope.launch { reconcileWithInstalledApps() }
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            scope.launch { reconcileWithInstalledApps() }
        }
    }

    init {
        runCatching {
            launcherApps?.registerCallback(launcherCallback, Handler(Looper.getMainLooper()))
        }
        scope.launch {
            seedDefaultLayoutIfEmpty()
            reconcileWithInstalledApps()
        }
        scope.launch {
            var first = true
            preferencesManager.preferencesFlow
                .map { it.selectedIconPackPackage }
                .distinctUntilChanged()
                .collect { packPkg ->
                    activeIconPackPkg = packPkg
                    iconCache.evictAll()
                    if (first) {
                        first = false
                    } else {
                        _installedApps.value = queryLaunchableApps()
                    }
                }
        }
    }

    suspend fun reconcileWithInstalledApps() = reconcileMutex.withLock {
        val currentApps = queryLaunchableApps()
        _installedApps.value = currentApps
        val installedByPkg = currentApps.associateBy { it.packageName }

        val tiles = homeLayoutDao.getAllTilesOnce()
        if (tiles.isEmpty()) {
            seedDefaultLayoutIfEmpty(currentApps)
            context.getSharedPreferences("ak_migrations", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("v105_open_call_seeded", true)
                .apply()
            return@withLock
        }

        ensureV105CommandTilesOnce(tiles)

        tiles.forEach { tile ->
            if (tile.kind == HomeTileKind.APP && tile.packageName != null) {
                val installed = installedByPkg[tile.packageName]
                if (installed == null) {
                    homeLayoutDao.deleteTile(tile.id)
                    pinnedAppDao.remove(tile.packageName)
                    hiddenAppDao.unhide(tile.packageName)
                    appLaunchStatDao.delete(tile.packageName)
                } else if (installed.label != tile.label) {
                    homeLayoutDao.updateAppLabel(tile.packageName, installed.label)
                }
            }
        }
    }

    private suspend fun handlePackageRemoved(packageName: String) {
        iconCache.remove(packageName)
        homeLayoutDao.deleteTilesForPackage(packageName)
        pinnedAppDao.remove(packageName)
        hiddenAppDao.unhide(packageName)
        appLaunchStatDao.delete(packageName)
        _installedApps.value = queryLaunchableApps()
    }

    private suspend fun handlePackageAddedOrChanged(packageName: String) {
        iconCache.remove(packageName)
        val apps = queryLaunchableApps()
        _installedApps.value = apps
        val match = apps.firstOrNull { it.packageName == packageName } ?: return

        val existing = homeLayoutDao.getAllTilesOnce()
        val alreadyOnHome = existing.any { it.kind == HomeTileKind.APP && it.packageName == packageName }
        if (!alreadyOnHome) {
            val page1Items = existing.filter { !it.isDock && it.folderId == null && it.pageIndex == 1 }
            val nextOrder = (page1Items.maxOfOrNull { it.positionOrder } ?: -1) + 1
            homeLayoutDao.upsertTile(
                HomeTileEntity(
                    id = "app_$packageName",
                    kind = HomeTileKind.APP,
                    label = match.label,
                    packageName = packageName,
                    pageIndex = 1,
                    positionOrder = nextOrder,
                ),
            )
        } else {
            homeLayoutDao.updateAppLabel(packageName, match.label)
        }
    }

    private suspend fun ensureV105CommandTilesOnce(existingTiles: List<HomeTileEntity>) {
        val prefs = context.getSharedPreferences("ak_migrations", Context.MODE_PRIVATE)
        if (prefs.getBoolean("v105_open_call_seeded", false)) return
        val existingIds = existingTiles.map { it.id }.toSet()
        val page0Max = existingTiles
            .filter { !it.isDock && it.folderId == null && it.pageIndex == 0 }
            .maxOfOrNull { it.positionOrder }
            ?: -1
        var nextOrder = page0Max + 1
        val additions = buildList {
            if ("cmd_open" !in existingIds) {
                add(
                    HomeTileEntity(
                        id = "cmd_open",
                        kind = HomeTileKind.COMMAND,
                        label = "open",
                        commandId = "open",
                        pageIndex = 0,
                        positionOrder = nextOrder++,
                    ),
                )
            }
            if ("cmd_call" !in existingIds) {
                add(
                    HomeTileEntity(
                        id = "cmd_call",
                        kind = HomeTileKind.COMMAND,
                        label = "call",
                        commandId = "call",
                        pageIndex = 0,
                        positionOrder = nextOrder,
                    ),
                )
            }
        }
        if (additions.isNotEmpty()) {
            homeLayoutDao.upsertTiles(additions)
        }
        prefs.edit().putBoolean("v105_open_call_seeded", true).apply()
    }

    private suspend fun seedDefaultLayoutIfEmpty(preloadedApps: List<InstalledApp>? = null) {
        if (homeLayoutDao.countTiles() > 0) return
        val apps = preloadedApps ?: queryLaunchableApps()

        val defaultCommands = listOf(
            "apps" to "apps",
            "open" to "open",
            "call" to "call",
            "settings" to "settings",
            "wifi" to "wi-fi",
            "bluetooth" to "bluetooth",
            "torch" to "torch",
            "lock_apps" to "lock apps",
            "clear" to "clear",
            "locate me" to "locate me",
            "power" to "power",
        ).mapIndexed { idx, (cmdId, label) ->
            HomeTileEntity(
                id = "cmd_$cmdId",
                kind = HomeTileKind.COMMAND,
                label = label,
                commandId = cmdId,
                pageIndex = 0,
                positionOrder = idx,
            )
        }

        val page1Apps = apps.take(9).mapIndexed { idx, app ->
            HomeTileEntity(
                id = "app_${app.packageName}",
                kind = HomeTileKind.APP,
                label = app.label,
                packageName = app.packageName,
                pageIndex = 1,
                positionOrder = idx,
            )
        }

        val dockItems = listOf(
            HomeTileEntity(
                id = "dock_cmd_apps",
                kind = HomeTileKind.COMMAND,
                label = "apps",
                commandId = "apps",
                isDock = true,
                pageIndex = -1,
                positionOrder = 0,
            ),
            HomeTileEntity(
                id = "dock_cmd_wifi",
                kind = HomeTileKind.COMMAND,
                label = "wi-fi",
                commandId = "wifi",
                isDock = true,
                pageIndex = -1,
                positionOrder = 1,
            ),
            HomeTileEntity(
                id = "dock_cmd_torch",
                kind = HomeTileKind.COMMAND,
                label = "torch",
                commandId = "torch",
                isDock = true,
                pageIndex = -1,
                positionOrder = 2,
            ),
            HomeTileEntity(
                id = "dock_cmd_settings",
                kind = HomeTileKind.COMMAND,
                label = "sys",
                commandId = "settings",
                isDock = true,
                pageIndex = -1,
                positionOrder = 3,
            ),
        )

        homeLayoutDao.upsertTiles(defaultCommands + page1Apps + dockItems)
    }

    private suspend fun queryLaunchableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val la = launcherApps ?: return@withContext emptyList()
        val user = Process.myUserHandle()
        la.getActivityList(null, user)
            .asSequence()
            .filter { it.componentName.packageName != context.packageName }
            .map { info ->
                val pkg = info.componentName.packageName
                val cls = info.componentName.className
                val cachedIcon = iconCache.get(pkg) ?: run {
                    val packIcon = activeIconPackPkg?.let { pack ->
                        iconPackRepository.loadIconFromPack(pack, pkg, cls)
                    }
                    val loaded = packIcon ?: runCatching {
                        info.getBadgedIcon(0).toBitmap(width = 96, height = 96).asImageBitmap()
                    }.getOrNull()
                    if (loaded != null) iconCache.put(pkg, loaded)
                    loaded
                }
                InstalledApp(
                    packageName = pkg,
                    label = info.label.toString().trim(),
                    activityName = cls,
                    category = AppCategory.fromApplicationInfo(info.applicationInfo),
                    icon = cachedIcon,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.US) }
            .toList()
    }

    fun launchApp(app: InstalledApp): Boolean {
        val la = launcherApps
        val component = ComponentName(app.packageName, app.activityName)
        val launched = if (la != null) {
            runCatching {
                la.startMainActivity(component, Process.myUserHandle(), null, null)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        val finalResult = if (launched) {
            true
        } else {
            val fallback = context.packageManager.getLaunchIntentForPackage(app.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            fallback != null && runCatching { context.startActivity(fallback); true }.getOrDefault(false)
        }
        if (finalResult) {
            scope.launch { recordAppLaunch(app.packageName) }
        }
        return finalResult
    }

    suspend fun recordAppLaunch(packageName: String) {
        val existing = appLaunchStatDao.getStat(packageName)
        appLaunchStatDao.upsert(
            AppLaunchStatEntity(
                packageName = packageName,
                lastLaunchedEpochMs = System.currentTimeMillis(),
                launchCount = (existing?.launchCount ?: 0) + 1,
            ),
        )
    }

    suspend fun loadAppShortcuts(packageName: String): ShortcutsLoadResult = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
            return@withContext ShortcutsLoadResult.UnsupportedApiLevel
        }
        val la = launcherApps ?: return@withContext ShortcutsLoadResult.RequiresDefaultHome
        ShortcutsApi25.load(la, packageName)
    }

    fun launchShortcut(item: AppShortcutItem): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return false
        val la = launcherApps ?: return false
        val ok = ShortcutsApi25.launch(la, item)
        if (ok) {
            scope.launch { recordAppLaunch(item.packageName) }
        }
        return ok
    }

    @RequiresApi(Build.VERSION_CODES.N_MR1)
    private object ShortcutsApi25 {
        fun load(la: LauncherApps, packageName: String): ShortcutsLoadResult {
            if (!la.hasShortcutHostPermission()) {
                return ShortcutsLoadResult.RequiresDefaultHome
            }
            val query = LauncherApps.ShortcutQuery()
                .setPackage(packageName)
                .setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
            val shortcuts = runCatching {
                la.getShortcuts(query, Process.myUserHandle()).orEmpty()
            }.getOrDefault(emptyList())

            return ShortcutsLoadResult.Loaded(
                shortcuts.map { info ->
                    AppShortcutItem(
                        id = info.id,
                        packageName = packageName,
                        label = (info.shortLabel ?: info.longLabel ?: info.id).toString(),
                        platformShortcut = info,
                    )
                },
            )
        }

        fun launch(la: LauncherApps, item: AppShortcutItem): Boolean {
            val info = item.platformShortcut as? ShortcutInfo ?: return false
            return runCatching {
                la.startShortcut(info, null, null)
                true
            }.getOrDefault(false)
        }
    }

    fun openAppDetails(app: InstalledApp): Boolean {
        val la = launcherApps
        if (la != null) {
            val started = runCatching {
                la.startAppDetailsActivity(
                    ComponentName(app.packageName, app.activityName),
                    Process.myUserHandle(),
                    null,
                    null,
                )
                true
            }.getOrDefault(false)
            if (started) return true
        }
        val intent = Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", app.packageName, null),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    fun requestUninstall(packageName: String): Boolean {
        val intent = Intent(
            Intent.ACTION_DELETE,
            Uri.fromParts("package", packageName, null),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return runCatching { context.startActivity(intent); true }.getOrDefault(false)
    }

    suspend fun addAppToHome(app: InstalledApp, targetPage: Int = 1) {
        val all = homeLayoutDao.getAllTilesOnce()
        val existing = all.firstOrNull { it.kind == HomeTileKind.APP && it.packageName == app.packageName }
        if (existing != null) return
        val nextOrder = all.filter { !it.isDock && it.folderId == null && it.pageIndex == targetPage }
            .maxOfOrNull { it.positionOrder }?.plus(1) ?: 0
        homeLayoutDao.upsertTile(
            HomeTileEntity(
                id = "app_${app.packageName}",
                kind = HomeTileKind.APP,
                label = app.label,
                packageName = app.packageName,
                pageIndex = targetPage,
                positionOrder = nextOrder,
            ),
        )
    }

    suspend fun togglePinFavorite(app: InstalledApp, currentlyPinned: Boolean) {
        if (currentlyPinned) {
            pinnedAppDao.remove(app.packageName)
        } else {
            pinnedAppDao.upsert(
                PinnedAppEntity(
                    packageName = app.packageName,
                    label = app.label,
                    sortOrder = 0,
                    pinnedAtEpochMs = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun setAppHidden(packageName: String, hidden: Boolean) {
        if (hidden) {
            hiddenAppDao.hide(HiddenAppEntity(packageName, System.currentTimeMillis()))
        } else {
            hiddenAppDao.unhide(packageName)
        }
    }

    suspend fun swapOrReorderTiles(sourceId: String, targetId: String) {
        if (sourceId == targetId) return
        val all = homeLayoutDao.getAllTilesOnce()
        val src = all.firstOrNull { it.id == sourceId } ?: return
        val dst = all.firstOrNull { it.id == targetId } ?: return

        homeLayoutDao.upsertTiles(
            listOf(
                src.copy(
                    isDock = dst.isDock,
                    pageIndex = dst.pageIndex,
                    positionOrder = dst.positionOrder,
                    folderId = dst.folderId,
                ),
                dst.copy(
                    isDock = src.isDock,
                    pageIndex = src.pageIndex,
                    positionOrder = src.positionOrder,
                    folderId = src.folderId,
                ),
            ),
        )
    }

    suspend fun moveTileToPage(tileId: String, targetPage: Int) {
        val all = homeLayoutDao.getAllTilesOnce()
        val tile = all.firstOrNull { it.id == tileId } ?: return
        val nextOrder = all.filter { !it.isDock && it.folderId == null && it.pageIndex == targetPage }
            .maxOfOrNull { it.positionOrder }?.plus(1) ?: 0
        homeLayoutDao.upsertTile(
            tile.copy(
                isDock = false,
                folderId = null,
                pageIndex = targetPage,
                positionOrder = nextOrder,
            ),
        )
    }

    suspend fun moveTileToDock(tileId: String) {
        val all = homeLayoutDao.getAllTilesOnce()
        val tile = all.firstOrNull { it.id == tileId } ?: return
        val dockCount = all.count { it.isDock }
        if (dockCount >= 5 && !tile.isDock) return
        val nextOrder = all.filter { it.isDock }.maxOfOrNull { it.positionOrder }?.plus(1) ?: 0
        homeLayoutDao.upsertTile(
            tile.copy(
                isDock = true,
                folderId = null,
                pageIndex = -1,
                positionOrder = nextOrder,
            ),
        )
    }

    suspend fun groupTilesIntoFolder(sourceId: String, targetId: String, title: String = "DIR // 01") {
        if (sourceId == targetId) return
        val all = homeLayoutDao.getAllTilesOnce()
        val src = all.firstOrNull { it.id == sourceId } ?: return
        val dst = all.firstOrNull { it.id == targetId } ?: return

        if (dst.kind == HomeTileKind.FOLDER && dst.folderId != null) {
            val children = all.filter { it.folderId == dst.folderId }
            homeLayoutDao.upsertTile(
                src.copy(
                    isDock = false,
                    pageIndex = dst.pageIndex,
                    folderId = dst.folderId,
                    positionOrder = children.size,
                ),
            )
            return
        }

        if (src.kind == HomeTileKind.FOLDER || dst.kind == HomeTileKind.FOLDER) return

        val folderId = "fld_${UUID.randomUUID().toString().take(8)}"
        val folderEntity = HomeFolderEntity(
            folderId = folderId,
            title = title,
            pageIndex = dst.pageIndex,
            positionOrder = dst.positionOrder,
            isDock = dst.isDock,
        )
        val folderTile = HomeTileEntity(
            id = "folder_$folderId",
            kind = HomeTileKind.FOLDER,
            label = title,
            folderId = folderId,
            isDock = dst.isDock,
            pageIndex = dst.pageIndex,
            positionOrder = dst.positionOrder,
        )
        homeLayoutDao.upsertFolder(folderEntity)
        homeLayoutDao.upsertTiles(
            listOf(
                folderTile,
                dst.copy(isDock = false, folderId = folderId, pageIndex = dst.pageIndex, positionOrder = 0),
                src.copy(isDock = false, folderId = folderId, pageIndex = dst.pageIndex, positionOrder = 1),
            ),
        )
    }

    suspend fun createFolderWithTile(tileId: String, title: String = "NEW DIR") {
        val all = homeLayoutDao.getAllTilesOnce()
        val tile = all.firstOrNull { it.id == tileId } ?: return
        if (tile.kind == HomeTileKind.FOLDER) return

        val folderId = "fld_${UUID.randomUUID().toString().take(8)}"
        val folderEntity = HomeFolderEntity(
            folderId = folderId,
            title = title,
            pageIndex = tile.pageIndex,
            positionOrder = tile.positionOrder,
            isDock = tile.isDock,
        )
        val folderTile = HomeTileEntity(
            id = "folder_$folderId",
            kind = HomeTileKind.FOLDER,
            label = title,
            folderId = folderId,
            isDock = tile.isDock,
            pageIndex = tile.pageIndex,
            positionOrder = tile.positionOrder,
        )
        homeLayoutDao.upsertFolder(folderEntity)
        homeLayoutDao.upsertTiles(
            listOf(
                folderTile,
                tile.copy(isDock = false, folderId = folderId, positionOrder = 0),
            ),
        )
    }

    suspend fun moveTileOutOfFolder(tileId: String) {
        val all = homeLayoutDao.getAllTilesOnce()
        val tile = all.firstOrNull { it.id == tileId } ?: return
        val folderId = tile.folderId ?: return
        val folderTile = all.firstOrNull { it.kind == HomeTileKind.FOLDER && it.folderId == folderId }
        val targetPage = (folderTile?.pageIndex ?: 0).coerceAtLeast(0)
        val nextOrder = all.filter { !it.isDock && it.folderId == null && it.pageIndex == targetPage }
            .maxOfOrNull { it.positionOrder }?.plus(1) ?: 0
        homeLayoutDao.upsertTile(
            tile.copy(
                folderId = null,
                isDock = false,
                pageIndex = targetPage,
                positionOrder = nextOrder,
            ),
        )
    }

    suspend fun renameFolder(folderId: String, newTitle: String) {
        val clean = newTitle.trim().ifEmpty { return }
        val existing = homeLayoutDao.getFolder(folderId) ?: return
        homeLayoutDao.upsertFolder(existing.copy(title = clean))
        val all = homeLayoutDao.getAllTilesOnce()
        val folderTile = all.firstOrNull { it.kind == HomeTileKind.FOLDER && it.folderId == folderId }
        if (folderTile != null) {
            homeLayoutDao.upsertTile(folderTile.copy(label = clean))
        }
    }

    suspend fun deleteFolderAndRestoreChildren(folderId: String) {
        val all = homeLayoutDao.getAllTilesOnce()
        val folderTile = all.firstOrNull { it.kind == HomeTileKind.FOLDER && it.folderId == folderId }
        val targetPage = (folderTile?.pageIndex ?: 0).coerceAtLeast(0)
        var order = all.filter { !it.isDock && it.folderId == null && it.pageIndex == targetPage }
            .maxOfOrNull { it.positionOrder }?.plus(1) ?: 0

        val children = all.filter { it.folderId == folderId && it.kind != HomeTileKind.FOLDER }
        val updatedChildren = children.map { child ->
            child.copy(folderId = null, isDock = false, pageIndex = targetPage, positionOrder = order++)
        }
        homeLayoutDao.upsertTiles(updatedChildren)
        if (folderTile != null) homeLayoutDao.deleteTile(folderTile.id)
        homeLayoutDao.deleteFolder(folderId)
    }

    suspend fun toggleTileLock(tileId: String) {
        val tile = homeLayoutDao.getAllTilesOnce().firstOrNull { it.id == tileId } ?: return
        homeLayoutDao.upsertTile(tile.copy(isLocked = !tile.isLocked))
    }

    suspend fun removeTile(tileId: String) {
        val all = homeLayoutDao.getAllTilesOnce()
        val tile = all.firstOrNull { it.id == tileId } ?: return
        if (tile.kind == HomeTileKind.FOLDER && tile.folderId != null) {
            deleteFolderAndRestoreChildren(tile.folderId)
        } else {
            homeLayoutDao.deleteTile(tileId)
        }
    }
}
