package com.ak.launcher.feature.keyboard

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardCapslock
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.RajdhaniFontFamily
import com.ak.launcher.core.model.SecondLanguage

/**
 * Unified transparent Compose keyboard shared between ak luncher's home screen and AkInputMethodService.
 */
@Composable
fun AkKeyboardDeck(
    state: KeyboardUiState,
    onAction: (KeyboardKeyAction) -> Unit,
    onHeightChange: (Int) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onTapFeedback: (isLongPress: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyHeight = state.keyHeightDp.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Transparent)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SuggestionAndControlBar(
            state = state,
            onAction = onAction,
            onTapFeedback = onTapFeedback,
        )

        if (state.toolsExpanded) {
            ToolsPanel(
                state = state,
                onAction = onAction,
                onHeightChange = onHeightChange,
                onVibrationToggle = onVibrationToggle,
                onTapFeedback = onTapFeedback,
            )
        }

        when (state.layer) {
            KeyboardLayer.EMOJI -> EmojiDeck(
                keyHeight = keyHeight,
                circleKeys = state.circleKeys,
                onAction = onAction,
                onTapFeedback = onTapFeedback,
            )
            KeyboardLayer.CLIPBOARD -> ClipboardDeck(
                state = state,
                keyHeight = keyHeight,
                onAction = onAction,
                onTapFeedback = onTapFeedback,
            )
            KeyboardLayer.ALPHA, KeyboardLayer.SYMBOLS -> {
                val (row1, row2, row3Letters) = if (state.layer == KeyboardLayer.SYMBOLS) {
                    Triple(
                        KeyboardLayouts.symbolsRow1,
                        KeyboardLayouts.symbolsRow2,
                        KeyboardLayouts.symbolsRow3Letters,
                    )
                } else {
                    KeyboardLayouts.rowsForLanguage(
                        language = state.activeSecondLanguage,
                        useSecondLanguage = state.usingSecondLanguage,
                    )
                }

                // Row 1: Q W E R T Y U I O P (1 2 3 4 5 6 7 8 9 0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    row1.forEach { key ->
                        val label = applyShiftCase(key.primary, state.shiftState, state.layer)
                        OutlinedKeyboardKey(
                            primary = label,
                            hint = key.hint,
                            height = keyHeight,
                            circle = state.circleKeys,
                            modifier = Modifier.weight(1f),
                            onTap = {
                                onTapFeedback(false)
                                onAction(KeyboardKeyAction.TextInput(label))
                            },
                            onLongPress = key.hint?.let { hintChar ->
                                {
                                    onTapFeedback(true)
                                    onAction(KeyboardKeyAction.TextInput(hintChar))
                                }
                            },
                        )
                    }
                }

                // Row 2: A S D F G H J K L (@ * + - : / # ( ))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.weight(0.45f))
                    row2.forEach { key ->
                        val label = applyShiftCase(key.primary, state.shiftState, state.layer)
                        OutlinedKeyboardKey(
                            primary = label,
                            hint = key.hint,
                            height = keyHeight,
                            circle = state.circleKeys,
                            modifier = Modifier.weight(1f),
                            onTap = {
                                onTapFeedback(false)
                                onAction(KeyboardKeyAction.TextInput(label))
                            },
                            onLongPress = key.hint?.let { hintChar ->
                                {
                                    onTapFeedback(true)
                                    onAction(KeyboardKeyAction.TextInput(hintChar))
                                }
                            },
                        )
                    }
                    Spacer(modifier = Modifier.weight(0.45f))
                }

                // Row 3: 123, Z X C V B N M ($ | ' , . ! &), delete
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedKeyboardKey(
                        primary = if (state.layer == KeyboardLayer.SYMBOLS) "ABC" else "123",
                        hint = if (state.shiftState == ShiftState.CAPS_LOCK) "CAPS" else if (state.shiftState == ShiftState.ONCE) "SHF" else null,
                        height = keyHeight,
                        circle = state.circleKeys,
                        active = state.layer == KeyboardLayer.SYMBOLS,
                        modifier = Modifier.weight(1.35f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.ToggleSymbols)
                        },
                        onLongPress = {
                            onTapFeedback(true)
                            onAction(KeyboardKeyAction.ToggleShift)
                        },
                    )

                    row3Letters.forEach { key ->
                        val label = applyShiftCase(key.primary, state.shiftState, state.layer)
                        OutlinedKeyboardKey(
                            primary = label,
                            hint = key.hint,
                            height = keyHeight,
                            circle = state.circleKeys,
                            modifier = Modifier.weight(1f),
                            onTap = {
                                onTapFeedback(false)
                                onAction(KeyboardKeyAction.TextInput(label))
                            },
                            onLongPress = key.hint?.let { hintChar ->
                                {
                                    onTapFeedback(true)
                                    onAction(KeyboardKeyAction.TextInput(hintChar))
                                }
                            },
                        )
                    }

                    OutlinedKeyboardKey(
                        primary = "DEL",
                        icon = Icons.AutoMirrored.Outlined.Backspace,
                        height = keyHeight,
                        circle = state.circleKeys,
                        modifier = Modifier.weight(1.35f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Backspace)
                        },
                        onLongPress = {
                            onTapFeedback(true)
                            onAction(KeyboardKeyAction.Backspace)
                        },
                    )
                }

                // Row 4: up, down, tools, wide space, ?, right, GO
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    OutlinedKeyboardKey(
                        primary = "UP",
                        icon = Icons.Outlined.KeyboardArrowUp,
                        height = keyHeight,
                        circle = state.circleKeys,
                        modifier = Modifier.weight(0.95f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Up)
                        },
                    )
                    OutlinedKeyboardKey(
                        primary = "DOWN",
                        icon = Icons.Outlined.KeyboardArrowDown,
                        height = keyHeight,
                        circle = state.circleKeys,
                        modifier = Modifier.weight(0.95f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Down)
                        },
                    )
                    OutlinedKeyboardKey(
                        primary = "TOOLS",
                        icon = Icons.Outlined.Build,
                        height = keyHeight,
                        circle = state.circleKeys,
                        active = state.toolsExpanded,
                        modifier = Modifier.weight(1.05f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.ToggleTools)
                        },
                    )

                    val langLabel = if (state.usingSecondLanguage && state.activeSecondLanguage != SecondLanguage.NONE) {
                        state.activeSecondLanguage.code
                    } else {
                        "EN"
                    }
                    OutlinedKeyboardKey(
                        primary = "SPACE",
                        hint = langLabel,
                        height = keyHeight,
                        circle = false,
                        modifier = Modifier.weight(2.85f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Space)
                        },
                        onLongPress = if (state.activeSecondLanguage != SecondLanguage.NONE) {
                            {
                                onTapFeedback(true)
                                onAction(KeyboardKeyAction.ToggleLanguage)
                            }
                        } else null,
                    )

                    OutlinedKeyboardKey(
                        primary = "?",
                        hint = "/",
                        height = keyHeight,
                        circle = state.circleKeys,
                        modifier = Modifier.weight(0.85f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.TextInput("?"))
                        },
                        onLongPress = {
                            onTapFeedback(true)
                            onAction(KeyboardKeyAction.TextInput("/"))
                        },
                    )
                    OutlinedKeyboardKey(
                        primary = "RIGHT",
                        icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        height = keyHeight,
                        circle = state.circleKeys,
                        modifier = Modifier.weight(0.95f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Right)
                        },
                    )
                    OutlinedKeyboardKey(
                        primary = state.goLabel,
                        height = keyHeight,
                        circle = state.circleKeys,
                        active = true,
                        modifier = Modifier.weight(1.35f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.Go)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionAndControlBar(
    state: KeyboardUiState,
    onAction: (KeyboardKeyAction) -> Unit,
    onTapFeedback: (Boolean) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shiftActive = state.shiftState != ShiftState.OFF

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Shift / Caps Lock quick key
        MiniUtilityChip(
            label = when (state.shiftState) {
                ShiftState.OFF -> "SHF"
                ShiftState.ONCE -> "SHF*"
                ShiftState.CAPS_LOCK -> "CAPS"
            },
            icon = if (state.shiftState == ShiftState.CAPS_LOCK) Icons.Outlined.KeyboardCapslock else null,
            active = shiftActive,
            onTap = {
                onTapFeedback(false)
                onAction(KeyboardKeyAction.ToggleShift)
            },
            onLongPress = {
                onTapFeedback(true)
                onAction(KeyboardKeyAction.ToggleCapsLock)
            },
        )

        if (state.activeSecondLanguage != SecondLanguage.NONE) {
            MiniUtilityChip(
                label = if (state.usingSecondLanguage) state.activeSecondLanguage.code else "EN",
                active = state.usingSecondLanguage,
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.ToggleLanguage)
                },
            )
        }

        // Suggestions or Password-mode privacy notice
        if (state.isSensitiveSession) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .border(0.8.dp, AkColors.LineSubtle, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = AkColors.SoftCyan,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "SENSITIVE INPUT // LEARNING OFF",
                    style = styles.consoleCaption,
                    color = AkColors.SoftCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.suggestions.isEmpty()) {
                    Text(
                        text = if (state.mode == KeyboardMode.HOME_CONSOLE) "CONSOLE READY" else "AK // IME",
                        style = styles.consoleCaption,
                        color = AkColors.TextMuted,
                    )
                } else {
                    state.suggestions.forEach { suggestion ->
                        MiniUtilityChip(
                            label = suggestion,
                            icon = if (state.mode == KeyboardMode.HOME_CONSOLE) {
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight
                            } else {
                                null
                            },
                            active = false,
                            onTap = {
                                onTapFeedback(false)
                                onAction(KeyboardKeyAction.PickSuggestion(suggestion))
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsPanel(
    state: KeyboardUiState,
    onAction: (KeyboardKeyAction) -> Unit,
    onHeightChange: (Int) -> Unit,
    onVibrationToggle: (Boolean) -> Unit,
    onTapFeedback: (Boolean) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AkColors.NavyTranslucent, shape)
            .border(1.dp, AkColors.Line, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MiniUtilityChip(
                label = "CAPS",
                icon = Icons.Outlined.KeyboardCapslock,
                active = state.shiftState == ShiftState.CAPS_LOCK,
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.ToggleCapsLock)
                },
            )
            MiniUtilityChip(
                label = "SYMBOLS",
                active = state.layer == KeyboardLayer.SYMBOLS,
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.ToggleSymbols)
                },
            )
            MiniUtilityChip(
                label = "EMOJI",
                icon = Icons.Outlined.EmojiEmotions,
                active = state.layer == KeyboardLayer.EMOJI,
                onTap = {
                    onTapFeedback(false)
                    val target = if (state.layer == KeyboardLayer.EMOJI) KeyboardLayer.ALPHA else KeyboardLayer.EMOJI
                    onAction(KeyboardKeyAction.SwitchLayer(target))
                },
            )
            MiniUtilityChip(
                label = "CLIP",
                icon = Icons.Outlined.ContentPaste,
                active = state.layer == KeyboardLayer.CLIPBOARD,
                onTap = {
                    onTapFeedback(false)
                    val target = if (state.layer == KeyboardLayer.CLIPBOARD) KeyboardLayer.ALPHA else KeyboardLayer.CLIPBOARD
                    onAction(KeyboardKeyAction.SwitchLayer(target))
                },
            )
            if (state.activeSecondLanguage != SecondLanguage.NONE) {
                MiniUtilityChip(
                    label = "LANG:${if (state.usingSecondLanguage) state.activeSecondLanguage.code else "EN"}",
                    icon = Icons.Outlined.Language,
                    active = state.usingSecondLanguage,
                    onTap = {
                        onTapFeedback(false)
                        onAction(KeyboardKeyAction.ToggleLanguage)
                    },
                )
            }
            MiniUtilityChip(
                label = if (state.vibrationEnabled) "VIB:ON" else "VIB:OFF",
                icon = Icons.Outlined.Vibration,
                active = state.vibrationEnabled,
                onTap = {
                    onTapFeedback(false)
                    onVibrationToggle(!state.vibrationEnabled)
                },
            )
            MiniUtilityChip(
                label = "SETUP",
                icon = Icons.Outlined.Settings,
                active = false,
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.OpenSetup)
                },
            )
        }

        // Height control strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "KEY HEIGHT: ${state.keyHeightDp}dp",
                style = styles.consoleCaption,
                color = AkColors.SoftCyan,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniUtilityChip(
                    label = "H-",
                    active = false,
                    onTap = {
                        onTapFeedback(false)
                        onHeightChange((state.keyHeightDp - 2).coerceIn(38, 60))
                    },
                )
                MiniUtilityChip(
                    label = "H+",
                    active = false,
                    onTap = {
                        onTapFeedback(false)
                        onHeightChange((state.keyHeightDp + 2).coerceIn(38, 60))
                    },
                )
            }
        }
    }
}

@Composable
private fun EmojiDeck(
    keyHeight: Dp,
    circleKeys: Boolean,
    onAction: (KeyboardKeyAction) -> Unit,
    onTapFeedback: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        KeyboardLayouts.emojis.chunked(8).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { emoji ->
                    OutlinedKeyboardKey(
                        primary = emoji,
                        height = keyHeight,
                        circle = circleKeys,
                        modifier = Modifier.weight(1f),
                        onTap = {
                            onTapFeedback(false)
                            onAction(KeyboardKeyAction.TextInput(emoji))
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedKeyboardKey(
                primary = "ABC",
                height = keyHeight,
                circle = false,
                active = true,
                modifier = Modifier.weight(1f),
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.SwitchLayer(KeyboardLayer.ALPHA))
                },
            )
            OutlinedKeyboardKey(
                primary = "DEL",
                icon = Icons.AutoMirrored.Outlined.Backspace,
                height = keyHeight,
                circle = false,
                modifier = Modifier.weight(1f),
                onTap = {
                    onTapFeedback(false)
                    onAction(KeyboardKeyAction.Backspace)
                },
            )
        }
    }
}

@Composable
private fun ClipboardDeck(
    state: KeyboardUiState,
    keyHeight: Dp,
    onAction: (KeyboardKeyAction) -> Unit,
    onTapFeedback: (Boolean) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(keyHeight * 4 + 12.dp)
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(1.dp, AkColors.Line, shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (state.isSensitiveSession) "CLIPBOARD // LOCKED" else "CLIPBOARD // LOCAL",
                style = styles.consoleCaption,
                color = if (state.isSensitiveSession) AkColors.Red else AkColors.Cyan,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!state.isSensitiveSession && state.clipboardItems.isNotEmpty()) {
                    MiniUtilityChip(
                        label = "PURGE",
                        icon = Icons.Outlined.DeleteSweep,
                        isRisky = true,
                        onTap = {
                            onTapFeedback(true)
                            onAction(KeyboardKeyAction.ClearClipboard)
                        },
                    )
                }
                MiniUtilityChip(
                    label = "ABC",
                    active = true,
                    onTap = {
                        onTapFeedback(false)
                        onAction(KeyboardKeyAction.SwitchLayer(KeyboardLayer.ALPHA))
                    },
                )
            }
        }

        if (state.isSensitiveSession) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = "Password input active. Clipboard logging & pasting suspended.",
                    style = styles.consoleLine,
                    color = AkColors.SoftCyan,
                )
            }
        } else if (state.clipboardItems.isEmpty()) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = "No recent non-sensitive clipboard items.",
                    style = styles.consoleLine,
                    color = AkColors.TextMuted,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(state.clipboardItems) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, AkColors.Line, RoundedCornerShape(6.dp))
                            .background(AkColors.NavyTranslucent, RoundedCornerShape(6.dp))
                            .combinedClickable(
                                onClick = {
                                    onTapFeedback(false)
                                    onAction(KeyboardKeyAction.PasteClipboard(item))
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = item,
                            style = styles.consoleLine,
                            color = AkColors.Text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OutlinedKeyboardKey(
    primary: String,
    height: Dp,
    circle: Boolean,
    modifier: Modifier = Modifier,
    hint: String? = null,
    icon: ImageVector? = null,
    active: Boolean = false,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val styles = LocalAkTextStyles.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val shape = if (circle) CircleShape else RoundedCornerShape(7.dp)

    val glowModifier = if (highlighted) {
        Modifier.drawBehind {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2.dp.toPx()
                    color = AkColors.Cyan.copy(alpha = 0.42f).toArgb()
                    maskFilter = BlurMaskFilter(7.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                if (circle) {
                    canvas.nativeCanvas.drawCircle(
                        size.width / 2f,
                        size.height / 2f,
                        size.minDimension / 2f,
                        paint,
                    )
                } else {
                    val r = 7.dp.toPx()
                    canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
                }
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .height(height)
            .then(glowModifier)
            .clip(shape)
            .background(Color.Transparent, shape)
            .border(
                width = if (highlighted) 1.2.dp else 0.9.dp,
                color = if (highlighted) AkColors.Cyan else AkColors.Line,
                shape = shape,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .padding(horizontal = 2.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = primary,
                tint = AkColors.Cyan,
                modifier = Modifier.size(17.dp),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = primary,
                    fontFamily = RajdhaniFontFamily,
                    fontSize = if (primary.length > 2) 12.sp else 16.sp,
                    lineHeight = if (primary.length > 2) 14.sp else 17.sp,
                    color = AkColors.Cyan,
                    maxLines = 1,
                )
                if (hint != null) {
                    Text(
                        text = hint,
                        style = styles.consoleCaption.copy(fontSize = 9.sp, lineHeight = 10.sp),
                        color = AkColors.SoftCyan,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiniUtilityChip(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    isRisky: Boolean = false,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
) {
    val styles = LocalAkTextStyles.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val highlighted = active || isPressed
    val borderColor = when {
        isRisky -> AkColors.Red
        highlighted -> AkColors.Cyan
        else -> AkColors.Line
    }
    val textColor = when {
        isRisky -> AkColors.Red
        highlighted -> AkColors.Cyan
        else -> AkColors.Text
    }
    val shape = RoundedCornerShape(6.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (highlighted) AkColors.NavyTranslucent else Color.Transparent, shape)
            .border(0.9.dp, borderColor, shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress,
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isRisky) AkColors.Red else AkColors.Cyan,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            style = styles.consoleCaption,
            color = textColor,
            maxLines = 1,
        )
    }
}

private fun applyShiftCase(
    label: String,
    shiftState: ShiftState,
    layer: KeyboardLayer,
): String {
    if (layer != KeyboardLayer.ALPHA || label.length != 1) return label
    return when (shiftState) {
        ShiftState.OFF -> label.lowercase()
        ShiftState.ONCE, ShiftState.CAPS_LOCK -> label.uppercase()
    }
}
