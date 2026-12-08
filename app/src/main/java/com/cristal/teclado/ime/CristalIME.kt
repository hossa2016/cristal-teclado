package com.cristal.teclado.ime

import android.content.Intent
import android.hardware.Sensor
import android.media.AudioManager
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.icu.text.BreakIterator
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isUnspecified
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.cristal.teclado.MainActivity
import com.cristal.teclado.SettingsStore

/**
 * El servicio de teclado. Android lo llama cuando un campo de texto necesita teclado;
 * aquí convertimos las pulsaciones en texto y lo enviamos a la app.
 */
class CristalIME : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner,
    KeyActions, SensorEventListener {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private val state = KbState()
    private val predictors = HashMap<String, Predictor>()
    private val predictor: Predictor
        get() = state.settings.currentLayout.let { lang -> predictors.getOrPut(lang) { Predictor(this, lang) } }
    private var audio: AudioManager? = null
    private var sensorManager: SensorManager? = null
    private var lastShiftTap = 0L
    private var lastSpaceTime = 0L
    private var autoSpace = false
    private var privateField = false
    private var seenClear = -1L

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        audio = getSystemService(AUDIO_SERVICE) as? AudioManager
        state.settings = SettingsStore.load(this)
        state.recents = SettingsStore.loadRecents(this)
        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(this)
            decor.setViewTreeSavedStateRegistryOwner(this)
        }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@CristalIME)
            setViewTreeSavedStateRegistryOwner(this@CristalIME)
            setContent { KeyboardRoot(state, this@CristalIME) }
        }
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        state.settings = SettingsStore.load(this)
        val cleared = SettingsStore.clearedAt(this)
        if (seenClear != -1L && cleared != seenClear) {
            predictors.values.forEach { it.clearLearned() }
            predictors.clear()
        }
        seenClear = cleared
        state.panel = Panel.Keys
        state.toolbar = false
        state.preview = null

        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        state.layer = when (cls) {
            InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE ->
                if (state.settings.numberPad) Layer.Pad else Layer.Num
            InputType.TYPE_CLASS_DATETIME -> Layer.Num
            else -> Layer.Abc
        }
        // En contraseñas no sugerimos ni aprendemos nada.
        privateField = cls == InputType.TYPE_CLASS_TEXT && variation in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        ) || (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)

        if (state.shift != ShiftMode.Lock) state.shift = ShiftMode.Off
        autoSpace = false
        updateShift()
        updateSuggestions()

        sensorManager?.let { sm ->
            sm.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        sensorManager?.unregisterListener(this)
        state.preview = null
        predictors.values.forEach { it.save() }
    }

    override fun onDestroy() {
        predictors.values.forEach { it.save() }
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        updateShift()
        updateSuggestions()
    }

    /* ---------------- ayudas ---------------- */

    private fun ic(): InputConnection? = currentInputConnection

    private fun before(n: Int = 64): String = ic()?.getTextBeforeCursor(n, 0)?.toString() ?: ""

    private fun currentWord(): String = Predictor.WORD_END.find(before())?.value ?: ""

    private fun previousWord(cur: String): String = Predictor.lastWord(before().dropLast(cur.length))

    private fun updateShift() {
        if (state.shift == ShiftMode.Lock) return
        val ic = ic() ?: return
        val ei = currentInputEditorInfo ?: return
        val caps = state.settings.autoCaps && ei.inputType != InputType.TYPE_NULL &&
            ic.getCursorCapsMode(ei.inputType) != 0
        state.shift = if (caps) ShiftMode.Once else ShiftMode.Off
    }

    private fun updateSuggestions() {
        state.suggestions = if (privateField || !state.settings.suggestions) emptyList()
        else predictor.suggest(before(), state.shift != ShiftMode.Off)
    }

    /* ---------------- acciones de las teclas ---------------- */

    override fun onText(text: String) {
        val ic = ic() ?: return
        if (text in PUNCTUATION) {
            val prev = before(1)
            val removedSpace = autoSpace && prev == " "
            if (removedSpace) ic.deleteSurroundingText(1, 0)
            val afterLetter = removedSpace || prev.firstOrNull()?.isLetter() == true
            ic.commitText(if (afterLetter) "$text " else text, 1)
            autoSpace = afterLetter
        } else {
            ic.commitText(text, 1)
            autoSpace = false
        }
        if (state.shift == ShiftMode.Once) state.shift = ShiftMode.Off
    }

    override fun onSpace() {
        val ic = ic() ?: return
        val now = SystemClock.uptimeMillis()
        val b = before(3)
        // Doble espacio = punto y espacio.
        if (state.settings.doubleSpace && now - lastSpaceTime < 450 && b.length >= 2 && b.last() == ' ' && b[b.length - 2].isLetterOrDigit()) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceTime = 0
            autoSpace = true
            return
        }
        val word = currentWord()
        ic.beginBatchEdit()
        if (word.isNotEmpty() && !privateField) {
            val prev = previousWord(word)
            val fix = if (state.settings.autocorrect) predictor.correction(word) else null
            if (fix != null) {
                ic.deleteSurroundingText(word.length, 0)
                ic.commitText(fix, 1)
            }
            if (state.settings.learn) predictor.learn(prev, fix ?: word)
        }
        ic.commitText(" ", 1)
        ic.endBatchEdit()
        lastSpaceTime = now
        autoSpace = false
    }

    override fun onSuggestion(word: String) {
        val ic = ic() ?: return
        val cur = currentWord()
        ic.beginBatchEdit()
        if (cur.isNotEmpty()) ic.deleteSurroundingText(cur.length, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        if (!privateField && state.settings.learn) predictor.learn(previousWord(cur), word)
        autoSpace = true
    }

    override fun onDelete() {
        val ic = ic() ?: return
        autoSpace = false
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val b = before(16)
        if (b.isEmpty()) {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            return
        }
        // Borra un carácter visible completo (emojis compuestos incluidos).
        val it = BreakIterator.getCharacterInstance()
        it.setText(b)
        val start = it.preceding(b.length).takeIf { p -> p != BreakIterator.DONE } ?: (b.length - 1)
        ic.deleteSurroundingText((b.length - start).coerceAtLeast(1), 0)
    }

    override fun onEnter() {
        val ic = ic() ?: return
        val ei = currentInputEditorInfo
        val action = (ei?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val noAction = ((ei?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        if (!noAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
        autoSpace = false
    }

    override fun onShift() {
        val now = SystemClock.uptimeMillis()
        state.shift = when {
            now - lastShiftTap < 300 -> ShiftMode.Lock
            state.shift == ShiftMode.Off -> ShiftMode.Once
            else -> ShiftMode.Off
        }
        lastShiftTap = now
        updateSuggestions()
    }

    override fun onEmoji(emoji: String) {
        ic()?.commitText(emoji, 1)
        autoSpace = false
        val list = (listOf(emoji) + state.recents.filter { it != emoji }).take(32)
        state.recents = list
        SettingsStore.saveRecents(this, list)
    }

    override fun openSettings() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun hideKeyboard() {
        requestHideSelf(0)
    }

    override fun showPicker() {
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    override fun nextLayout() {
        val s = state.settings
        val i = s.layouts.indexOf(s.currentLayout)
        val next = s.layouts[(i + 1).mod(s.layouts.size)]
        val n = s.copy(currentLayout = next)
        state.settings = n
        SettingsStore.save(this, n)
        updateSuggestions()
    }

    override fun setMode(mode: String) {
        val n = state.settings.copy(mode = mode)
        state.settings = n
        SettingsStore.save(this, n)
    }

    override fun moveCursor(steps: Int) {
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    override fun click(action: KeyAction) {
        if (!state.settings.sound) return
        val fx = when (action) {
            KeyAction.Delete -> AudioManager.FX_KEYPRESS_DELETE
            KeyAction.Space -> AudioManager.FX_KEYPRESS_SPACEBAR
            KeyAction.Enter -> AudioManager.FX_KEYPRESS_RETURN
            else -> AudioManager.FX_KEYPRESS_STANDARD
        }
        audio?.playSoundEffect(fx, 0.6f)
    }

    /* ---------------- luz que sigue la inclinación del teléfono ---------------- */

    override fun onSensorChanged(event: SensorEvent) {
        val size = state.rootSize
        if (size.width == 0) return
        val tx = size.width * (0.5f - event.values[0] / SensorManager.GRAVITY_EARTH * 0.8f)
        val ty = size.height * (0.15f + event.values[1] / SensorManager.GRAVITY_EARTH * 0.5f)
        val cur = state.light.value
        state.light.value = if (cur.isUnspecified) Offset(tx, ty)
        else Offset(cur.x + (tx - cur.x) * 0.15f, cur.y + (ty - cur.y) * 0.15f)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private val PUNCTUATION = setOf(".", ",", "?", "!", ";", ":")
    }
}
