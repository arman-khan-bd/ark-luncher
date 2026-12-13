package com.ak.launcher.feature.home

import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.CallResult
import com.ak.launcher.core.system.LocateResult
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class CommandExecutionKind {
    HELP,
    CLEARED,
    OPENED_APP_MENU,
    OPENED_WIDGETS,
    OPENED_NOTIFICATION_SHADE,
    OPENED_UNIVERSAL_SEARCH,
    REPLAYED_BOOT,
    TOGGLED_FOCUS_MODE,
    OPENED_CONTACTS,
    OPENED_SETTINGS,
    OPENED_KEYBOARD_SETUP,
    OPENED_SHADE_SETUP,
    REQUESTED_DEFAULT_HOME,
    LOCKED_SCREEN,
    LOCK_SCREEN_UNSUPPORTED,
    TOGGLED_APP_LOCK,
    OPENED_WIFI,
    OPENED_BLUETOOTH,
    TOGGLED_TORCH,
    LOCATED,
    OPENED_POWER_MENU,
    OPENED_ACCESSIBILITY_SETTINGS,
    SWITCHED_THEME,
    SHOWED_STATUS,
    OPENED_APP_PICKER,
    LAUNCHED_APP,
    OPENED_CONTACT_PICKER,
    DIALED_CONTACT,
    REQUESTED_PERMISSION,
    EXECUTED_MACRO,
    EXECUTED_CUSTOM_COMMAND,
    ERROR,
}

data class CommandExecutionResult(
    val command: String,
    val kind: CommandExecutionKind,
    val logMessage: String,
    val isError: Boolean = false,
)

interface CommandHostAdapter {
    fun openAppMenu()
    fun openWidgets()
    fun openNotificationShade()
    fun openUniversalSearch()
    fun replayBootSequence()
    suspend fun setFocusMode(explicit: Boolean?): Boolean
    fun openContacts()
    fun openSettings()
    fun openKeyboardSetup()
    fun openShadeSetup()
    fun requestDefaultHomeRole()
    fun isLockScreenSupported(): Boolean
    fun lockScreen(): Boolean
    fun openPowerMenu(): Boolean
    fun promptAccessibility(message: String)
    fun openAccessibilitySettings()
    fun toggleAppLockGuard(): Boolean
    fun openWifiPanel(): Boolean
    fun openBluetoothPanel(): Boolean
    fun toggleTorch(explicit: Boolean?): Result<Boolean>
    fun clearConsoleLog()
    fun readLocation(): LocateResult
    fun requestLocationPermission()
    suspend fun setThemeMode(mode: LauncherThemeMode)
    fun deviceStatusSummary(): String
    fun installedApps(): List<InstalledApp>
    suspend fun launchApp(app: InstalledApp): Boolean
    fun openAppPicker(apps: List<InstalledApp>)
    fun hasContactsPermission(): Boolean
    suspend fun loadContactsForPicker(): List<ContactEntry>
    fun openContactPicker(contacts: List<ContactEntry>)
    suspend fun callByQuery(query: String): CallResult
    fun requestContactsPermission(pendingTarget: String?)
    fun scheduleMacroSteps(macro: CommandMacroEntity, runner: suspend (String) -> Unit)
    fun appendLog(text: String, isCommand: Boolean = false, isError: Boolean = false)
}

/**
 * Single authoritative command parser, suggestion engine, and executor shared across
 * left-column commands, grid/dock command tiles, top-of-keyboard chips, and typed GO input.
 */
@Singleton
class CommandExecutor @Inject constructor() {

    val builtInCommands: List<String> = listOf(
        "apps",
        "open",
        "call",
        "widgets",
        "log",
        "search",
        "focus",
        "boot",
        "settings",
        "wifi",
        "bluetooth",
        "torch",
        "lock",
        "lock apps",
        "clear",
        "locate me",
        "power",
        "contacts",
        "keyboard",
        "shade setup",
        "theme grid",
        "theme console",
        "set home",
        "status",
        "help",
    )

    fun suggestionsFor(
        target: ConsoleInputTarget,
        consoleInput: String,
        searchQuery: String,
        apps: List<InstalledApp>,
        contacts: List<ContactEntry>,
        hasContactsPermission: Boolean,
        customCommands: List<CustomCommandEntity>,
        macros: List<CommandMacroEntity>,
    ): List<String> {
        val raw = if (target == ConsoleInputTarget.SEARCH_FILTER) searchQuery else consoleInput
        val clean = raw.trim()

        if (clean.startsWith("open ", ignoreCase = true) || clean.equals("open", ignoreCase = true)) {
            val appPrefix = if (clean.length > 4) clean.substring(5).trim() else ""
            val appChips = apps
                .filter { appPrefix.isEmpty() || it.label.contains(appPrefix, ignoreCase = true) }
                .take(5)
                .map { "open ${it.label.lowercase(Locale.US)}" }
            return if (appChips.isEmpty()) listOf("open") else appChips
        }

        if (clean.startsWith("call ", ignoreCase = true) || clean.equals("call", ignoreCase = true)) {
            val contactPrefix = if (clean.length > 4) clean.substring(5).trim() else ""
            if (hasContactsPermission && contacts.isNotEmpty()) {
                val contactChips = contacts
                    .filter { contact ->
                        contact.primaryNumber != null &&
                            (contactPrefix.isEmpty() || contact.displayName.contains(contactPrefix, ignoreCase = true))
                    }
                    .take(5)
                    .map { "call ${it.displayName.lowercase(Locale.US)}" }
                if (contactChips.isNotEmpty()) return contactChips
            }
            return listOf("call")
        }

        if (clean.isEmpty()) {
            return (
                macros.map { it.name } +
                    customCommands.map { it.trigger } +
                    DEFAULT_QUICK_CHIPS
                ).distinct().take(8)
        }

        val macroMatches = macros.map { it.name }.filter { it.startsWith(clean, ignoreCase = true) }
        val customMatches = customCommands.map { it.trigger }.filter { it.startsWith(clean, ignoreCase = true) }
        val cmdMatches = builtInCommands.filter { it.startsWith(clean, ignoreCase = true) }
        val appMatches = apps
            .filter { it.label.startsWith(clean, ignoreCase = true) }
            .map { "open ${it.label.lowercase(Locale.US)}" }

        return (macroMatches + customMatches + cmdMatches + appMatches).distinct().take(6)
    }

    suspend fun executeTile(
        tile: HomeTileEntity,
        host: CommandHostAdapter,
        customCommands: List<CustomCommandEntity> = emptyList(),
        macros: List<CommandMacroEntity> = emptyList(),
    ): CommandExecutionResult {
        val raw = (tile.commandId ?: tile.label).trim()
        return execute(
            rawCommand = raw,
            host = host,
            customCommands = customCommands,
            macros = macros,
        )
    }

    suspend fun execute(
        rawCommand: String,
        host: CommandHostAdapter,
        customCommands: List<CustomCommandEntity> = emptyList(),
        macros: List<CommandMacroEntity> = emptyList(),
        allowLookup: Boolean = true,
    ): CommandExecutionResult {
        val clean = rawCommand.trim()
        if (clean.isEmpty()) {
            return CommandExecutionResult(
                command = rawCommand,
                kind = CommandExecutionKind.ERROR,
                logMessage = "EMPTY COMMAND",
                isError = true,
            )
        }
        val lower = clean.lowercase(Locale.US)

        if (allowLookup) {
            val macroTarget = if (lower.startsWith("macro ")) {
                clean.substring(6).trim().lowercase(Locale.US)
            } else {
                lower
            }
            val macro = macros.firstOrNull { it.name.equals(macroTarget, ignoreCase = true) }
            if (macro != null) {
                host.appendLog("ak> $clean", isCommand = true)
                val safeSteps = MacroParser.filterNonRecursiveSteps(
                    macro.name,
                    MacroParser.parseSteps(macro.stepsSerialized),
                )
                val msg = "MACRO [${macro.name}] -> ${safeSteps.size} STEPS"
                host.appendLog(msg)
                host.scheduleMacroSteps(macro) { step ->
                    execute(
                        rawCommand = step,
                        host = host,
                        customCommands = customCommands,
                        macros = macros,
                        allowLookup = false,
                    )
                }
                return CommandExecutionResult(clean, CommandExecutionKind.EXECUTED_MACRO, msg)
            }

            val custom = customCommands.firstOrNull { it.trigger.equals(lower, ignoreCase = true) }
            if (custom != null) {
                host.appendLog("ak> $clean -> ${custom.actionCommand}", isCommand = true)
                execute(
                    rawCommand = custom.actionCommand,
                    host = host,
                    customCommands = customCommands,
                    macros = macros,
                    allowLookup = false,
                )
                return CommandExecutionResult(
                    command = clean,
                    kind = CommandExecutionKind.EXECUTED_CUSTOM_COMMAND,
                    logMessage = "ALIAS -> ${custom.actionCommand}",
                )
            }
        }

        if (lower == "clear") {
            host.clearConsoleLog()
            host.appendLog("ak> $clean", isCommand = true)
            val msg = "CONSOLE CLEARED"
            host.appendLog(msg)
            return CommandExecutionResult(clean, CommandExecutionKind.CLEARED, msg)
        }

        host.appendLog("ak> $clean", isCommand = true)

        return when {
            lower == "help" -> {
                val msg = "CMDS: apps | open | call | widgets | log | search | focus | boot | settings | wifi | bt | torch | lock | lock apps | clear | locate me | power | contacts | keyboard | status | theme grid/console"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.HELP, msg)
            }
            lower == "apps" -> {
                host.openAppMenu()
                val msg = "OPENED APP MENU"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_APP_MENU, msg)
            }
            lower == "widgets" -> {
                host.openWidgets()
                val msg = "OPENED WIDGETS"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_WIDGETS, msg)
            }
            lower == "log" || lower == "notifications" || lower == "system log" -> {
                host.openNotificationShade()
                val msg = "OPENED NOTIFICATION SHADE"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_NOTIFICATION_SHADE, msg)
            }
            lower == "search" -> {
                host.openUniversalSearch()
                val msg = "OPENED UNIVERSAL SEARCH"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_UNIVERSAL_SEARCH, msg)
            }
            lower == "boot" -> {
                host.replayBootSequence()
                val msg = "REPLAYING BOOT SEQUENCE"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.REPLAYED_BOOT, msg)
            }
            lower == "focus" || lower == "focus on" || lower == "focus off" -> {
                val explicit = when (lower) {
                    "focus on" -> true
                    "focus off" -> false
                    else -> null
                }
                val active = host.setFocusMode(explicit)
                val msg = "FOCUS MODE -> ${if (active) "ACTIVE" else "OFF"}"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.TOGGLED_FOCUS_MODE, msg)
            }
            lower == "contacts" -> {
                host.openContacts()
                val msg = "OPENED CONTACTS"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_CONTACTS, msg)
            }
            lower == "settings" -> {
                host.openSettings()
                val msg = "OPENED SETTINGS"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_SETTINGS, msg)
            }
            lower == "keyboard" -> {
                host.openKeyboardSetup()
                val msg = "OPENED KEYBOARD SETUP"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_KEYBOARD_SETUP, msg)
            }
            lower == "shade setup" || lower == "shade" || lower == "overlay" -> {
                host.openShadeSetup()
                val msg = "OPENED GLOBAL SHADE SETUP"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_SHADE_SETUP, msg)
            }
            lower == "set home" || lower == "default home" -> {
                host.requestDefaultHomeRole()
                val msg = "OPENED DEFAULT HOME PICKER"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.REQUESTED_DEFAULT_HOME, msg)
            }
            lower == "lock" -> {
                when {
                    !host.isLockScreenSupported() -> {
                        val msg = "LOCK SCREEN ACTION REQUIRES ANDROID 9 OR NEWER"
                        host.appendLog(msg, isError = true)
                        CommandExecutionResult(clean, CommandExecutionKind.LOCK_SCREEN_UNSUPPORTED, msg, isError = true)
                    }
                    host.lockScreen() -> {
                        val msg = "SCREEN LOCKED"
                        host.appendLog(msg)
                        CommandExecutionResult(clean, CommandExecutionKind.LOCKED_SCREEN, msg)
                    }
                    else -> {
                        val msg = "LOCK SCREEN NEEDS OPTIONAL ACCESSIBILITY SERVICE"
                        host.promptAccessibility("LOCK SCREEN REQUIRES OPTIONAL ACCESSIBILITY")
                        host.appendLog(msg, isError = true)
                        CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                    }
                }
            }
            lower == "lock apps" || lower == "lock_apps" -> {
                val armed = host.toggleAppLockGuard()
                val msg = "APP LOCK GUARD -> ${if (armed) "ARMED" else "DISARMED"}"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.TOGGLED_APP_LOCK, msg)
            }
            lower == "wifi" || lower == "wi-fi" -> {
                val ok = host.openWifiPanel()
                val msg = if (ok) "OPENED WI-FI SYSTEM PANEL" else "WI-FI PANEL UNAVAILABLE"
                host.appendLog(msg, isError = !ok)
                CommandExecutionResult(
                    clean,
                    if (ok) CommandExecutionKind.OPENED_WIFI else CommandExecutionKind.ERROR,
                    msg,
                    isError = !ok,
                )
            }
            lower == "bluetooth" || lower == "bt" -> {
                val ok = host.openBluetoothPanel()
                val msg = if (ok) "OPENED BLUETOOTH PANEL" else "BLUETOOTH SETTINGS UNAVAILABLE"
                host.appendLog(msg, isError = !ok)
                CommandExecutionResult(
                    clean,
                    if (ok) CommandExecutionKind.OPENED_BLUETOOTH else CommandExecutionKind.ERROR,
                    msg,
                    isError = !ok,
                )
            }
            lower == "torch" || lower == "torch on" || lower == "torch off" -> {
                val explicit = when (lower) {
                    "torch on" -> true
                    "torch off" -> false
                    else -> null
                }
                val result = host.toggleTorch(explicit)
                result.fold(
                    onSuccess = { enabled ->
                        val msg = "TORCH -> ${if (enabled) "ON" else "OFF"}"
                        host.appendLog(msg)
                        CommandExecutionResult(clean, CommandExecutionKind.TOGGLED_TORCH, msg)
                    },
                    onFailure = { err ->
                        val msg = "TORCH ERROR: ${err.message ?: "UNAVAILABLE"}"
                        host.appendLog(msg, isError = true)
                        CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                    },
                )
            }
            lower == "locate me" || lower == "locate" -> {
                when (val result = host.readLocation()) {
                    is LocateResult.Coordinates -> {
                        val msg = String.format(
                            Locale.US,
                            "FIX [%s]: %.5f, %.5f (±%.0fm)",
                            result.provider.uppercase(Locale.US),
                            result.lat,
                            result.lon,
                            result.accuracyM,
                        )
                        host.appendLog(msg)
                        CommandExecutionResult(clean, CommandExecutionKind.LOCATED, msg)
                    }
                    LocateResult.PermissionRequired -> {
                        val msg = "LOCATION PERMISSION REQUIRED -> REQUESTING"
                        host.appendLog(msg)
                        host.requestLocationPermission()
                        CommandExecutionResult(clean, CommandExecutionKind.REQUESTED_PERMISSION, msg)
                    }
                    LocateResult.Unavailable -> {
                        val msg = "NO CACHED LOCATION FIX AVAILABLE"
                        host.appendLog(msg, isError = true)
                        CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                    }
                }
            }
            lower == "power" -> {
                if (host.openPowerMenu()) {
                    val msg = "OPENED SYSTEM POWER MENU"
                    host.appendLog(msg)
                    CommandExecutionResult(clean, CommandExecutionKind.OPENED_POWER_MENU, msg)
                } else {
                    val msg = "POWER MENU NEEDS OPTIONAL ACCESSIBILITY SERVICE"
                    host.promptAccessibility("POWER DIALOG REQUIRES OPTIONAL ACCESSIBILITY")
                    host.appendLog(msg, isError = true)
                    CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                }
            }
            lower == "enable power" -> {
                host.openAccessibilitySettings()
                val msg = "OPENED ACCESSIBILITY SETTINGS"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.OPENED_ACCESSIBILITY_SETTINGS, msg)
            }
            lower == "theme console" -> {
                host.setThemeMode(LauncherThemeMode.CONSOLE)
                val msg = "THEME -> CONSOLE"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.SWITCHED_THEME, msg)
            }
            lower == "theme grid" -> {
                host.setThemeMode(LauncherThemeMode.GRID)
                val msg = "THEME -> GRID"
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.SWITCHED_THEME, msg)
            }
            lower == "status" -> {
                val msg = host.deviceStatusSummary()
                host.appendLog(msg)
                CommandExecutionResult(clean, CommandExecutionKind.SHOWED_STATUS, msg)
            }
            lower == "open" -> {
                val apps = host.installedApps()
                if (apps.isEmpty()) {
                    val msg = "NO LAUNCHABLE APPS AVAILABLE"
                    host.appendLog(msg, isError = true)
                    CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                } else {
                    host.openAppPicker(apps)
                    val msg = "OPEN PICKER -> ${apps.size} APPS (TAP TO LAUNCH)"
                    host.appendLog(msg)
                    CommandExecutionResult(clean, CommandExecutionKind.OPENED_APP_PICKER, msg)
                }
            }
            lower.startsWith("open ") -> {
                val appQuery = clean.substring(5).trim()
                if (appQuery.isEmpty()) {
                    val apps = host.installedApps()
                    host.openAppPicker(apps)
                    val msg = "OPEN PICKER -> ${apps.size} APPS (TAP TO LAUNCH)"
                    host.appendLog(msg)
                    CommandExecutionResult(clean, CommandExecutionKind.OPENED_APP_PICKER, msg)
                } else {
                    launchMatchingApp(clean, appQuery, host)
                }
            }
            lower == "call" -> {
                if (!host.hasContactsPermission()) {
                    val msg = "CONTACTS PERMISSION REQUIRED -> OPENING PROMPT"
                    host.appendLog(msg)
                    host.requestContactsPermission(pendingTarget = "")
                    CommandExecutionResult(clean, CommandExecutionKind.REQUESTED_PERMISSION, msg)
                } else {
                    val contacts = host.loadContactsForPicker().filter { it.primaryNumber != null }
                    if (contacts.isEmpty()) {
                        val msg = "NO CONTACTS WITH PHONE NUMBERS // USE 'call <number>'"
                        host.appendLog(msg, isError = true)
                        CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                    } else {
                        host.openContactPicker(contacts)
                        val msg = "CALL PICKER -> ${contacts.size} CONTACTS (TAP TO DIAL)"
                        host.appendLog(msg)
                        CommandExecutionResult(clean, CommandExecutionKind.OPENED_CONTACT_PICKER, msg)
                    }
                }
            }
            lower.startsWith("call ") -> {
                val target = clean.substring(5).trim()
                if (target.isEmpty()) {
                    execute("call", host, customCommands, macros, allowLookup = false)
                } else {
                    when (val result = host.callByQuery(target)) {
                        is CallResult.Dialing -> {
                            val msg = "DIALING ${result.displayName} (${result.number})"
                            host.appendLog(msg)
                            CommandExecutionResult(clean, CommandExecutionKind.DIALED_CONTACT, msg)
                        }
                        CallResult.PermissionRequired -> {
                            val msg = "CONTACTS PERMISSION REQUIRED -> REQUESTING"
                            host.appendLog(msg)
                            host.requestContactsPermission(pendingTarget = target)
                            CommandExecutionResult(clean, CommandExecutionKind.REQUESTED_PERMISSION, msg)
                        }
                        is CallResult.NotFound -> {
                            val msg = "CONTACT NOT FOUND: '${result.query}'"
                            host.appendLog(msg, isError = true)
                            CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                        }
                    }
                }
            }
            else -> {
                val app = findBestAppMatch(clean, host.installedApps())
                if (app != null) {
                    launchMatchedApp(clean, app, host)
                } else {
                    val msg = "UNKNOWN CMD '$clean'. TYPE 'help'."
                    host.appendLog(msg, isError = true)
                    CommandExecutionResult(clean, CommandExecutionKind.ERROR, msg, isError = true)
                }
            }
        }
    }

    private suspend fun launchMatchingApp(
        rawCommand: String,
        appQuery: String,
        host: CommandHostAdapter,
    ): CommandExecutionResult {
        val match = findBestAppMatch(appQuery, host.installedApps())
        if (match == null) {
            val msg = "APP NOT FOUND: '$appQuery'"
            host.appendLog(msg, isError = true)
            return CommandExecutionResult(rawCommand, CommandExecutionKind.ERROR, msg, isError = true)
        }
        return launchMatchedApp(rawCommand, match, host)
    }

    private suspend fun launchMatchedApp(
        rawCommand: String,
        app: InstalledApp,
        host: CommandHostAdapter,
    ): CommandExecutionResult {
        val launched = host.launchApp(app)
        return CommandExecutionResult(
            command = rawCommand,
            kind = if (launched) CommandExecutionKind.LAUNCHED_APP else CommandExecutionKind.ERROR,
            logMessage = if (launched) "OPENED: ${app.label}" else "BLOCKED OR UNAVAILABLE: ${app.label}",
            isError = !launched,
        )
    }

    private fun findBestAppMatch(query: String, apps: List<InstalledApp>): InstalledApp? {
        return apps.firstOrNull { it.label.equals(query, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.startsWith(query, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.contains(query, ignoreCase = true) }
    }

    private companion object {
        val DEFAULT_QUICK_CHIPS = listOf(
            "apps",
            "open",
            "call",
            "wifi",
            "torch",
            "log",
            "focus",
            "status",
            "help",
        )
    }
}
