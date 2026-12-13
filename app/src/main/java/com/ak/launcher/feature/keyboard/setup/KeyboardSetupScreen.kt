package com.ak.launcher.feature.keyboard.setup

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkKeyShape
import com.ak.launcher.core.designsystem.components.AkOutlinedKey
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.model.SecondLanguage
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeyboardSetupScreen(
    onBack: () -> Unit,
    viewModel: KeyboardSetupViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var testFieldText by remember { mutableStateOf("") }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemImeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AkWindowTitleBar(
            title = "AK // KEYBOARD SETUP",
            statusTag = if (uiState.isImeSelectedAsDefault) "ACTIVE IME" else "SETUP",
            active = uiState.isImeSelectedAsDefault,
            trailingActionIcon = Icons.AutoMirrored.Outlined.ArrowBack,
            onTrailingAction = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // System IME Activation
            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                active = !uiState.isImeSelectedAsDefault,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SYSTEM INPUT METHOD (OPTIONAL)",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    Text(
                        text = "Home console works immediately without system activation. Enable below to use ak luncher keyboard in other apps.",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    AkCommandRow(
                        command = "1. Enable ak luncher keyboard in Android Settings",
                        metaTag = if (uiState.isImeEnabledInSystem) "ENABLED" else "ENABLE",
                        leadingIcon = Icons.Outlined.Keyboard,
                        active = uiState.isImeEnabledInSystem,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            }
                        },
                    )
                    AkCommandRow(
                        command = "2. Switch active system keyboard",
                        metaTag = if (uiState.isImeSelectedAsDefault) "SELECTED" else "PICKER",
                        leadingIcon = Icons.Outlined.Tune,
                        active = uiState.isImeSelectedAsDefault,
                        onClick = {
                            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showInputMethodPicker()
                        },
                    )
                }
            }

            // Second Language Selection
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            tint = AkColors.Cyan,
                        )
                        Text(
                            text = "SECOND LANGUAGE LAYOUT",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SecondLanguage.entries.forEach { lang ->
                            AkOutlinedKey(
                                primaryLabel = lang.code,
                                secondaryLabel = lang.displayName,
                                keyShape = AkKeyShape.ROUNDED,
                                active = uiState.preferences.keyboardSecondLanguage == lang,
                                onClick = { viewModel.setSecondLanguage(lang) },
                            )
                        }
                    }
                }
            }

            // Key Height, Shape, Vibration, Learning
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "KEY HEIGHT: ${uiState.preferences.keyboardKeyHeightDp}dp",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    Slider(
                        value = uiState.preferences.keyboardKeyHeightDp.toFloat(),
                        onValueChange = { viewModel.setKeyHeightDp(it.roundToInt()) },
                        valueRange = 38f..60f,
                        colors = SliderDefaults.colors(
                            thumbColor = AkColors.Cyan,
                            activeTrackColor = AkColors.Cyan,
                            inactiveTrackColor = AkColors.Line,
                        ),
                    )

                    AkCommandRow(
                        command = "Key outline shape",
                        metaTag = if (uiState.preferences.keyboardCircleKeys) "CIRCLE" else "ROUNDED",
                        active = uiState.preferences.keyboardCircleKeys,
                        onClick = { viewModel.setCircleKeys(!uiState.preferences.keyboardCircleKeys) },
                    )
                    AkCommandRow(
                        command = "Keypress haptic vibration",
                        metaTag = if (uiState.preferences.keyboardVibrationEnabled) "ON" else "OFF",
                        leadingIcon = Icons.Outlined.Vibration,
                        active = uiState.preferences.keyboardVibrationEnabled,
                        onClick = { viewModel.setVibrationEnabled(!uiState.preferences.keyboardVibrationEnabled) },
                    )
                    AkCommandRow(
                        command = "On-device word learning (never passwords)",
                        metaTag = if (uiState.preferences.keyboardLearningEnabled) "ON" else "OFF",
                        active = uiState.preferences.keyboardLearningEnabled,
                        onClick = { viewModel.setLearningEnabled(!uiState.preferences.keyboardLearningEnabled) },
                    )
                    AkCommandRow(
                        command = "Purge learned words & clipboard cache",
                        metaTag = "CLEAR",
                        leadingIcon = Icons.Outlined.DeleteSweep,
                        isLockedOrRisky = true,
                        onClick = { viewModel.clearLocalKeyboardData() },
                    )
                }
            }

            // Live system IME test input
            AkFramedPanel(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SYSTEM IME SANDBOX FIELD",
                        style = styles.consoleCaption,
                        color = AkColors.SoftCyan,
                    )
                    AkSearchBox(
                        query = testFieldText,
                        onQueryChange = { testFieldText = it },
                        placeholder = "TAP HERE TO TEST SYSTEM KEYBOARD",
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
