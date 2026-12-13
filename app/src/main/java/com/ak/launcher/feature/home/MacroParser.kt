package com.ak.launcher.feature.home

object MacroParser {
    fun parseSteps(raw: String): List<String> {
        return raw
            .split('\n', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun formatSteps(steps: List<String>): String {
        return steps.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    fun filterNonRecursiveSteps(macroName: String, steps: List<String>): List<String> {
        return steps.filterNot { step ->
            val lower = step.lowercase()
            lower == macroName.lowercase() || lower == "macro ${macroName.lowercase()}"
        }
    }
}
