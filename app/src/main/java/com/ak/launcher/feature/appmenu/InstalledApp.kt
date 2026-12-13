package com.ak.launcher.feature.appmenu

import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.RequiresApi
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
        fun fromApplicationInfo(appInfo: ApplicationInfo): AppCategory {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return Api26Category.fromApplicationCategory(appInfo.category)
            }
            @Suppress("DEPRECATION")
            return fromLegacyFlags((appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0)
        }

        internal fun fromLegacyFlags(isGameFlag: Boolean): AppCategory =
            if (isGameFlag) GAMES else OTHER

        @RequiresApi(Build.VERSION_CODES.O)
        private object Api26Category {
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
    internal val platformShortcut: Any? = null,
)

sealed interface ShortcutsLoadResult {
    data class Loaded(val shortcuts: List<AppShortcutItem>) : ShortcutsLoadResult
    data object RequiresDefaultHome : ShortcutsLoadResult
    data object UnsupportedApiLevel : ShortcutsLoadResult
}
