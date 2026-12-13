package com.ak.launcher

import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.core.database.entity.HomeTileEntity
import com.ak.launcher.core.database.entity.HomeTileKind
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.core.system.CallResult
import com.ak.launcher.core.system.LocateResult
import com.ak.launcher.feature.appmenu.AppCategory
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import com.ak.launcher.feature.home.CommandExecutionKind
import com.ak.launcher.feature.home.CommandExecutor
import com.ak.launcher.feature.home.CommandHostAdapter
import com.ak.launcher.feature.home.ConsoleInputTarget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandExecutorTest {

    private class FakeHost : CommandHostAdapter {
        val events = mutableListOf<String>()
        val logs = mutableListOf<Triple<String, Boolean, Boolean>>() // text, isCommand, isError

        var focusMode = false
        var lockSupported = true
        var lockSucceeds = true
        var powerSucceeds = true
        var appLockArmed = false
        var wifiSucceeds = true
        var btSucceeds = true
        var torchOn = false
        var torchFailure: Throwable? = null
        var locateResult: LocateResult = LocateResult.Coordinates(23.8103, 90.4125, "gps", 12f)
        var themeMode = LauncherThemeMode.CONSOLE
        var contactsGranted = true
        var appsList: List<InstalledApp> = listOf(
            InstalledApp("com.google.android.youtube", "YouTube", ".MainActivity", AppCategory.MEDIA),
            InstalledApp("com.android.chrome", "Chrome", ".MainActivity", AppCategory.TOOLS),
            InstalledApp("com.whatsapp", "WhatsApp", ".MainActivity", AppCategory.SOCIAL),
        )
        var contactsList: List<ContactEntry> = listOf(
            ContactEntry(1L, "k1", "Mom", phoneNumbers = listOf("+8801711000001"), isFavorite = true),
            ContactEntry(2L, "k2", "Alice", phoneNumbers = listOf("+8801711000002")),
            ContactEntry(3L, "k3", "NoPhone", phoneNumbers = emptyList()),
        )
        var callHandler: (String) -> CallResult = { query ->
            val match = contactsList.firstOrNull {
                it.displayName.contains(query, ignoreCase = true) && it.primaryNumber != null
            }
            when {
                !contactsGranted && query.any { it.isLetter() } -> CallResult.PermissionRequired
                match != null -> CallResult.Dialing(match.displayName, match.primaryNumber!!)
                query.any { it.isDigit() } -> CallResult.Dialing(query, query)
                else -> CallResult.NotFound(query)
            }
        }
        var openedPickerApps: List<InstalledApp> = emptyList()
        var openedPickerContacts: List<ContactEntry> = emptyList()
        var requestedContactsPendingTarget: String? = null
        val launchedApps = mutableListOf<InstalledApp>()

        override fun openAppMenu() { events += "openAppMenu" }
        override fun openWidgets() { events += "openWidgets" }
        override fun openNotificationShade() { events += "openNotificationShade" }
        override fun openUniversalSearch() { events += "openUniversalSearch" }
        override fun replayBootSequence() { events += "replayBootSequence" }
        override suspend fun setFocusMode(explicit: Boolean?): Boolean {
            focusMode = explicit ?: !focusMode
            events += "setFocusMode:$focusMode"
            return focusMode
        }
        override fun openContacts() { events += "openContacts" }
        override fun openSettings() { events += "openSettings" }
        override fun openKeyboardSetup() { events += "openKeyboardSetup" }
        override fun openShadeSetup() { events += "openShadeSetup" }
        override fun requestDefaultHomeRole() { events += "requestDefaultHomeRole" }
        override fun isLockScreenSupported(): Boolean = lockSupported
        override fun lockScreen(): Boolean {
            if (lockSucceeds) events += "lockScreen"
            return lockSucceeds
        }
        override fun openPowerMenu(): Boolean {
            if (powerSucceeds) events += "openPowerMenu"
            return powerSucceeds
        }
        override fun promptAccessibility(message: String) { events += "promptAccessibility:$message" }
        override fun openAccessibilitySettings() { events += "openAccessibilitySettings" }
        override fun toggleAppLockGuard(): Boolean {
            appLockArmed = !appLockArmed
            events += "toggleAppLock:$appLockArmed"
            return appLockArmed
        }
        override fun openWifiPanel(): Boolean {
            if (wifiSucceeds) events += "openWifiPanel"
            return wifiSucceeds
        }
        override fun openBluetoothPanel(): Boolean {
            if (btSucceeds) events += "openBluetoothPanel"
            return btSucceeds
        }
        override fun toggleTorch(explicit: Boolean?): Result<Boolean> {
            torchFailure?.let { return Result.failure(it) }
            torchOn = explicit ?: !torchOn
            events += "torch:$torchOn"
            return Result.success(torchOn)
        }
        override fun clearConsoleLog() {
            logs.clear()
            events += "clearConsoleLog"
        }
        override fun readLocation(): LocateResult = locateResult
        override fun requestLocationPermission() { events += "requestLocationPermission" }
        override suspend fun setThemeMode(mode: LauncherThemeMode) {
            themeMode = mode
            events += "setTheme:${mode.name}"
        }
        override fun deviceStatusSummary(): String = "Pixel | 15 (API 35) | BAT 88% | NET WIFI"
        override fun installedApps(): List<InstalledApp> = appsList
        override suspend fun launchApp(app: InstalledApp): Boolean {
            launchedApps += app
            events += "launchApp:${app.label}"
            appendLog("OPENED: ${app.label}")
            return true
        }
        override fun openAppPicker(apps: List<InstalledApp>) {
            openedPickerApps = apps
            events += "openAppPicker:${apps.size}"
        }
        override fun hasContactsPermission(): Boolean = contactsGranted
        override suspend fun loadContactsForPicker(): List<ContactEntry> = contactsList
        override fun openContactPicker(contacts: List<ContactEntry>) {
            openedPickerContacts = contacts
            events += "openContactPicker:${contacts.size}"
        }
        override suspend fun callByQuery(query: String): CallResult = callHandler(query)
        override fun requestContactsPermission(pendingTarget: String?) {
            requestedContactsPendingTarget = pendingTarget
            events += "requestContactsPermission:$pendingTarget"
        }
        override fun scheduleMacroSteps(macro: CommandMacroEntity, runner: suspend (String) -> Unit) {
            events += "macro:${macro.name}"
            runBlocking {
                val steps = macro.stepsSerialized.split(";").map { it.trim() }.filter { it.isNotEmpty() }
                steps.forEach { runner(it) }
            }
        }
        override fun appendLog(text: String, isCommand: Boolean, isError: Boolean) {
            logs += Triple(text, isCommand, isError)
        }
    }

    private val executor = CommandExecutor()

    @Test
    fun allBuiltInCommandsExecuteAndLogResults() = runBlocking {
        val cases = listOf(
            "help" to CommandExecutionKind.HELP,
            "apps" to CommandExecutionKind.OPENED_APP_MENU,
            "widgets" to CommandExecutionKind.OPENED_WIDGETS,
            "log" to CommandExecutionKind.OPENED_NOTIFICATION_SHADE,
            "notifications" to CommandExecutionKind.OPENED_NOTIFICATION_SHADE,
            "system log" to CommandExecutionKind.OPENED_NOTIFICATION_SHADE,
            "search" to CommandExecutionKind.OPENED_UNIVERSAL_SEARCH,
            "boot" to CommandExecutionKind.REPLAYED_BOOT,
            "focus" to CommandExecutionKind.TOGGLED_FOCUS_MODE,
            "focus on" to CommandExecutionKind.TOGGLED_FOCUS_MODE,
            "focus off" to CommandExecutionKind.TOGGLED_FOCUS_MODE,
            "contacts" to CommandExecutionKind.OPENED_CONTACTS,
            "settings" to CommandExecutionKind.OPENED_SETTINGS,
            "keyboard" to CommandExecutionKind.OPENED_KEYBOARD_SETUP,
            "shade setup" to CommandExecutionKind.OPENED_SHADE_SETUP,
            "shade" to CommandExecutionKind.OPENED_SHADE_SETUP,
            "overlay" to CommandExecutionKind.OPENED_SHADE_SETUP,
            "set home" to CommandExecutionKind.REQUESTED_DEFAULT_HOME,
            "default home" to CommandExecutionKind.REQUESTED_DEFAULT_HOME,
            "lock" to CommandExecutionKind.LOCKED_SCREEN,
            "lock apps" to CommandExecutionKind.TOGGLED_APP_LOCK,
            "lock_apps" to CommandExecutionKind.TOGGLED_APP_LOCK,
            "wifi" to CommandExecutionKind.OPENED_WIFI,
            "wi-fi" to CommandExecutionKind.OPENED_WIFI,
            "bluetooth" to CommandExecutionKind.OPENED_BLUETOOTH,
            "bt" to CommandExecutionKind.OPENED_BLUETOOTH,
            "torch" to CommandExecutionKind.TOGGLED_TORCH,
            "torch on" to CommandExecutionKind.TOGGLED_TORCH,
            "torch off" to CommandExecutionKind.TOGGLED_TORCH,
            "clear" to CommandExecutionKind.CLEARED,
            "locate me" to CommandExecutionKind.LOCATED,
            "locate" to CommandExecutionKind.LOCATED,
            "power" to CommandExecutionKind.OPENED_POWER_MENU,
            "enable power" to CommandExecutionKind.OPENED_ACCESSIBILITY_SETTINGS,
            "theme grid" to CommandExecutionKind.SWITCHED_THEME,
            "theme console" to CommandExecutionKind.SWITCHED_THEME,
            "status" to CommandExecutionKind.SHOWED_STATUS,
            "open" to CommandExecutionKind.OPENED_APP_PICKER,
            "call" to CommandExecutionKind.OPENED_CONTACT_PICKER,
        )

        cases.forEach { (cmd, expectedKind) ->
            val host = FakeHost()
            val result = executor.execute(cmd, host)
            assertEquals("Failed kind for '$cmd'", expectedKind, result.kind)
            assertFalse("Unexpected error for '$cmd': ${result.logMessage}", result.isError)
            assertTrue("Expected log entries for '$cmd'", host.logs.isNotEmpty())
        }
    }

    @Test
    fun leftListCommandTilesRouteThroughSameExecutor() = runBlocking {
        val seededTiles = listOf(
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

        seededTiles.forEach { tile ->
            val host = FakeHost()
            val res = executor.executeTile(tile, host)
            assertFalse("Tile '${tile.commandId}' failed unexpectedly", res.isError)
            assertTrue("Tile '${tile.commandId}' produced no log lines", host.logs.size >= 2)
            assertTrue("Missing echo line for '${tile.commandId}'", host.logs.first().second)
        }
    }

    @Test
    fun openAndDirectAppMatchingAndAppPickerWorkCleanly() = runBlocking {
        val host = FakeHost()

        // Bare "open" shows app picker
        val bareOpen = executor.execute("open", host)
        assertEquals(CommandExecutionKind.OPENED_APP_PICKER, bareOpen.kind)
        assertEquals(3, host.openedPickerApps.size)

        // "open youtube" launches YouTube directly
        val openYt = executor.execute("open youtube", host)
        assertEquals(CommandExecutionKind.LAUNCHED_APP, openYt.kind)
        assertEquals("com.google.android.youtube", host.launchedApps.last().packageName)

        // Direct app label without "open" prefix also launches Chrome
        val directChrome = executor.execute("chrome", host)
        assertEquals(CommandExecutionKind.LAUNCHED_APP, directChrome.kind)
        assertEquals("com.android.chrome", host.launchedApps.last().packageName)

        // Unknown app reports clear error
        val missing = executor.execute("open missingappxyz", host)
        assertEquals(CommandExecutionKind.ERROR, missing.kind)
        assertTrue(missing.isError)

        // Empty app list when running bare "open" errors gracefully
        val emptyHost = FakeHost().apply { appsList = emptyList() }
        val emptyOpen = executor.execute("open", emptyHost)
        assertTrue(emptyOpen.isError)
    }

    @Test
    fun callSupportsContactPickerPermissionPromptAndDialingByNameOrNumber() = runBlocking {
        // Without permission, bare "call" requests permission with empty pending target
        val deniedHost = FakeHost().apply { contactsGranted = false }
        val bareDenied = executor.execute("call", deniedHost)
        assertEquals(CommandExecutionKind.REQUESTED_PERMISSION, bareDenied.kind)
        assertEquals("", deniedHost.requestedContactsPendingTarget)

        // Without permission, "call mom" remembers pending target "mom"
        val momDenied = executor.execute("call mom", deniedHost)
        assertEquals(CommandExecutionKind.REQUESTED_PERMISSION, momDenied.kind)
        assertEquals("mom", deniedHost.requestedContactsPendingTarget)

        // Without permission, "call 12345" can still dial number directly
        val numDenied = executor.execute("call 12345", deniedHost)
        assertEquals(CommandExecutionKind.DIALED_CONTACT, numDenied.kind)

        // With permission, bare "call" excludes contacts with no phone numbers and opens picker
        val grantedHost = FakeHost().apply { contactsGranted = true }
        val pickerRes = executor.execute("call", grantedHost)
        assertEquals(CommandExecutionKind.OPENED_CONTACT_PICKER, pickerRes.kind)
        assertEquals(2, grantedHost.openedPickerContacts.size)

        // With permission, "call alice" dials Alice
        val dialRes = executor.execute("call alice", grantedHost)
        assertEquals(CommandExecutionKind.DIALED_CONTACT, dialRes.kind)
        assertTrue(dialRes.logMessage.contains("Alice"))
    }

    @Test
    fun failureAndFallbackBranchesLogErrorsSafely() = runBlocking {
        val host = FakeHost().apply {
            lockSupported = false
            powerSucceeds = false
            wifiSucceeds = false
            btSucceeds = false
            torchFailure = IllegalStateException("No camera flash")
            locateResult = LocateResult.PermissionRequired
        }

        assertEquals(CommandExecutionKind.LOCK_SCREEN_UNSUPPORTED, executor.execute("lock", host).kind)
        assertTrue(executor.execute("power", host).isError)
        assertTrue(host.events.any { it.startsWith("promptAccessibility:") })
        assertTrue(executor.execute("wifi", host).isError)
        assertTrue(executor.execute("bluetooth", host).isError)
        assertTrue(executor.execute("torch", host).isError)
        assertEquals(CommandExecutionKind.REQUESTED_PERMISSION, executor.execute("locate me", host).kind)
        assertTrue(host.events.contains("requestLocationPermission"))

        // Lock screen needing accessibility
        host.lockSupported = true
        host.lockSucceeds = false
        assertTrue(executor.execute("lock", host).isError)

        // Empty and unknown commands
        assertTrue(executor.execute("   ", host).isError)
        assertTrue(executor.execute("xyzzy_unknown_cmd", host).isError)
    }

    @Test
    fun customCommandsMacrosAndKeyboardSuggestionChipsExecuteDirectly() = runBlocking {
        val host = FakeHost()
        val customs = listOf(CustomCommandEntity("yt", "open youtube", 1L))
        val macros = listOf(CommandMacroEntity("night", "focus on; torch on; wifi", 1L))

        val aliasRes = executor.execute("yt", host, customCommands = customs, macros = macros)
        assertEquals(CommandExecutionKind.EXECUTED_CUSTOM_COMMAND, aliasRes.kind)
        assertEquals("YouTube", host.launchedApps.last().label)

        val macroRes = executor.execute("night", host, customCommands = customs, macros = macros)
        assertEquals(CommandExecutionKind.EXECUTED_MACRO, macroRes.kind)
        assertTrue(host.focusMode)
        assertTrue(host.torchOn)
        assertTrue(host.events.contains("openWifiPanel"))

        // Keyboard chips for empty input are immediately executable commands
        val defaultChips = executor.suggestionsFor(
            target = ConsoleInputTarget.CONSOLE_COMMAND,
            consoleInput = "",
            searchQuery = "",
            apps = host.appsList,
            contacts = host.contactsList,
            hasContactsPermission = true,
            customCommands = customs,
            macros = macros,
        )
        assertTrue(defaultChips.contains("open"))
        assertTrue(defaultChips.contains("call"))
        defaultChips.forEach { chip ->
            val chipRes = executor.execute(chip, host, customCommands = customs, macros = macros)
            assertFalse("Chip '$chip' errored unexpectedly", chipRes.isError)
        }

        // Prefix suggestions for "open w" and "call al"
        val openSuggestions = executor.suggestionsFor(
            target = ConsoleInputTarget.CONSOLE_COMMAND,
            consoleInput = "open w",
            searchQuery = "",
            apps = host.appsList,
            contacts = host.contactsList,
            hasContactsPermission = true,
            customCommands = customs,
            macros = macros,
        )
        assertEquals(listOf("open whatsapp"), openSuggestions)

        val callSuggestions = executor.suggestionsFor(
            target = ConsoleInputTarget.CONSOLE_COMMAND,
            consoleInput = "call al",
            searchQuery = "",
            apps = host.appsList,
            contacts = host.contactsList,
            hasContactsPermission = true,
            customCommands = customs,
            macros = macros,
        )
        assertEquals(listOf("call alice"), callSuggestions)
    }
}
