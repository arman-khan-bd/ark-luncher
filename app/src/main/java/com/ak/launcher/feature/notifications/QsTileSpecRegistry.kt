package com.ak.launcher.feature.notifications

enum class QsTileId(
    val id: String,
    val label: String,
    val supportsShizukuDirect: Boolean = false,
) {
    WIFI("wifi", "Wi-Fi", supportsShizukuDirect = true),
    BLUETOOTH("bluetooth", "BT", supportsShizukuDirect = true),
    TORCH("torch", "Torch"),
    DND("dnd", "DND"),
    RINGER("ringer", "Ringer"),
    MOBILE_DATA("mobile_data", "Data", supportsShizukuDirect = true),
    ROTATE("rotate", "Rotate"),
    AUTO_BRIGHTNESS("auto_brightness", "Auto Br"),
    DARK_MODE("dark_mode", "Dark", supportsShizukuDirect = true),
    LOCATION("location", "Location", supportsShizukuDirect = true),
    HOTSPOT("hotspot", "Hotspot", supportsShizukuDirect = true),
    NFC("nfc", "NFC", supportsShizukuDirect = true),
    BATTERY_SAVER("battery_saver", "Bat Save", supportsShizukuDirect = true),
    AIRPLANE("airplane", "Airplane", supportsShizukuDirect = true),
    SCREENSHOT("screenshot", "Shot"),
    LOCK("lock", "Lock"),
    POWER("power", "Power"),
    SETTINGS("settings", "Settings"),
}

/**
 * Pure Kotlin registry for ordering, adding, removing, and serializing Quick Settings tiles.
 */
object QsTileSpecRegistry {

    const val EMPTY_SENTINEL = "__NONE__"

    val DEFAULT_ACTIVE_TILES: List<QsTileId> = listOf(
        QsTileId.WIFI,
        QsTileId.BLUETOOTH,
        QsTileId.TORCH,
        QsTileId.DND,
        QsTileId.RINGER,
        QsTileId.MOBILE_DATA,
        QsTileId.ROTATE,
        QsTileId.AUTO_BRIGHTNESS,
        QsTileId.DARK_MODE,
        QsTileId.LOCATION,
        QsTileId.HOTSPOT,
        QsTileId.NFC,
        QsTileId.BATTERY_SAVER,
        QsTileId.AIRPLANE,
        QsTileId.SCREENSHOT,
        QsTileId.LOCK,
        QsTileId.POWER,
        QsTileId.SETTINGS,
    )

    private val byId = QsTileId.entries.associateBy { it.id }

    fun parseTileIds(serialized: String): List<QsTileId> {
        val clean = serialized.trim()
        if (clean.isEmpty()) return DEFAULT_ACTIVE_TILES
        if (clean == EMPTY_SENTINEL) return emptyList()
        val parsed = clean
            .split(",")
            .mapNotNull { token -> byId[token.trim()] }
            .distinct()
        return if (parsed.isEmpty()) DEFAULT_ACTIVE_TILES else parsed
    }

    fun serializeTileIds(tiles: List<QsTileId>): String {
        return if (tiles.isEmpty()) {
            EMPTY_SENTINEL
        } else {
            tiles.distinct().joinToString(",") { it.id }
        }
    }

    fun moveTile(tiles: List<QsTileId>, id: QsTileId, delta: Int): List<QsTileId> {
        val idx = tiles.indexOf(id)
        if (idx == -1 || delta == 0) return tiles
        val target = (idx + delta).coerceIn(0, tiles.lastIndex)
        if (target == idx) return tiles
        val mutable = tiles.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return mutable
    }

    fun addTile(tiles: List<QsTileId>, id: QsTileId): List<QsTileId> {
        return if (id in tiles) tiles else tiles + id
    }

    fun removeTile(tiles: List<QsTileId>, id: QsTileId): List<QsTileId> {
        return tiles.filterNot { it == id }
    }

    fun availableToAdd(activeTiles: List<QsTileId>): List<QsTileId> {
        return QsTileId.entries.filterNot { it in activeTiles }
    }
}
