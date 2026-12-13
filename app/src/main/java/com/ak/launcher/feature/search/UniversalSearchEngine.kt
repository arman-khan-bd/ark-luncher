package com.ak.launcher.feature.search

import com.ak.launcher.core.database.entity.CommandMacroEntity
import com.ak.launcher.core.database.entity.CustomCommandEntity
import com.ak.launcher.feature.appmenu.InstalledApp
import com.ak.launcher.feature.contacts.ContactEntry
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

sealed interface UniversalSearchResult {
    val id: String
    val title: String
    val subtitle: String
    val badge: String

    data class CalculatorResult(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        val valueText: String,
    ) : UniversalSearchResult {
        override val badge: String = "CALC"
    }

    data class AppResult(
        val app: InstalledApp,
    ) : UniversalSearchResult {
        override val id: String = "app_${app.packageName}"
        override val title: String = app.label
        override val subtitle: String = app.packageName
        override val badge: String = "APP"
    }

    data class ContactResult(
        val contact: ContactEntry,
    ) : UniversalSearchResult {
        override val id: String = "cnt_${contact.id}"
        override val title: String = contact.displayName
        override val subtitle: String = contact.primaryNumber ?: contact.emails.firstOrNull() ?: "NO NUMBER"
        override val badge: String = "CONTACT"
    }

    data class CommandResult(
        val commandText: String,
        override val subtitle: String,
        override val badge: String = "CMD",
    ) : UniversalSearchResult {
        override val id: String = "cmd_$commandText"
        override val title: String = commandText
    }

    data class MacroResult(
        val macro: CommandMacroEntity,
    ) : UniversalSearchResult {
        override val id: String = "macro_${macro.name}"
        override val title: String = macro.name
        override val subtitle: String = "Macro: ${macro.stepsSerialized.replace('\n', ';')}"
        override val badge: String = "MACRO"
    }

    data class NoteResult(
        val snippet: String,
    ) : UniversalSearchResult {
        override val id: String = "note_match"
        override val title: String = "Quick Note"
        override val subtitle: String = snippet
        override val badge: String = "NOTE"
    }

    data class SettingResult(
        val settingSection: String,
    ) : UniversalSearchResult {
        override val id: String = "set_$settingSection"
        override val title: String = settingSection
        override val subtitle: String = "Open in Advanced Settings"
        override val badge: String = "SYS"
    }
}

@Singleton
class UniversalSearchEngine @Inject constructor() {

    private val builtInCommands = listOf(
        "apps" to "Open App Menu",
        "widgets" to "Open Widgets Workspace",
        "log" to "Open System Log Panel",
        "contacts" to "Open Contacts Directory",
        "settings" to "Open Advanced Settings",
        "wifi" to "Open Wi-Fi System Panel",
        "bluetooth" to "Open Bluetooth Panel",
        "torch" to "Toggle Device Flashlight",
        "locate me" to "Read Location Coordinates",
        "power" to "Open Power Dialog",
        "focus" to "Toggle Focus Mode",
    )

    private val settingKeywords = listOf(
        "Theme & Wallpaper",
        "Accent Color & Glow",
        "Fonts & Text Size",
        "Animation Speed & Gauges",
        "Keyboard Shape & Height",
        "Command Macros",
        "Swipe Gestures & Double-Tap",
        "Focus Mode & Usage Gauge",
        "Icon Packs",
        "Permissions",
        "Theme Export / Import & Backup",
    )

    fun search(
        query: String,
        apps: List<InstalledApp>,
        contacts: List<ContactEntry>,
        customCommands: List<CustomCommandEntity>,
        macros: List<CommandMacroEntity>,
        quickNote: String,
    ): List<UniversalSearchResult> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        val results = mutableListOf<UniversalSearchResult>()

        evaluateMath(q)?.let { calcValue ->
            results.add(
                UniversalSearchResult.CalculatorResult(
                    id = "calc_$q",
                    title = "= $calcValue",
                    subtitle = "Expression: $q",
                    valueText = calcValue,
                ),
            )
        }

        apps.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }.take(8).forEach { results.add(UniversalSearchResult.AppResult(it)) }

        macros.filter { it.name.contains(q, ignoreCase = true) }
            .take(4)
            .forEach { results.add(UniversalSearchResult.MacroResult(it)) }

        customCommands.filter {
            it.trigger.contains(q, ignoreCase = true) || it.actionCommand.contains(q, ignoreCase = true)
        }.take(4).forEach {
            results.add(UniversalSearchResult.CommandResult(it.trigger, "Runs: ${it.actionCommand}", "ALIAS"))
        }

        builtInCommands.filter { (cmd, desc) ->
            cmd.contains(q, ignoreCase = true) || desc.contains(q, ignoreCase = true)
        }.take(5).forEach { (cmd, desc) ->
            results.add(UniversalSearchResult.CommandResult(cmd, desc))
        }

        contacts.filter {
            it.displayName.contains(q, ignoreCase = true) ||
                it.phoneNumbers.any { num -> num.contains(q, ignoreCase = true) }
        }.take(5).forEach { results.add(UniversalSearchResult.ContactResult(it)) }

        if (quickNote.isNotBlank() && quickNote.contains(q, ignoreCase = true)) {
            results.add(UniversalSearchResult.NoteResult(quickNote.trim()))
        }

        settingKeywords.filter { it.contains(q, ignoreCase = true) }
            .take(3)
            .forEach { results.add(UniversalSearchResult.SettingResult(it)) }

        return results
    }

    /**
     * Evaluates basic +, -, *, / arithmetic expressions safely without eval engines.
     */
    fun evaluateMath(raw: String): String? {
        val expr = raw.replace(" ", "")
        if (expr.isEmpty() || expr.none { it in setOf('+', '-', '*', '/') }) return null
        if (expr.any { !it.isDigit() && it !in setOf('+', '-', '*', '/', '.', '(', ')') }) return null

        return runCatching {
            val parser = SimpleMathParser(expr)
            val result = parser.parseExpression()
            if (!parser.isAtEnd() || result.isNaN() || result.isInfinite()) return null
            if (result % 1.0 == 0.0) {
                result.toLong().toString()
            } else {
                String.format(Locale.US, "%.4f", result).trimEnd('0').trimEnd('.')
            }
        }.getOrNull()
    }

    private class SimpleMathParser(private val s: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= s.length

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        if (d == 0.0) return Double.NaN
                        x /= d
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            val canBeUnary = pos == 0 || s[pos - 1] == '('
            if (canBeUnary && pos < s.length && s[pos] == '+') {
                pos++
                return parseFactor()
            }
            if (canBeUnary && pos < s.length && s[pos] == '-') {
                pos++
                return -parseFactor()
            }
            if (pos < s.length && s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos >= s.length || s[pos] != ')') error("Unmatched parenthesis")
                pos++
                return x
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) error("Unexpected token")
            return s.substring(start, pos).toDouble()
        }
    }
}
