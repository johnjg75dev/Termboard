package com.alphabitlabs.termboard.ime

import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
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
import com.alphabitlabs.termboard.MainActivity
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import com.alphabitlabs.termboard.di.ImeEntryPoint
import com.alphabitlabs.termboard.domain.model.KeyboardUiState
import com.alphabitlabs.termboard.layout.KeyCode
import com.alphabitlabs.termboard.ui.agent.AgentPanel
import com.alphabitlabs.termboard.ui.agent.AgentViewModel
import com.alphabitlabs.termboard.ui.keyboard.KeyboardEvent
import com.alphabitlabs.termboard.ui.keyboard.KeyboardMetrics
import com.alphabitlabs.termboard.ui.keyboard.KeyboardView
import com.alphabitlabs.termboard.ui.keyboard.KeyboardViewModel
import com.alphabitlabs.termboard.ui.keyboard.fontFamily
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
 *
 * ## Why the view-tree owners are installed on the window decor
 *
 * Compose does not resolve its recomposer from the view returned by
 * [onCreateInputView]: it walks up to the **root of the IME window** — the
 * soft-input dialog's decor view — and looks for a `ViewTreeLifecycleOwner`
 * there.  Tagging only the returned view left that lookup empty and the service
 * died with `IllegalStateException: ViewTreeLifecycleOwner not found` the first
 * time a text field was focused, so the keyboard never appeared (just a blinking
 * cursor) and the system eventually reported the IME as crashed.
 *
 * [installViewTreeOwners] therefore tags the whole window hierarchy: the decor
 * view, the content view and the Compose view itself, and re-asserts it every
 * time the view is attached or the window is shown (the framework builds a new
 * decor view for the IME window after it was hidden).
 */
class TermboardIME : InputMethodService(), LifecycleOwner, ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    companion object {
        /** Notification tap / action: hide the keyboard if it is up, show it if it is down. */
        const val ACTION_TOGGLE_KEYBOARD = "com.alphabitlabs.termboard.action.TOGGLE_KEYBOARD"
        const val ACTION_SHOW_KEYBOARD = "com.alphabitlabs.termboard.action.SHOW_KEYBOARD"
        const val ACTION_HIDE_KEYBOARD = "com.alphabitlabs.termboard.action.HIDE_KEYBOARD"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Mirrors the `notification` preference; the toggle lives in the IME so it can act directly. */
    private var notificationEnabled = false

    private val settings: SettingsRepository by lazy {
        EntryPointAccessors.fromApplication(applicationContext, ImeEntryPoint::class.java)
            .settingsRepository()
    }
    private val snippets: SnippetRepository by lazy {
        EntryPointAccessors.fromApplication(applicationContext, ImeEntryPoint::class.java)
            .snippetRepository()
    }

    private lateinit var viewModel: KeyboardViewModel
    private lateinit var agent: AgentViewModel
    private val handler = InputConnectionHandler()
    private val feedback by lazy { FeedbackHelper(this) }

    private var state by mutableStateOf(KeyboardUiState())

    /** The Compose host handed to the framework by [onCreateInputView]. */
    private var inputView: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        viewModel = KeyboardViewModel(settings, snippets)
        agent = AgentViewModel(settings)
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
                notificationEnabled = enabled
                refreshNotification(keyboardVisible = isInputViewShown)
            }
        }
        scope.launch { snippets.seedDefaultsIfEmpty() }
        Timber.d("TermboardIME created")
    }

    override fun onCreateInputView(): View {
        // Never hand the framework an empty keyboard: build the rows before the
        // first composition even when the preference collectors have not
        // delivered a snapshot yet.
        viewModel.rebuild()

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                TermboardTheme(darkTheme = state.theme.isDark) {
                    val configuration = LocalConfiguration.current
                    val landscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                    val chat by agent.chat.collectAsState()
                    val draft by agent.draft.collectAsState()
                    val inputActive by agent.inputActive.collectAsState()
                    val agentSettings by agent.settings.collectAsState()
                    val toolsConnected by agent.toolsConnected.collectAsState()

                    val panelVisible = state.agentEnabled && state.agentPanelOpen
                    val splitHeight = KeyboardMetrics.splitHeightDp(configuration)
                    val naturalHeight = KeyboardMetrics.heightDp(state, configuration)
                    // Landscape splits the window, so both halves get the same height.
                    val keyboardHeight =
                        if (panelVisible && landscape) splitHeight else null
                    val font = state.font.fontFamily()

                    val keys: @androidx.compose.runtime.Composable (Modifier) -> Unit = { modifier ->
                        KeyboardView(
                            state = state,
                            onKey = viewModel::onKey,
                            onLongPress = viewModel::onKeyLongPress,
                            onLongPressOption = viewModel::onLongPressOption,
                            onCycleLayout = viewModel::cycleLayout,
                            modifier = modifier,
                            heightOverride = keyboardHeight,
                        )
                    }
                    val panel: @androidx.compose.runtime.Composable (Modifier) -> Unit = { modifier ->
                        AgentPanel(
                            chat = chat,
                            draft = draft,
                            inputActive = inputActive,
                            settings = agentSettings,
                            toolsConnected = toolsConnected,
                            theme = state.theme,
                            fontFamily = font,
                            modifier = modifier,
                            onStartInput = agent::startInput,
                            onSend = agent::send,
                            onStop = agent::stop,
                            onApprove = agent::approve,
                            onDeny = agent::deny,
                            onClear = agent::clearChat,
                            onOpenSettings = ::openAgentSettings,
                            onClose = {
                                agent.stopInput()
                                viewModel.closeAgentPanel()
                            },
                        )
                    }

                    when {
                        // Landscape: the keyboard and the chat share the window width.
                        panelVisible && landscape -> Row(Modifier.fillMaxWidth().height(splitHeight)) {
                            Box(Modifier.weight(1f).fillMaxHeight()) { keys(Modifier) }
                            Box(Modifier.weight(1f).fillMaxHeight()) { panel(Modifier.fillMaxHeight()) }
                        }
                        // Portrait: the chat sits directly above the keys.
                        panelVisible -> Column(Modifier.fillMaxWidth()) {
                            panel(
                                Modifier
                                    .fillMaxWidth()
                                    .height(KeyboardMetrics.panelHeightDp(configuration, naturalHeight)),
                            )
                            keys(Modifier)
                        }
                        else -> keys(Modifier)
                    }
                }
            }
        }
        // The framework adds the returned view to its soft-input frame with
        // MATCH_PARENT/MATCH_PARENT parameters, which would stretch a Compose
        // root over the whole display. A wrapping FrameLayout that measures to
        // `wrap_content` keeps the IME window exactly as tall as the keyboard.
        val host = FrameLayout(this)
        host.addView(
            composeView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        inputView = composeView
        // Transparency for the keyboard-opacity setting: the IME window must be
        // translucent, otherwise its own background would hide the app behind a
        // faded keyboard.
        applyWindowTranslucency()
        installViewTreeOwners(host)
        host.addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = installViewTreeOwners(v)
                override fun onViewDetachedFromWindow(v: View) = Unit
            },
        )
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        Timber.d("onCreateInputView")
        return host
    }

    /**
     * Installs the lifecycle / ViewModel / saved-state owners on [anchor] and on
     * the IME window's decor view. Compose resolves the window recomposer from
     * the decor view, so this has to happen before the view is attached.
     */
    private fun installViewTreeOwners(anchor: View? = null) {
        val targets = listOfNotNull(anchor, inputView, window?.window?.decorView)
        targets.forEach { view ->
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeViewModelStoreOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
        }
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        // A new editor session never inherits latched Shift/Ctrl.
        if (!restarting) viewModel.resetTransientState()
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        installViewTreeOwners()
        viewModel.onEditorInputType(info.inputType)
        Timber.d("onStartInputView type=%d restarting=%s", info.inputType, restarting)
    }

    override fun onWindowShown() {
        super.onWindowShown()
        installViewTreeOwners()
        applyWindowTranslucency()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        refreshNotification(keyboardVisible = true)
    }

    override fun onWindowHidden() {
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        super.onWindowHidden()
        refreshNotification(keyboardVisible = false)
    }

    /**
     * Always offer the on-screen keyboard.
     *
     * The default implementation hides the IME whenever a hardware keyboard is
     * attached (emulators, tablets, Chromebooks, Termux users with a dock), which
     * looks exactly like "tapping a field does nothing". Termboard is a terminal
     * keyboard: the soft keyboard is the point, so it always wins.
     */
    /**
     * The notification's PendingIntents target this service, so the toggle works
     * even when nothing has focus: the service is already running whenever the
     * keyboard is enabled as the system IME.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_KEYBOARD -> toggleKeyboard()
            ACTION_SHOW_KEYBOARD -> showKeyboard()
            ACTION_HIDE_KEYBOARD -> requestHideSelf(0)
        }
        return START_NOT_STICKY
    }

    private fun toggleKeyboard() {
        if (isInputViewShown) requestHideSelf(0) else showKeyboard()
    }

    /**
     * Shows the keyboard. With an editor connected this is a normal self-show;
     * without one (remote support, a host app with no text field) there is nothing
     * for the IME to attach to, so the type pad is opened instead — it gives the
     * user a place to type and copy text from.
     */
    private fun showKeyboard() {
        if (currentInputConnection != null) {
            requestShowSelf(InputMethodManager.SHOW_IMPLICIT)
        } else {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra(MainActivity.EXTRA_OPEN_TYPEPAD, true),
            )
        }
    }

    private fun openAgentSettings() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_AGENT, true),
        )
    }

    private fun refreshNotification(keyboardVisible: Boolean) {
        if (notificationEnabled) {
            TermboardNotification.show(this, keyboardVisible)
        }
    }

    /**
     * Makes the IME window translucent so the opacity setting can fade the panel
     * instead of painting an opaque rectangle over the app.
     */
    private fun applyWindowTranslucency() {
        val window = window?.window ?: return
        window.setFormat(PixelFormat.TRANSLUCENT)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        @Suppress("DEPRECATION")
        window.setDimAmount(0f)
    }

    override fun onEvaluateInputViewShown(): Boolean = true

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onFinishInputView(finishingInput: Boolean) {
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        inputView = null
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        scope.cancel()
        store.clear()
        super.onDestroy()
    }

    /** True while the composer of the AI panel owns the keyboard's keys. */
    private fun composerOwnsKeys(): Boolean =
        agent.isInputActive() && viewModel.state.value.agentPanelOpen

    /**
     * Routes a key press to the AI composer instead of the app.
     *
     * This is what makes chatting possible from inside the IME: the panel's input
     * cannot be a normal text field (an IME cannot be its own input client), so the
     * keyboard keeps typing — just into the draft. Everything that is not typed
     * text is swallowed, so nothing leaks into the app behind the keyboard.
     */
    private fun routeToComposer(event: KeyboardEvent): Boolean {
        when (event) {
            is KeyboardEvent.CommitText -> agent.append(event.text)
            is KeyboardEvent.KeyPressed -> {
                val code = event.key.code
                when {
                    code == KeyCode.DELETE -> agent.backspace()
                    code == KeyCode.ENTER -> agent.send()
                    code == KeyCode.ESCAPE -> agent.stopInput()
                    code == KeyCode.SPACE -> agent.append(" ")
                    code in 0x20..0x2FF -> agent.append(String(Character.toChars(code)))
                    // Modifiers, arrows, layer switches: nothing to type here.
                    else -> return true
                }
            }
            else -> return false
        }
        feedback.onPress()
        return true
    }

    private fun handleEvent(event: KeyboardEvent) {
        if (composerOwnsKeys() && routeToComposer(event)) return
        when (event) {
            is KeyboardEvent.KeyPressed -> {
                feedback.onPress()
                val ic = currentInputConnection
                if (event.key.code == KeyCode.DELETE) {
                    handler.delete(ic)
                } else {
                    handler.sendKey(ic, event.key, event.modifiers)
                }
            }
            is KeyboardEvent.CommitText -> {
                feedback.onPress()
                handler.commitText(currentInputConnection, event.text)
            }
            KeyboardEvent.OpenAgentSettings -> openAgentSettings()
            KeyboardEvent.HideKeyboard -> requestHideSelf(0)
            KeyboardEvent.ShowImePicker -> {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        }
    }
}
