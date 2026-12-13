package com.ak.launcher.feature.keyboard

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Embedded home-screen wrapper around the unified [AkKeyboardDeck].
 */
@Composable
fun CustomKeyboardBar(
    state: KeyboardUiState,
    onAction: (KeyboardKeyAction) -> Unit,
    onHeightChange: (Int) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onTapFeedback: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    AkKeyboardDeck(
        state = state,
        onAction = onAction,
        onHeightChange = onHeightChange,
        onVibrationToggle = onVibrationToggle,
        onTapFeedback = onTapFeedback,
        modifier = modifier,
    )
}
