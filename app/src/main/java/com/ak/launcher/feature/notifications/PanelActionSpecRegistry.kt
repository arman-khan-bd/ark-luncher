package com.ak.launcher.feature.notifications

enum class PanelActionBarPosition(val label: String) {
    TOP("Top"),
    MIDDLE("Middle"),
    BOTTOM("Bottom"),
    HIDDEN("Hidden"),
}

enum class PanelActionId(
    val id: String,
    val label: String,
) {
    EXPAND_QS("expand_qs", "All QS"),
    EDIT_QS("edit_qs", "Edit QS"),
    SEARCH_NOTIFS("search_notifs", "Filter"),
    QUICK_NOTE("quick_note", "Note"),
    PINNED_APPS("pinned_apps", "Apps"),
    SYS_PANEL("sys_panel", "Sys Panel"),
    OS_QS("os_qs", "OS QS"),
    CLEAR_ALL("clear_all", "Clear"),
    SCREENSHOT("screenshot", "Shot"),
    LOCK("lock", "Lock"),
    SHADE_SETUP("shade_setup", "Shade"),
    SETTINGS("settings", "AK Set"),
}

/**
 * Pure Kotlin registry for ordering, adding, removing, and persisting custom action strip buttons
 * inside the System Log notification shade.
 */
object PanelActionSpecRegistry {

    const val EMPTY_SENTINEL = "__NONE__"

    val DEFAULT_ACTIVE_ACTIONS: List<PanelActionId> = listOf(
        PanelActionId.EXPAND_QS,
        PanelActionId.EDIT_QS,
        PanelActionId.SEARCH_NOTIFS,
        PanelActionId.QUICK_NOTE,
        PanelActionId.PINNED_APPS,
        PanelActionId.SYS_PANEL,
        PanelActionId.OS_QS,
        PanelActionId.CLEAR_ALL,
        PanelActionId.SHADE_SETUP,
    )

    private val byId = PanelActionId.entries.associateBy { it.id }

    fun parseActionIds(serialized: String): List<PanelActionId> {
        val clean = serialized.trim()
        if (clean.isEmpty()) return DEFAULT_ACTIVE_ACTIONS
        if (clean == EMPTY_SENTINEL) return emptyList()
        val parsed = clean
            .split(",")
            .mapNotNull { token -> byId[token.trim()] }
            .distinct()
        return if (parsed.isEmpty()) DEFAULT_ACTIVE_ACTIONS else parsed
    }

    fun serializeActionIds(actions: List<PanelActionId>): String {
        return if (actions.isEmpty()) {
            EMPTY_SENTINEL
        } else {
            actions.distinct().joinToString(",") { it.id }
        }
    }

    fun moveAction(actions: List<PanelActionId>, id: PanelActionId, delta: Int): List<PanelActionId> {
        val idx = actions.indexOf(id)
        if (idx == -1 || delta == 0) return actions
        val target = (idx + delta).coerceIn(0, actions.lastIndex)
        if (target == idx) return actions
        val mutable = actions.toMutableList()
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        return mutable
    }

    fun addAction(actions: List<PanelActionId>, id: PanelActionId): List<PanelActionId> {
        return if (id in actions) actions else actions + id
    }

    fun removeAction(actions: List<PanelActionId>, id: PanelActionId): List<PanelActionId> {
        return actions.filterNot { it == id }
    }

    fun availableToAdd(activeActions: List<PanelActionId>): List<PanelActionId> {
        return PanelActionId.entries.filterNot { it in activeActions }
    }
}
