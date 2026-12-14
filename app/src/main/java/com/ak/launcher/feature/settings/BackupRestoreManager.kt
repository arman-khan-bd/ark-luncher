package com.ak.launcher.feature.settings

import android.content.Context
import android.net.Uri
import com.ak.launcher.core.database.dao.CommandMacroDao
import com.ak.launcher.core.database.dao.CustomCommandDao
import com.ak.launcher.core.database.dao.HomeLayoutDao
import com.ak.launcher.core.database.dao.HomeWidgetDao
import com.ak.launcher.core.database.dao.PinnedAppDao
import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HomeFolderEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.PinnedAppEntity
import com.ak.launcher.core.database.entity.QuickNoteEntity
import com.ak.launcher.core.datastore.LauncherPreferences
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.model.AccentPreset
import com.ak.launcher.core.model.AnimationSpeed
import com.ak.launcher.core.model.FontPreset
import com.ak.launcher.core.model.GaugeStyle
import com.ak.launcher.core.model.GestureAction
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.model.SecondLanguage
import com.ak.launcher.core.model.WallpaperStyle
import com.ak.launcher.feature.notifications.PanelActionBarPosition
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only JSON backup & restore using Android's Storage Access Framework (SAF).
 * Never transmits user data off the phone.
 */
@Singleton
class BackupRestoreManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val homeLayoutDao: HomeLayoutDao,
    private val pinnedAppDao: PinnedAppDao,
    private val customCommandDao: CustomCommandDao,
    private val commandMacroDao: CommandMacroDao,
    private val homeWidgetDao: HomeWidgetDao,
) {
    suspend fun exportThemeToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesManager.preferencesFlow.first()
            val encoded = ThemePresetCodec.encode(prefs)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(encoded.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open theme file")
            "Theme preset exported locally"
        }
    }

    suspend fun importThemeFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read theme file")
            val current = preferencesManager.preferencesFlow.first()
            val updated = ThemePresetCodec.applyDecodedTheme(json, current)
            preferencesManager.restoreFromSnapshot(updated)
            "Theme preset imported and applied"
        }
    }

    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesManager.preferencesFlow.first()
            val tiles = homeLayoutDao.getAllTilesOnce()
            val folders = homeLayoutDao.observeAllFolders().first()
            val pinned = pinnedAppDao.observePinnedApps().first()
            val commands = customCommandDao.getAllOnce()
            val macros = commandMacroDao.getAllOnce()
            val note = homeWidgetDao.observeQuickNote().first()

            val root = JSONObject().apply {
                put("format", "ak-luncher-backup")
                put("version", 1)
                put("exportedAtEpochMs", System.currentTimeMillis())
                put("preferences", encodePreferences(prefs))
                put("tiles", JSONArray().apply { tiles.forEach { put(encodeTile(it)) } })
                put("folders", JSONArray().apply { folders.forEach { put(encodeFolder(it)) } })
                put("pinnedApps", JSONArray().apply { pinned.forEach { put(encodePinned(it)) } })
                put("customCommands", JSONArray().apply { commands.forEach { put(encodeCommand(it)) } })
                put("commandMacros", JSONArray().apply {
                    macros.forEach { m ->
                        put(JSONObject().apply {
                            put("name", m.name)
                            put("stepsSerialized", m.stepsSerialized)
                            put("createdAtEpochMs", m.createdAtEpochMs)
                        })
                    }
                })
                if (note != null) {
                    put("quickNote", note.content)
                }
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")

            "Exported ${tiles.size} tiles, ${commands.size} commands & settings locally"
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonText = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file")

            val root = JSONObject(jsonText)
            if (root.optString("format") != "ak-luncher-backup") {
                error("Invalid ak luncher backup file")
            }

            root.optJSONObject("preferences")?.let { prefsObj ->
                preferencesManager.restoreFromSnapshot(decodePreferences(prefsObj))
            }

            root.optJSONArray("folders")?.let { arr ->
                homeLayoutDao.clearFolders()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    homeLayoutDao.upsertFolder(
                        HomeFolderEntity(
                            folderId = o.getString("folderId"),
                            title = o.getString("title"),
                            pageIndex = o.getInt("pageIndex"),
                            positionOrder = o.getInt("positionOrder"),
                            isDock = o.optBoolean("isDock", false),
                        ),
                    )
                }
            }

            root.optJSONArray("tiles")?.let { arr ->
                homeLayoutDao.clearTiles()
                val restored = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            HomeTileEntity(
                                id = o.getString("id"),
                                kind = o.getString("kind"),
                                label = o.getString("label"),
                                packageName = o.optString("packageName").ifEmpty { null },
                                commandId = o.optString("commandId").ifEmpty { null },
                                folderId = o.optString("folderId").ifEmpty { null },
                                isDock = o.optBoolean("isDock", false),
                                pageIndex = o.optInt("pageIndex", 0),
                                positionOrder = o.optInt("positionOrder", 0),
                                isLocked = o.optBoolean("isLocked", false),
                            ),
                        )
                    }
                }
                homeLayoutDao.upsertTiles(restored)
            }

            root.optJSONArray("pinnedApps")?.let { arr ->
                pinnedAppDao.clearAll()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    pinnedAppDao.upsert(
                        PinnedAppEntity(
                            packageName = o.getString("packageName"),
                            label = o.getString("label"),
                            sortOrder = o.optInt("sortOrder", 0),
                            pinnedAtEpochMs = o.optLong("pinnedAtEpochMs", System.currentTimeMillis()),
                        ),
                    )
                }
            }

            root.optJSONArray("customCommands")?.let { arr ->
                customCommandDao.clearAll()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            CustomCommandEntity(
                                trigger = o.getString("trigger"),
                                actionCommand = o.getString("actionCommand"),
                                createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
                            ),
                        )
                    }
                }
                customCommandDao.upsertAll(list)
            }

            root.optJSONArray("commandMacros")?.let { arr ->
                commandMacroDao.clearAll()
                val list = buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        add(
                            CommandMacroEntity(
                                name = o.getString("name"),
                                stepsSerialized = o.getString("stepsSerialized"),
                                createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
                            ),
                        )
                    }
                }
                commandMacroDao.upsertAll(list)
            }

            if (root.has("quickNote")) {
                homeWidgetDao.saveQuickNote(
                    QuickNoteEntity(
                        id = 1,
                        content = root.optString("quickNote", ""),
                        updatedAtEpochMs = System.currentTimeMillis(),
                    ),
                )
            }

            "Backup restored cleanly on device"
        }
    }

    private fun encodePreferences(p: LauncherPreferences) = JSONObject().apply {
        put("themeMode", p.themeMode.name)
        put("accentPreset", p.accentPreset.name)
        put("wallpaperStyle", p.wallpaperStyle.name)
        put("glowEnabled", p.glowEnabled)
        put("fontPreset", p.fontPreset.name)
        put("textScale", p.textScale.toDouble())
        put("animationSpeed", p.animationSpeed.name)
        put("gaugeStyle", p.gaugeStyle.name)
        put("showSecondsInClock", p.showSecondsInClock)
        put("customKeyboardEnabled", p.customKeyboardEnabled)
        put("keyboardKeyHeightDp", p.keyboardKeyHeightDp)
        put("keyboardVibrationEnabled", p.keyboardVibrationEnabled)
        put("keyboardSecondLanguage", p.keyboardSecondLanguage.name)
        put("keyboardCircleKeys", p.keyboardCircleKeys)
        put("keyboardLearningEnabled", p.keyboardLearningEnabled)
        put("gridColumns", p.gridColumns)
        put("appMenuTileView", p.appMenuTileView)
        put("appMenuCyanTintedIcons", p.appMenuCyanTintedIcons)
        put("swipeDownAction", p.swipeDownAction.name)
        put("swipeUpAction", p.swipeUpAction.name)
        put("notificationPanelEnabled", p.notificationPanelEnabled)
        put("notificationPanelShowSliders", p.notificationPanelShowSliders)
        put("globalShadeOverlayEnabled", p.globalShadeOverlayEnabled)
        put("shadeTriggerHeightDp", p.shadeTriggerHeightDp)
        put("shadeTransparencyPercent", p.shadeTransparencyPercent)
        put("shadeAccentPreset", p.shadeAccentPreset?.name ?: "")
        put("shadeQsColumns", p.shadeQsColumns)
        put("shadeVibrationEnabled", p.shadeVibrationEnabled)
        put("shadeAllowOnLockScreen", p.shadeAllowOnLockScreen)
        put("shadeCompactInFullscreen", p.shadeCompactInFullscreen)
        put("statusBarEnabled", p.statusBarEnabled)
        put("hideSystemStatusBar", p.hideSystemStatusBar)
        put("statusBarShowNotifIcons", p.statusBarShowNotifIcons)
        put("panelActionBarPosition", p.panelActionBarPosition.name)
        put("panelActionOrderSerialized", p.panelActionOrderSerialized)
        put("qsTileOrderSerialized", p.qsTileOrderSerialized)
    }

    private fun decodePreferences(o: JSONObject): LauncherPreferences = LauncherPreferences(
        themeMode = enumOr(o.optString("themeMode"), LauncherThemeMode.CONSOLE),
        accentPreset = enumOr(o.optString("accentPreset"), AccentPreset.CYAN),
        wallpaperStyle = enumOr(o.optString("wallpaperStyle"), WallpaperStyle.BLURRED_ARCS),
        glowEnabled = o.optBoolean("glowEnabled", true),
        fontPreset = enumOr(o.optString("fontPreset"), FontPreset.RAJDHANI_MONO),
        textScale = o.optDouble("textScale", 1.0).toFloat().coerceIn(0.85f, 1.25f),
        animationSpeed = enumOr(o.optString("animationSpeed"), AnimationSpeed.NORMAL),
        gaugeStyle = enumOr(o.optString("gaugeStyle"), GaugeStyle.RING),
        showSecondsInClock = o.optBoolean("showSecondsInClock", true),
        customKeyboardEnabled = o.optBoolean("customKeyboardEnabled", true),
        keyboardKeyHeightDp = o.optInt("keyboardKeyHeightDp", 46).coerceIn(38, 60),
        keyboardVibrationEnabled = o.optBoolean("keyboardVibrationEnabled", true),
        keyboardSecondLanguage = enumOr(o.optString("keyboardSecondLanguage"), SecondLanguage.SPANISH),
        keyboardCircleKeys = o.optBoolean("keyboardCircleKeys", false),
        keyboardLearningEnabled = o.optBoolean("keyboardLearningEnabled", true),
        gridColumns = o.optInt("gridColumns", 3).coerceIn(3, 5),
        appMenuTileView = o.optBoolean("appMenuTileView", true),
        appMenuCyanTintedIcons = o.optBoolean("appMenuCyanTintedIcons", true),
        swipeDownAction = enumOr(o.optString("swipeDownAction"), GestureAction.SYSTEM_LOG),
        swipeUpAction = enumOr(o.optString("swipeUpAction"), GestureAction.APP_MENU),
        notificationPanelEnabled = o.optBoolean("notificationPanelEnabled", true),
        notificationPanelShowSliders = o.optBoolean("notificationPanelShowSliders", true),
        globalShadeOverlayEnabled = o.optBoolean("globalShadeOverlayEnabled", true),
        shadeTriggerHeightDp = o.optInt("shadeTriggerHeightDp", 28).coerceIn(16, 56),
        shadeTransparencyPercent = o.optInt("shadeTransparencyPercent", 6).coerceIn(0, 55),
        shadeAccentPreset = o.optString("shadeAccentPreset", "").takeIf { it.isNotBlank() }?.let { raw ->
            runCatching { enumValueOf<AccentPreset>(raw) }.getOrNull()
        },
        shadeQsColumns = o.optInt("shadeQsColumns", 4).coerceIn(3, 5),
        shadeVibrationEnabled = o.optBoolean("shadeVibrationEnabled", true),
        shadeAllowOnLockScreen = o.optBoolean("shadeAllowOnLockScreen", true),
        shadeCompactInFullscreen = o.optBoolean("shadeCompactInFullscreen", true),
        statusBarEnabled = o.optBoolean("statusBarEnabled", true),
        hideSystemStatusBar = o.optBoolean("hideSystemStatusBar", true),
        statusBarShowNotifIcons = o.optBoolean("statusBarShowNotifIcons", true),
        panelActionBarPosition = enumOr(o.optString("panelActionBarPosition"), PanelActionBarPosition.TOP),
        panelActionOrderSerialized = o.optString("panelActionOrderSerialized", ""),
        qsTileOrderSerialized = o.optString("qsTileOrderSerialized", ""),
    )

    private fun encodeTile(t: HomeTileEntity) = JSONObject().apply {
        put("id", t.id)
        put("kind", t.kind)
        put("label", t.label)
        put("packageName", t.packageName ?: "")
        put("commandId", t.commandId ?: "")
        put("folderId", t.folderId ?: "")
        put("isDock", t.isDock)
        put("pageIndex", t.pageIndex)
        put("positionOrder", t.positionOrder)
        put("isLocked", t.isLocked)
    }

    private fun encodeFolder(f: HomeFolderEntity) = JSONObject().apply {
        put("folderId", f.folderId)
        put("title", f.title)
        put("pageIndex", f.pageIndex)
        put("positionOrder", f.positionOrder)
        put("isDock", f.isDock)
    }

    private fun encodePinned(p: PinnedAppEntity) = JSONObject().apply {
        put("packageName", p.packageName)
        put("label", p.label)
        put("sortOrder", p.sortOrder)
        put("pinnedAtEpochMs", p.pinnedAtEpochMs)
    }

    private fun encodeCommand(c: CustomCommandEntity) = JSONObject().apply {
        put("trigger", c.trigger)
        put("actionCommand", c.actionCommand)
        put("createdAtEpochMs", c.createdAtEpochMs)
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, default: T): T {
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
    }
}
