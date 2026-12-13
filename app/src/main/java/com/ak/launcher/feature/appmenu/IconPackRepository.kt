package com.ak.launcher.feature.appmenu

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class IconPackInfo(
    val packageName: String,
    val label: String,
)

object IconPackComponentParser {
    fun normalizeComponentKey(rawComponent: String): String? {
        val trimmed = rawComponent.trim()
        val inner = if (trimmed.startsWith("ComponentInfo{") && trimmed.endsWith("}")) {
            trimmed.removePrefix("ComponentInfo{").removeSuffix("}")
        } else {
            trimmed
        }
        val slashIdx = inner.indexOf('/')
        if (slashIdx <= 0 || slashIdx >= inner.lastIndex) return null
        val pkg = inner.substring(0, slashIdx).trim()
        val rawCls = inner.substring(slashIdx + 1).trim()
        val cls = if (rawCls.startsWith(".")) "$pkg$rawCls" else rawCls
        return "$pkg/$cls"
    }
}

@Singleton
class IconPackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val themeActions = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.gau.go.launcherex.theme",
    )

    private val componentToDrawableCache = ConcurrentHashMap<String, Map<String, String>>()
    private val packResourcesCache = ConcurrentHashMap<String, Resources>()

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val found = linkedMapOf<String, IconPackInfo>()
        val queryFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PackageManager.MATCH_ALL else 0
        for (action in themeActions) {
            val resolved = runCatching {
                pm.queryIntentActivities(Intent(action), queryFlags)
            }.getOrDefault(emptyList())
            for (info in resolved) {
                val pkg = info.activityInfo.packageName
                if (pkg != context.packageName && !found.containsKey(pkg)) {
                    found[pkg] = IconPackInfo(
                        packageName = pkg,
                        label = info.loadLabel(pm).toString().trim(),
                    )
                }
            }
        }
        found.values.sortedBy { it.label.lowercase(Locale.US) }
    }

    fun loadIconFromPack(
        packPackageName: String,
        appPackageName: String,
        appActivityName: String,
    ): ImageBitmap? {
        val res = packResourcesCache.getOrPut(packPackageName) {
            runCatching { context.packageManager.getResourcesForApplication(packPackageName) }.getOrNull()
                ?: return null
        }
        val mapping = componentToDrawableCache.getOrPut(packPackageName) {
            parseAppFilter(res, packPackageName)
        }
        val fullKey = "$appPackageName/$appActivityName"
        val drawableName = mapping[fullKey]
            ?: mapping.entries.firstOrNull { it.key.startsWith("$appPackageName/") }?.value
            ?: return null

        val resId = res.getIdentifier(drawableName, "drawable", packPackageName)
        if (resId == 0) return null
        return runCatching {
            val drawable = ResourcesCompat.getDrawable(res, resId, null) ?: return null
            drawable.toBitmap(width = 96, height = 96).asImageBitmap()
        }.getOrNull()
    }

    private fun parseAppFilter(res: Resources, packPackageName: String): Map<String, String> {
        val map = HashMap<String, String>(256)
        val xmlId = res.getIdentifier("appfilter", "xml", packPackageName)
        if (xmlId != 0) {
            runCatching {
                val parser: XmlResourceParser = res.getXml(xmlId)
                readAppFilterParser(parser, map)
                parser.close()
            }
        }
        if (map.isEmpty()) {
            runCatching {
                res.assets.open("appfilter.xml").use { input ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(input, "UTF-8")
                    readAppFilterParser(parser, map)
                }
            }
        }
        return map
    }

    private fun readAppFilterParser(parser: XmlPullParser, out: MutableMap<String, String>) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")
                val drawable = parser.getAttributeValue(null, "drawable")
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    IconPackComponentParser.normalizeComponentKey(component)?.let { key ->
                        out[key] = drawable.trim()
                    }
                }
            }
            eventType = parser.next()
        }
    }
}
