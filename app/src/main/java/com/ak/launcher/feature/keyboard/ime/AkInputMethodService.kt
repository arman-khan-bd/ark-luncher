package com.ak.launcher.feature.keyboard.ime

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ak.launcher.MainActivity
import com.ak.launcher.core.datastore.PreferencesManager
import com.ak.launcher.core.designsystem.AkLauncherTheme
import com.ak.launcher.core.model.LauncherThemeMode
import com.ak.launcher.feature.keyboard.AkHaptics
import com.ak.launcher.feature.keyboard.AkKeyboardDeck
import com.ak.launcher.feature.keyboard.KeyboardClipboardStore
import com.ak.launcher.feature.keyboard.KeyboardDictionaryRepository
import com.ak.launcher.feature.keyboard.KeyboardKeyAction
import com.ak.launcher.feature.keyboard.KeyboardLayer
import com.ak.launcher.feature.keyboard.KeyboardMode
import com.ak.launcher.feature.keyboard.KeyboardUiState
import com.ak.launcher.feature.keyboard.ShiftState
import com.ak.launcher.navigation.AkRoute
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface KeyboardServiceEntryPoint {
    fun preferencesManager(): PreferencesManager
    fun dictionaryRepository(): KeyboardDictionaryRepository
    fun clipboardStore(): KeyboardClipboardStore
    fun haptics(): AkHaptics
}

/**
 * System-wide InputMethodService hosting the unified Compose keyboard with full
 * LifecycleOwner, SavedStateRegistryOwner, and ViewModelStoreOwner integration.
 */
class AkInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private lateinit var preferencesManager: PreferencesManager
    private lateinit var dictionaryRepository: KeyboardDictionaryRepository
    private lateinit var clipboardStore: KeyboardClipboardStore
    private lateinit var haptics: AkHaptics

    private val uiState = MutableStateFlow(KeyboardUiState(mode = KeyboardMode.SYSTEM_IME))
    private val activePrefs = MutableStateFlow(com.ak.launcher.core.datastore.LauncherPreferences())
    private val currentWordBuffer = StringBuilder()
    private var learningEnabled: Boolean = true
    private var suggestionJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            KeyboardServiceEntryPoint::class.java,
        )
        preferencesManager = entryPoint.preferencesManager()
        dictionaryRepository = entryPoint.dictionaryRepository()
        clipboardStore = entryPoint.clipboardStore()
        haptics = entryPoint.haptics()

        serviceScope.launch {
            preferencesManager.preferencesFlow.collectLatest { prefs ->
                activePrefs.value = prefs
                learningEnabled = prefs.keyboardLearningEnabled
                uiState.value = uiState.value.copy(
                    activeSecondLanguage = prefs.keyboardSecondLanguage,
                    keyHeightDp = prefs.keyboardKeyHeightDp,
                    vibrationEnabled = prefs.keyboardVibrationEnabled,
                    circleKeys = prefs.themeMode == LauncherThemeMode.GRID || prefs.keyboardCircleKeys,
                )
            }
        }

        serviceScope.launch {
            clipboardStore.items.collectLatest { items ->
                val safeItems = if (uiState.value.isSensitiveSession) emptyList() else items
                uiState.value = uiState.value.copy(clipboardItems = safeItems)
            }
        }
    }

    override fun onCreateInputView(): View {
        window?.window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))

        val decorView = window?.window?.decorView
        decorView?.setViewTreeLifecycleOwner(this)
        decorView?.setViewTreeViewModelStoreOwner(this)
        decorView?.setViewTreeSavedStateRegistryOwner(this)

        if (lifecycleRegistry.currentState < Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AkInputMethodService)
            setViewTreeViewModelStoreOwner(this@AkInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@AkInputMethodService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val prefs by activePrefs.collectAsStateWithLifecycle()
                val state by uiState.collectAsStateWithLifecycle()

                AkLauncherTheme(preferences = prefs) {
                    AkKeyboardDeck(
                        state = state,
                        onAction = ::handleAction,
                        onHeightChange = { height ->
                            serviceScope.launch { preferencesManager.setKeyboardHeightDp(height) }
                        },
                        onVibrationToggle = { enabled ->
                            serviceScope.launch { preferencesManager.setKeyboardVibrationEnabled(enabled) }
                        },
                        onTapFeedback = { isLongPress ->
                            val enabled = uiState.value.vibrationEnabled
                            if (isLongPress) haptics.longPress(enabled) else haptics.tap(enabled)
                        },
                        modifier = Modifier.navigationBarsPadding(),
                    )
                }
            }
        }
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        applyEditorInfo(attribute)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        applyEditorInfo(info)
        if (!uiState.value.isSensitiveSession) {
            clipboardStore.refreshFromSystem(isSensitiveSession = false)
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        if (lifecycleRegistry.currentState < Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (lifecycleRegistry.currentState < Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        if (lifecycleRegistry.currentState >= Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
    }

    override fun onFinishInput() {
        super.onFinishInput()
        currentWordBuffer.clear()
        suggestionJob?.cancel()
        uiState.value = uiState.value.copy(
            suggestions = emptyList(),
            toolsExpanded = false,
            layer = KeyboardLayer.ALPHA,
        )
    }

    override fun onDestroy() {
        if (lifecycleRegistry.currentState >= Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState >= Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
        if (lifecycleRegistry.currentState >= Lifecycle.State.CREATED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun applyEditorInfo(info: EditorInfo?) {
        currentWordBuffer.clear()
        val isPassword = isPasswordInputType(info?.inputType ?: 0)
        val noPersonal = ((info?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0
        val goLabel = resolveImeGoLabel(info?.imeOptions ?: 0)

        uiState.value = uiState.value.copy(
            isPasswordInput = isPassword,
            noPersonalizedLearning = noPersonal,
            goLabel = goLabel,
            suggestions = emptyList(),
            clipboardItems = if (isPassword || noPersonal) emptyList() else clipboardStore.items.value,
        )
    }

    private fun handleAction(action: KeyboardKeyAction) {
        val ic = currentInputConnection
        val sensitive = uiState.value.isSensitiveSession

        when (action) {
            is KeyboardKeyAction.TextInput -> {
                ic?.commitText(action.text, 1)
                if (!sensitive && action.text.length == 1 && action.text[0].isLetterOrDigit()) {
                    currentWordBuffer.append(action.text)
                    refreshSuggestions()
                } else {
                    commitBufferedWordIfAllowed()
                }
                if (uiState.value.shiftState == ShiftState.ONCE) {
                    uiState.value = uiState.value.copy(shiftState = ShiftState.OFF)
                }
            }
            KeyboardKeyAction.Backspace -> {
                ic?.deleteSurroundingText(1, 0)
                if (!sensitive && currentWordBuffer.isNotEmpty()) {
                    currentWordBuffer.deleteCharAt(currentWordBuffer.lastIndex)
                    refreshSuggestions()
                }
            }
            KeyboardKeyAction.Space -> {
                commitBufferedWordIfAllowed()
                ic?.commitText(" ", 1)
            }
            KeyboardKeyAction.Up -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            KeyboardKeyAction.Down -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            KeyboardKeyAction.Right -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            KeyboardKeyAction.Go -> {
                commitBufferedWordIfAllowed()
                performGoOrEnter()
            }
            KeyboardKeyAction.ToggleShift -> {
                val next = when (uiState.value.shiftState) {
                    ShiftState.OFF -> ShiftState.ONCE
                    ShiftState.ONCE, ShiftState.CAPS_LOCK -> ShiftState.OFF
                }
                uiState.value = uiState.value.copy(shiftState = next)
            }
            KeyboardKeyAction.ToggleCapsLock -> {
                val next = if (uiState.value.shiftState == ShiftState.CAPS_LOCK) {
                    ShiftState.OFF
                } else {
                    ShiftState.CAPS_LOCK
                }
                uiState.value = uiState.value.copy(shiftState = next)
            }
            KeyboardKeyAction.ToggleSymbols -> {
                val nextLayer = if (uiState.value.layer == KeyboardLayer.SYMBOLS) {
                    KeyboardLayer.ALPHA
                } else {
                    KeyboardLayer.SYMBOLS
                }
                uiState.value = uiState.value.copy(layer = nextLayer)
            }
            KeyboardKeyAction.ToggleTools -> {
                val nextTools = !uiState.value.toolsExpanded
                if (nextTools && !sensitive) {
                    clipboardStore.refreshFromSystem(isSensitiveSession = false)
                }
                uiState.value = uiState.value.copy(toolsExpanded = nextTools)
            }
            KeyboardKeyAction.ToggleLanguage -> {
                uiState.value = uiState.value.copy(
                    usingSecondLanguage = !uiState.value.usingSecondLanguage,
                )
            }
            is KeyboardKeyAction.SwitchLayer -> {
                if (action.layer == KeyboardLayer.CLIPBOARD && !sensitive) {
                    clipboardStore.refreshFromSystem(isSensitiveSession = false)
                }
                uiState.value = uiState.value.copy(layer = action.layer)
            }
            is KeyboardKeyAction.PickSuggestion -> {
                if (sensitive) return
                if (currentWordBuffer.isNotEmpty()) {
                    ic?.deleteSurroundingText(currentWordBuffer.length, 0)
                }
                ic?.commitText("${action.suggestion} ", 1)
                val chosen = action.suggestion
                currentWordBuffer.clear()
                uiState.value = uiState.value.copy(suggestions = emptyList())
                serviceScope.launch {
                    dictionaryRepository.recordCommittedWord(
                        rawWord = chosen,
                        isSensitiveSession = false,
                        learningEnabled = learningEnabled,
                    )
                }
            }
            is KeyboardKeyAction.PasteClipboard -> {
                if (sensitive) return
                ic?.commitText(action.text, 1)
                uiState.value = uiState.value.copy(layer = KeyboardLayer.ALPHA)
            }
            KeyboardKeyAction.ClearClipboard -> clipboardStore.clearAll()
            KeyboardKeyAction.OpenSetup -> {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(MainActivity.EXTRA_OPEN_ROUTE, AkRoute.KeyboardSetup.route)
                }
                startActivity(intent)
            }
        }
    }

    private fun refreshSuggestions() {
        if (uiState.value.isSensitiveSession) {
            uiState.value = uiState.value.copy(suggestions = emptyList())
            return
        }
        val prefix = currentWordBuffer.toString()
        suggestionJob?.cancel()
        suggestionJob = serviceScope.launch {
            dictionaryRepository.suggestionsFor(
                prefix = prefix,
                mode = KeyboardMode.SYSTEM_IME,
                isSensitiveSession = uiState.value.isSensitiveSession,
                learningEnabled = learningEnabled,
            ).collectLatest { list ->
                uiState.value = uiState.value.copy(suggestions = list)
            }
        }
    }

    private fun commitBufferedWordIfAllowed() {
        val word = currentWordBuffer.toString()
        currentWordBuffer.clear()
        suggestionJob?.cancel()
        uiState.value = uiState.value.copy(suggestions = emptyList())

        if (uiState.value.isSensitiveSession || !learningEnabled || word.isBlank()) return
        serviceScope.launch {
            dictionaryRepository.recordCommittedWord(
                rawWord = word,
                isSensitiveSession = false,
                learningEnabled = learningEnabled,
            )
        }
    }

    private fun performGoOrEnter() {
        val ic = currentInputConnection ?: return
        val action = (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val handled = when (action) {
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_NEXT,
            EditorInfo.IME_ACTION_DONE,
            -> ic.performEditorAction(action)
            else -> false
        }
        if (!handled) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun isPasswordInputType(inputType: Int): Boolean {
        val clazz = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (clazz) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun resolveImeGoLabel(imeOptions: Int): String {
        return when (imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "SRCH"
            EditorInfo.IME_ACTION_SEND -> "SEND"
            EditorInfo.IME_ACTION_NEXT -> "NEXT"
            EditorInfo.IME_ACTION_DONE -> "DONE"
            else -> "GO"
        }
    }
}
