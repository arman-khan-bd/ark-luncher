package com.ak.launcher.feature.keyboard

import com.ak.launcher.core.model.SecondLanguage

enum class KeyboardMode {
    HOME_CONSOLE,
    SYSTEM_IME,
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK,
}

enum class KeyboardLayer {
    ALPHA,
    SYMBOLS,
    EMOJI,
    CLIPBOARD,
}

sealed interface KeyboardKeyAction {
    data class TextInput(val text: String) : KeyboardKeyAction
    data object Backspace : KeyboardKeyAction
    data object Space : KeyboardKeyAction
    data object Up : KeyboardKeyAction
    data object Down : KeyboardKeyAction
    data object Right : KeyboardKeyAction
    data object Go : KeyboardKeyAction
    data object ToggleShift : KeyboardKeyAction
    data object ToggleCapsLock : KeyboardKeyAction
    data object ToggleSymbols : KeyboardKeyAction
    data object ToggleTools : KeyboardKeyAction
    data object ToggleLanguage : KeyboardKeyAction
    data class SwitchLayer(val layer: KeyboardLayer) : KeyboardKeyAction
    data class PickSuggestion(val suggestion: String) : KeyboardKeyAction
    data class PasteClipboard(val text: String) : KeyboardKeyAction
    data object ClearClipboard : KeyboardKeyAction
    data object OpenSetup : KeyboardKeyAction
}

data class KeySpec(
    val id: String,
    val primary: String,
    val hint: String? = null,
    val weight: Float = 1f,
)

data class KeyboardUiState(
    val mode: KeyboardMode = KeyboardMode.HOME_CONSOLE,
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val toolsExpanded: Boolean = false,
    val activeSecondLanguage: SecondLanguage = SecondLanguage.SPANISH,
    val usingSecondLanguage: Boolean = false,
    val isPasswordInput: Boolean = false,
    val noPersonalizedLearning: Boolean = false,
    val goLabel: String = "GO",
    val keyHeightDp: Int = 46,
    val vibrationEnabled: Boolean = true,
    val circleKeys: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val clipboardItems: List<String> = emptyList(),
) {
    val isSensitiveSession: Boolean
        get() = isPasswordInput || noPersonalizedLearning
}
