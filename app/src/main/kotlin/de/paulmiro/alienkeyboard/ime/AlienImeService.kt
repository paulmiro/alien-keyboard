package de.paulmiro.alienkeyboard.ime

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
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
import de.paulmiro.alienkeyboard.core.data.Lexicon
import de.paulmiro.alienkeyboard.core.message.Cell
import de.paulmiro.alienkeyboard.core.message.DisplayCell
import de.paulmiro.alienkeyboard.core.spoiler.SpoilerPolicy
import de.paulmiro.alienkeyboard.data.LexiconStore
import de.paulmiro.alienkeyboard.ime.ui.KeyboardView
import de.paulmiro.alienkeyboard.output.MessageSender
import de.paulmiro.alienkeyboard.render.MessageBitmap
import de.paulmiro.alienkeyboard.render.Palette
import de.paulmiro.alienkeyboard.settings.Prefs
import de.paulmiro.alienkeyboard.util.ErrorLog
import de.paulmiro.alienkeyboard.util.guard
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The input method. Every callback from the system and every action that touches the target app is
 * wrapped in [guard]: an error is recorded in the [ErrorLog] and the keyboard keeps working.
 */
class AlienImeService : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner,
    KeyboardController.Host {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var prefs: Prefs
    private lateinit var controller: KeyboardController
    private lateinit var sender: MessageSender
    private var renderExecutor: ExecutorService? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var destroyed = false
    private var sending = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    override fun onCreate() {
        super.onCreate()
        ErrorLog.init(this)
        prefs = Prefs(this)
        sender = MessageSender(this)
        controller = KeyboardController(prefs, this)
        guard("ime onCreate") {
            savedStateController.performRestore(null)
            moveTo(Lifecycle.State.CREATED)
            prefs.registerListener(prefsListener)
            renderExecutor = Executors.newSingleThreadExecutor()
        }
    }

    override fun onCreateInputView(): View = guard("create input view", null) {
        window.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        refresh()
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@AlienImeService))
            setContent { KeyboardView(controller) }
        }
        GuardedFrame(this).apply {
            setViewTreeLifecycleOwner(this@AlienImeService)
            setViewTreeViewModelStoreOwner(this@AlienImeService)
            setViewTreeSavedStateRegistryOwner(this@AlienImeService)
            addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        }
    } ?: fallbackView()

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        guard("start input view") { super.onStartInputView(editorInfo, restarting) }
        refresh()
        moveTo(Lifecycle.State.RESUMED)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        guard("finish input view") { super.onFinishInputView(finishingInput) }
        moveTo(Lifecycle.State.STARTED)
    }

    override fun onDestroy() {
        destroyed = true
        guard("ime onDestroy") {
            prefs.unregisterListener(prefsListener)
            mainHandler.removeCallbacksAndMessages(null)
            moveTo(Lifecycle.State.DESTROYED)
            store.clear()
            renderExecutor?.shutdownNow()
            renderExecutor = null
        }
        super.onDestroy()
    }

    /** Glyph keyboards never need the fullscreen extract UI. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    /** Moves the lifecycle without ever going back from DESTROYED or skipping an illegal step. */
    private fun moveTo(target: Lifecycle.State) = guard("lifecycle → $target") {
        val current = lifecycleRegistry.currentState
        if (current == target || current == Lifecycle.State.DESTROYED) return@guard
        if (target == Lifecycle.State.DESTROYED && current == Lifecycle.State.INITIALIZED) return@guard
        lifecycleRegistry.currentState = target
    }

    private fun refresh() = guard("refresh") {
        if (destroyed || !::controller.isInitialized) return@guard
        val lexicon = try {
            LexiconStore.get(this, prefs.includeFanMade)
        } catch (e: Throwable) {
            ErrorLog.record("loading glyph data", e)
            controller.loadFailed()
            return@guard
        }
        controller.load(
            lexicon,
            KeyboardConfig(
                spoiler = SpoilerPolicy(prefs.spoilerMode),
                lineWidth = prefs.lineWidth,
                keysPerRow = prefs.keysPerRow,
                haptics = prefs.haptics,
            ),
        )
    }

    /** Shown instead of the keyboard if it can't be created; offers switching back to another keyboard. */
    private fun fallbackView(): View = TextView(this).apply {
        text = "Alien Keyboard couldn't start. Tap to switch keyboards."
        gravity = Gravity.CENTER
        setTextColor(Palette.STROKE_ARGB)
        setBackgroundColor(Palette.BACKGROUND_ARGB)
        minHeight = (160 * resources.displayMetrics.density).toInt()
        setOnClickListener { showKeyboardPicker() }
    }

    // --- KeyboardController.Host ---

    override fun deleteInField() = guard("delete in field") {
        val ic = currentInputConnection ?: return@guard
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    override fun enterInField() = guard("enter in field") {
        val ei = currentInputEditorInfo
        val action = ei?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = (ei?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    override fun send(cells: List<Cell>, lines: List<List<DisplayCell>>, lexicon: Lexicon) = guard("send") {
        if (sending) return@guard
        val executor = renderExecutor ?: return@guard
        val ic = currentInputConnection
        val ei = currentInputEditorInfo
        sending = true
        try {
            executor.execute {
                val bitmap = guard("render message", null) { MessageBitmap.render(lines, lexicon) }
                mainHandler.post {
                    sending = false
                    if (destroyed) {
                        bitmap?.recycle()
                        return@post
                    }
                    val result = if (bitmap == null) MessageSender.Result.FAILED
                    else guard("send image", MessageSender.Result.FAILED) { sender.sendImage(bitmap, ic, ei) }
                    guard("after send") {
                        when (result) {
                            MessageSender.Result.INSERTED -> controller.onSent()
                            MessageSender.Result.COPIED_TO_CLIPBOARD -> {
                                toast("This field doesn't accept images. The message was copied: paste it.")
                                controller.onSent()
                            }
                            MessageSender.Result.FAILED -> toast("Couldn't create the image.")
                        }
                    }
                    guard("recycle") { bitmap?.recycle() }
                }
            }
        } catch (e: Throwable) {
            sending = false
            throw e
        }
    }

    override fun sendAsText(cells: List<Cell>, lexicon: Lexicon) = guard("send as text") {
        val text = MessageSender.toXingyuText(cells, lexicon)
        if (currentInputConnection?.commitText(text, 1) == true) controller.onSent()
    }

    override fun showKeyboardPicker() = guard("keyboard picker") {
        val imm = getSystemService(InputMethodManager::class.java) ?: return@guard
        // Posted, so the picker opens after the current touch has been handled completely.
        mainHandler.post { guard("show keyboard picker") { if (!destroyed) imm.showInputMethodPicker() } }
    }

    private fun toast(text: String) = guard("toast") { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }
}

/**
 * Hosts the keyboard UI and records errors from touch handling and drawing instead of crashing
 * the keyboard (and with it the app the user is typing in).
 */
@SuppressLint("ViewConstructor")
private class GuardedFrame(context: Context) : FrameLayout(context) {
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = guard("touch", true) { super.dispatchTouchEvent(ev) }
    override fun dispatchDraw(canvas: Canvas) = guard("draw") { super.dispatchDraw(canvas) }
}
