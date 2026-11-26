package de.paulmiro.alienkeyboard.ime

import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
import de.paulmiro.alienkeyboard.settings.Prefs
import java.util.concurrent.Executors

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
    private val renderExecutor = Executors.newSingleThreadExecutor()

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = Prefs(this)
        sender = MessageSender(this)
        controller = KeyboardController(prefs, this)
        prefs.registerListener(prefsListener)
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeViewModelStoreOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        refresh()
        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AlienImeService)
            setViewTreeViewModelStoreOwner(this@AlienImeService)
            setViewTreeSavedStateRegistryOwner(this@AlienImeService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(this@AlienImeService))
            setContent { KeyboardView(controller) }
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        refresh()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    }

    override fun onDestroy() {
        prefs.unregisterListener(prefsListener)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        renderExecutor.shutdown()
        super.onDestroy()
    }

    /** Glyph keyboards never need the fullscreen extract UI. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    private fun refresh() {
        val lexicon = LexiconStore.get(this, prefs.includeFanMade)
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

    // --- KeyboardController.Host ---

    override fun deleteInField() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) ic.commitText("", 1) else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    override fun enterInField() {
        val ei = currentInputEditorInfo
        val action = ei?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        val noEnterAction = (ei?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    override fun send(cells: List<Cell>, lines: List<List<DisplayCell>>, lexicon: Lexicon) {
        val ic = currentInputConnection
        val ei = currentInputEditorInfo
        renderExecutor.execute {
            val bitmap = MessageBitmap.render(lines, lexicon)
            window.window?.decorView?.post {
                when (sender.sendImage(bitmap, ic, ei)) {
                    MessageSender.Result.INSERTED -> controller.onSent()
                    MessageSender.Result.COPIED_TO_CLIPBOARD -> {
                        toast("This field doesn't accept images. The message was copied: paste it.")
                        controller.onSent()
                    }
                    MessageSender.Result.FAILED -> toast("Couldn't create the image.")
                }
                bitmap.recycle()
            }
        }
    }

    override fun sendAsText(cells: List<Cell>, lexicon: Lexicon) {
        val text = MessageSender.toXingyuText(cells, lexicon)
        if (currentInputConnection?.commitText(text, 1) == true) controller.onSent()
    }

    override fun switchKeyboard() {
        val switched = if (Build.VERSION.SDK_INT >= 28) switchToPreviousInputMethod() else false
        if (!switched) showKeyboardPicker()
    }

    override fun showKeyboardPicker() {
        getSystemService(InputMethodManager::class.java)?.showInputMethodPicker()
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
