package com.alphabitlabs.termboard.ime

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.di.ImeEntryPoint
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.ui.keyboard.KeyboardEvent
import com.alphabitlabs.termboard.ui.keyboard.KeyboardView
import com.alphabitlabs.termboard.ui.keyboard.KeyboardViewModel
import com.alphabitlabs.termboard.ui.theme.TermboardTheme
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * The Termboard input method.
 *
 * Differences vs. the old CodeBoard IME:
 *  - keys are Compose [KeyboardView] instead of a custom canvas View
 *  - state lives in [KeyboardViewModel] (testable, survives configuration changes)
 *  - a lifecycle-aware host allows Compose + ViewModel inside the IME window
 *  - the input view is inflated once and reused (no findViewById rebuilds)
 */
class TermboardIME : InputMethodService(), LifecycleOwner, ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val settings: SettingsRepository by lazy {
        EntryPointAccessors.fromApplication(applicationContext, ImeEntryPoint::class.java)
            .settingsRepository()
    }
    private val snippets: SnippetRepository by lazy {
        EntryPointAccessors.fromApplication(applicationContext, ImeEntryPoint::class.java)
            .snippetRepository()
    }

    private lateinit var viewModel: KeyboardViewModel
    private val handler = InputConnectionHandler()
    private val feedback by lazy { FeedbackHelper(this) }

    private var state by mutableStateOf(KeyboardUiState())

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        viewModel = KeyboardViewModel(settings, snippets)
        viewModel.clipboardReader = { ClipboardHelper.readPlainText(this) }
        scope.launch {
            settings.autoPairBrackets.collect { handler.autoPairBrackets = it }
        }
        scope.launch {
            settings.sound.collect { feedback.soundEnabled = it }
        }
        scope.launch {
            settings.vibrate.collect { feedback.vibrateEnabled = it }
        }
        scope.launch {
            settings.vibrateMs.collect { feedback.vibrateMs = it }
        }
        scope.launch {
            viewModel.state.collect { state = it }
        }
        scope.launch {
            viewModel.events.collect { event -> handleEvent(event) }
        }
        scope.launch {
            settings.notification.collect { enabled ->
                if (enabled) TermboardNotification.show(this@TermboardIME)
                else TermboardNotification.hide(this@TermboardIME)
            }
        }
        scope.launch { snippets.seedDefaultsIfEmpty() }
    }

    override fun onCreateInputView(): View {
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        val view = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(this@TermboardIME)
            setViewTreeViewModelStoreOwner(this@TermboardIME)
            setViewTreeSavedStateRegistryOwner(this@TermboardIME)
            setContent {
                TermboardTheme(darkTheme = state.theme.isDark) {
                    KeyboardView(
                        state = state,
                        onKey = viewModel::onKey,
                        onLongPress = viewModel::onKeyLongPress,
                        onLongPressOption = viewModel::onLongPressOption,
                    )
                }
            }
        }
        return view
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        info.imeOptions = info.imeOptions or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        viewModel.onEditorInputType(info.inputType)
        viewModel.rebuild()
        Timber.d("onStartInputView type=%d", info.inputType)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onFinishInputView(finishingInput: Boolean) {
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        scope.cancel()
        store.clear()
        super.onDestroy()
    }

    private fun handleEvent(event: KeyboardEvent) {
        when (event) {
            is KeyboardEvent.KeyPressed -> {
                feedback.onPress()
                val ic = currentInputConnection
                if (event.key.code == com.alphabitlabs.termboard.layout.KeyCode.DELETE) {
                    handler.delete(ic)
                } else {
                    handler.sendKey(ic, event.key, event.modifiers)
                }
            }
            is KeyboardEvent.CommitText -> {
                feedback.onPress()
                handler.commitText(currentInputConnection, event.text)
            }
            KeyboardEvent.HideKeyboard -> requestHideSelf(0)
            KeyboardEvent.ShowImePicker -> {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }
    }

}
