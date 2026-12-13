package com.ak.launcher.feature.appmenu

import android.content.pm.ApplicationInfo
import android.content.pm.ShortcutInfo
import androidx.compose.ui.graphics.ImageBitmap

enum class AppCategory(val label: String) {
    ALL("ALL"),
    RECENT("RECENT"),
    GAMES("GAMES"),
    MEDIA("MEDIA"),
    SOCIAL("SOCIAL"),
    TOOLS("TOOLS"),
    MAPS("MAPS"),
    NEWS("NEWS"),
    OTHER("OTHER"),
    HIDDEN("HIDDEN");

    companion object {
        fun fromApplicationCategory(category: Int): AppCategory = when (category) {
            ApplicationInfo.CATEGORY_GAME -> GAMES
            ApplicationInfo.CATEGORY_AUDIO,
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE,
            -> MEDIA
            ApplicationInfo.CATEGORY_SOCIAL -> SOCIAL
            ApplicationInfo.CATEGORY_PRODUCTIVITY,
            ApplicationInfo.CATEGORY_ACCESSIBILITY,
            -> TOOLS
            ApplicationInfo.CATEGORY_MAPS -> MAPS
            ApplicationInfo.CATEGORY_NEWS -> NEWS
            else -> OTHER
        }
    }
}

data class InstalledApp(
    val packageName: String,
    val label: String,
    val activityName: String,
    val category: AppCategory = AppCategory.OTHER,
    val icon: ImageBitmap? = null,
)

data class AppShortcutItem(
    val id: String,
    val packageName: String,
    val label: String,
    val shortcutInfo: ShortcutInfo,
)

sealed interface ShortcutsLoadResult {
    data class Loaded(val shortcuts: List<AppShortcutItem>) : ShortcutsLoadResult
    data object RequiresDefaultHome : ShortcutsLoadResult
}
