package com.cristal.teclado

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.geometry.Offset
import com.cristal.teclado.ime.KbState
import com.cristal.teclado.ime.KeyAction
import com.cristal.teclado.ime.KeyActions
import com.cristal.teclado.ime.KeyboardRoot
import com.cristal.teclado.ime.Predictor
import com.cristal.teclado.ime.ShiftMode
import kotlin.math.sin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SettingsApp() }
    }
}

private enum class Screen(val title: String) {
    Home("Cristal"),
    Design("Diseño del teclado"),
    Languages("Idiomas y teclados"),
    Preferences("Preferencias"),
    Correction("Corrección de texto"),
    Theme("Tema"),
    About("Acerca de"),
}

private fun isEnabled(ctx: Context): Boolean {
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    return imm.enabledInputMethodList.any { it.packageName == ctx.packageName }
}

private fun isSelected(ctx: Context): Boolean =
    Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.startsWith(ctx.packageName) == true

@Composable
fun SettingsApp() {
    val ctx = LocalContext.current
    var s by remember { mutableStateOf(SettingsStore.load(ctx)) }
    var screen by remember { mutableStateOf(Screen.Home) }
    var enabled by remember { mutableStateOf(isEnabled(ctx)) }
    var selected by remember { mutableStateOf(isSelected(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            enabled = isEnabled(ctx)
            selected = isSelected(ctx)
            delay(1000)
        }
    }
    val update: (KbSettings) -> Unit = { n ->
        s = n
        SettingsStore.save(ctx, n)
    }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    val light = s.light
    val ink = inkOf(s)
    val scheme = if (light) lightColorScheme(primary = Color(0xFF3C78FF))
    else darkColorScheme(primary = Color(0xFF8FB2FF), onPrimary = Color(0xFF0D1730))

    MaterialTheme(colorScheme = scheme) {
        Box(Modifier.fillMaxSize()) {
            GlassBackground(s.copy(blur = s.blur + 30f), Modifier.fillMaxSize())
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
            ) {
                if (screen == Screen.Home) {
                    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
                        Text("Cristal", color = ink, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                        Text("Ajustes del teclado", color = ink.copy(alpha = 0.7f), fontSize = 16.sp)
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { screen = Screen.Home }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás", tint = ink)
                        }
                        Text(screen.title, color = ink, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (screen) {
                        Screen.Home -> HomeScreen(s, ink, enabled, selected) { screen = it }
                        Screen.Design -> DesignScreen(s, ink, update)
                        Screen.Languages -> LanguagesScreen(s, ink, update)
                        Screen.Preferences -> PreferencesScreen(s, ink, update)
                        Screen.Correction -> CorrectionScreen(s, ink, update)
                        Screen.Theme -> ThemeScreen(s, ink, update)
                        Screen.About -> AboutScreen(s, ink)
                    }
                    Spacer(Modifier.height(24.dp))
                }
                if (screen != Screen.Home && screen != Screen.About && screen != Screen.Correction) {
                    LivePreview(s, update)
                }
            }
        }
    }
}

/* ---------------- pantallas ---------------- */

@Composable
private fun HomeScreen(s: KbSettings, ink: Color, enabled: Boolean, selected: Boolean, go: (Screen) -> Unit) {
    val ctx = LocalContext.current
    if (!enabled || !selected) {
        Card(s) {
            Text("Primeros pasos", color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Step(1, "Activa Cristal", "Enciéndelo en la lista de teclados.", enabled, ink) {
                ctx.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Step(2, "Elígelo como teclado", "Selecciona Cristal en el selector.", selected, ink) {
                (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        }
    }
    Card(s, padded = false) {
        NavRow(Icons.Filled.Create, "Diseño del teclado",
            "${(KEY_STYLES.firstOrNull { it.id == s.keyStyle } ?: KEY_STYLES[0]).name} · ${ACCENT_COLORS.getOrElse(s.accent) { ACCENT_COLORS[0] }.first}",
            ink) { go(Screen.Design) }
        NavRow(Icons.AutoMirrored.Filled.List, "Idiomas y teclados",
            s.layouts.joinToString(", ") { layoutById(it).name }, ink) { go(Screen.Languages) }
        NavRow(Icons.Filled.Settings, "Preferencias", "Fila de números, altura, sonido, vibración", ink) { go(Screen.Preferences) }
        NavRow(Icons.Filled.Edit, "Corrección de texto", "Sugerencias, autocorrección, mayúsculas", ink) { go(Screen.Correction) }
        NavRow(Icons.Filled.Star, "Tema", (PRESETS.firstOrNull { it.id == s.presetId } ?: PRESETS[0]).name, ink) { go(Screen.Theme) }
        NavRow(Icons.Filled.Info, "Acerca de", "Versión y privacidad", ink) { go(Screen.About) }
    }
    TestField(s, ink)
}

@Composable
private fun DesignScreen(s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    Section("Estilo de las teclas", s, ink) {
        KEY_STYLES.forEach { st ->
            val on = st.id == s.keyStyle
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { update(s.copy(keyStyle = st.id)) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StyleSample(st.id, s, ink)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(st.name, color = ink, fontSize = 16.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
                    Text(st.description, color = ink.copy(alpha = 0.65f), fontSize = 13.sp)
                }
                RadioButton(selected = on, onClick = { update(s.copy(keyStyle = st.id)) })
            }
        }
    }
    Section("Color de acento", s, ink) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ACCENT_COLORS.forEachIndexed { i, (name, c) ->
                val on = i == s.accent
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(c)
                            .border(if (on) 3.dp else 0.dp, ink, CircleShape)
                            .clickable { update(s.copy(accent = i)) },
                        contentAlignment = Alignment.Center,
                    ) { if (on) Text("✓", color = Color.White, fontWeight = FontWeight.Bold) }
                    Text(name, color = ink.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
    Section("Modo", s, ink) {
        val modes = listOf("normal", "left", "right")
        ChoiceRow("Posición del teclado", listOf("Normal", "Una mano izq.", "Una mano der."),
            modes.indexOf(s.mode).coerceAtLeast(0), ink) { update(s.copy(mode = modes[it])) }
        Text("También puedes activar el modo una mano desde el menú del teclado.", color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
    }
    Section("Forma", s, ink) {
        SliderRow("Esquinas", s.corner, 4f..22f, "${s.corner.toInt()}", ink) { update(s.copy(corner = it)) }
        SwitchRow("Bordes de las teclas", null, s.keyBorders, ink) { update(s.copy(keyBorders = it)) }
        ChoiceRow("Altura del teclado", listOf("Baja", "Normal", "Alta"), s.heightLevel, ink) { update(s.copy(heightLevel = it)) }
    }
}

/** Tres teclas pequeñas dibujadas con el estilo, para elegir a simple vista. */
@Composable
private fun StyleSample(style: String, s: KbSettings, ink: Color) {
    val light = s.light
    Row(
        Modifier.clip(RoundedCornerShape(10.dp))
            .background(Brush.linearGradient(s.preset.base))
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf("a", "b", "c").forEach { l ->
            val shape = if (style == "burbuja") CircleShape else RoundedCornerShape(5.dp)
            val solid = if (light) Color.White else Color(0xFF353840)
            val m = when (style) {
                "plano" -> Modifier.clip(shape).background(solid)
                "relieve" -> Modifier.clip(shape).background(solid).border(
                    width = 0.dp, color = Color.Transparent, shape = shape,
                )
                "contorno" -> Modifier.clip(shape).border(1.dp, ink.copy(alpha = 0.5f), shape)
                "minimal" -> Modifier
                else -> Modifier.clip(shape)
                    .background(Color.White.copy(alpha = if (light) 0.6f else 0.18f))
                    .border(1.dp, Color.White.copy(alpha = 0.6f), shape)
            }
            Box(Modifier.size(24.dp).then(m), contentAlignment = Alignment.Center) {
                Text(l, color = ink, fontSize = 12.sp)
                if (style == "relieve") {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.25f)))
                }
            }
        }
    }
}

/**
 * Vista previa en vivo: el teclado real, abajo como en el teléfono, con un campo
 * donde se ve lo que escribes. Cambia al instante con cada ajuste.
 */
@Composable
private fun LivePreview(s: KbSettings, update: (KbSettings) -> Unit) {
    val ctx = LocalContext.current
    val state = remember { KbState() }
    var typed by remember { mutableStateOf("") }
    val current by rememberUpdatedState(s)
    val predictorNow = remember(s.currentLayout) { Predictor(ctx, s.currentLayout) }
    val predictorState = rememberUpdatedState(predictorNow)
    SideEffect { state.settings = s }

    fun refresh() {
        if (state.shift != ShiftMode.Lock) {
            val start = typed.isEmpty() || typed.trimEnd().lastOrNull() in setOf('.', '!', '?')
            state.shift = if (current.autoCaps && start && (typed.isEmpty() || typed.endsWith(" "))) ShiftMode.Once else ShiftMode.Off
        }
        state.suggestions = if (current.suggestions) predictorState.value.suggest(typed, state.shift != ShiftMode.Off) else emptyList()
    }
    LaunchedEffect(s.currentLayout, s.suggestions, s.autoCaps) { refresh() }
    LaunchedEffect(Unit) {
        // La luz se pasea despacio para que se vea el reflejo del cristal.
        while (true) {
            withFrameMillis { t ->
                val w = state.rootSize.width.toFloat()
                if (w > 0f) state.light.value = Offset(w * (0.5f + 0.4f * sin(t / 2200f)), state.rootSize.height * 0.35f)
            }
        }
    }
    val actions = remember {
        object : KeyActions {
            override fun onText(text: String) { typed += text; if (state.shift == ShiftMode.Once) state.shift = ShiftMode.Off; refresh() }
            override fun onDelete() { typed = typed.dropLast(1); refresh() }
            override fun onEnter() { typed = ""; refresh() }
            override fun onSpace() { typed += " "; refresh() }
            override fun onShift() {
                state.shift = if (state.shift == ShiftMode.Off) ShiftMode.Once else ShiftMode.Off
                state.suggestions = predictorState.value.suggest(typed, state.shift != ShiftMode.Off)
            }
            override fun onSuggestion(word: String) {
                typed = typed.replace(Predictor.WORD_END, "") + word + " "
                refresh()
            }
            override fun onEmoji(emoji: String) { typed += emoji }
            override fun openSettings() = Unit
            override fun hideKeyboard() = Unit
            override fun showPicker() = Unit
            override fun nextLayout() {
                val c = current
                val next = c.layouts[(c.layouts.indexOf(c.currentLayout) + 1).mod(c.layouts.size)]
                update(c.copy(currentLayout = next))
            }
            override fun moveCursor(steps: Int) = Unit
            override fun setMode(mode: String) = update(current.copy(mode = mode))
            override fun click(action: KeyAction) = Unit
        }
    }
    val ink = inkOf(s)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (s.light) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.10f))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (typed.isEmpty()) "Vista previa: escribe para probar" else typed,
                color = if (typed.isEmpty()) ink.copy(alpha = 0.55f) else ink,
                fontSize = 15.sp,
                maxLines = 2,
                modifier = Modifier.weight(1f),
            )
        }
        KeyboardRoot(state, actions, systemInsets = false)
    }
}

@Composable
private fun LanguagesScreen(s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    Card(s) {
        Text(
            "Activa los teclados que uses. Con más de uno aparece la tecla del globo para cambiar entre ellos.",
            color = ink.copy(alpha = 0.75f), fontSize = 14.sp,
        )
        LAYOUTS.forEach { l ->
            val on = l.id in s.layouts
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                    val list = if (on) s.layouts - l.id else s.layouts + l.id
                    if (list.isNotEmpty()) {
                        val ordered = LAYOUTS.map { it.id }.filter { it in list }
                        update(s.copy(layouts = ordered, currentLayout = if (s.currentLayout in ordered) s.currentLayout else ordered.first()))
                    }
                }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = on, onCheckedChange = null)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.name, color = ink, fontSize = 16.sp)
                    Text(l.rows.joinToString(" · ") { it.take(6).uppercase() }, color = ink.copy(alpha = 0.6f), fontSize = 12.sp)
                }
            }
        }
        Text(
            "La predicción funciona en español e inglés. En los demás idiomas aprende de lo que escribes.",
            color = ink.copy(alpha = 0.6f), fontSize = 13.sp,
        )
    }
}

@Composable
private fun PreferencesScreen(s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    Section("Teclas", s, ink) {
        SwitchRow("Fila de números", "Números siempre visibles arriba", s.numberRow, ink) { update(s.copy(numberRow = it)) }
        SwitchRow("Símbolos en las teclas", "Muestra el símbolo de la pulsación larga", s.symbolHints, ink) { update(s.copy(symbolHints = it)) }
        SwitchRow("Tecla de emojis", "En la fila de abajo", s.emojiKey, ink) { update(s.copy(emojiKey = it)) }
        SwitchRow("Teclado numérico", "En campos de número y teléfono", s.numberPad, ink) { update(s.copy(numberPad = it)) }
        SwitchRow("Mover el cursor con la barra espaciadora", "Desliza el dedo sobre el espacio", s.spaceCursor, ink) { update(s.copy(spaceCursor = it)) }
    }
    Section("Tamaño", s, ink) {
        SliderRow("Tamaño de letra", s.fontScale, 0.85f..1.25f, "${(s.fontScale * 100).toInt()}%", ink) { update(s.copy(fontScale = it)) }
    }
    Section("Al pulsar", s, ink) {
        SwitchRow("Vista previa", "Burbuja con la letra al tocar", s.popup, ink) { update(s.copy(popup = it)) }
        SwitchRow("Vibración", null, s.haptics, ink) { update(s.copy(haptics = it)) }
        SwitchRow("Sonido", null, s.sound, ink) { update(s.copy(sound = it)) }
        SliderRow("Pulsación larga", s.longPressMs.toFloat(), 250f..700f, "${s.longPressMs} ms", ink) {
            update(s.copy(longPressMs = it.toInt()))
        }
    }
}

@Composable
private fun CorrectionScreen(s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    val ctx = LocalContext.current
    var cleared by remember { mutableStateOf(false) }
    Section("Sugerencias", s, ink) {
        SwitchRow("Mostrar sugerencias", "Barra de palabras sobre el teclado", s.suggestions, ink) { update(s.copy(suggestions = it)) }
        SwitchRow("Autocorrección", "Corrige al pulsar espacio", s.autocorrect, ink) { update(s.copy(autocorrect = it)) }
        SwitchRow("Aprender mis palabras", "Recuerda palabras y frases que usas", s.learn, ink) { update(s.copy(learn = it)) }
    }
    Section("Escritura", s, ink) {
        SwitchRow("Mayúsculas automáticas", "Al empezar una frase", s.autoCaps, ink) { update(s.copy(autoCaps = it)) }
        SwitchRow("Punto con doble espacio", null, s.doubleSpace, ink) { update(s.copy(doubleSpace = it)) }
    }
    Card(s) {
        Text("Palabras aprendidas", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text("Se guardan solo en este teléfono.", color = ink.copy(alpha = 0.7f), fontSize = 14.sp)
        OutlinedButton(onClick = { SettingsStore.clearLearned(ctx); cleared = true }) {
            Text(if (cleared) "Borradas" else "Borrar palabras aprendidas")
        }
    }
}

@Composable
private fun ThemeScreen(s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    Card(s) {
        Text("Sobrios", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        PresetGrid(PRESETS.filter { !it.colorful }, s, ink, update)
        Text("Colores", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        PresetGrid(PRESETS.filter { it.colorful }, s, ink, update)
    }
    Section("Cristal", s, ink) {
        SwitchRow("Efecto cristal", "Brillos, reflejos y ondas al tocar", s.glassEffects, ink) { update(s.copy(glassEffects = it)) }
        SwitchRow("Fondo animado", "Apágalo para ahorrar batería", s.animateBg, ink) { update(s.copy(animateBg = it)) }
        SliderRow("Desenfoque", s.blur, 0f..40f, "${s.blur.toInt()}", ink) { update(s.copy(blur = it)) }
        SliderRow("Transparencia", s.alpha, 0.04f..0.45f, "${(s.alpha * 100).toInt()}", ink) { update(s.copy(alpha = it)) }
        SliderRow("Ondulación", s.wave, 0f..30f, "${s.wave.toInt()}", ink) { update(s.copy(wave = it)) }
        SliderRow("Brillo", s.bright, 0.8f..1.3f, "${(s.bright * 100).toInt()}", ink) { update(s.copy(bright = it)) }
        Text(
            "El desenfoque necesita Android 12 o superior y la ondulación Android 13 o superior.",
            color = ink.copy(alpha = 0.6f), fontSize = 13.sp,
        )
    }
}

@Composable
private fun AboutScreen(s: KbSettings, ink: Color) {
    Card(s) {
        Text("Cristal 0.3.0", color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "Todo lo que escribes se procesa en tu teléfono. El teclado no tiene permiso de Internet y no envía nada.",
            color = ink.copy(alpha = 0.8f), fontSize = 14.sp,
        )
        Text("Código: github.com/hossa2016/cristal-teclado", color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
    }
}

/* ---------------- piezas ---------------- */

@Composable
private fun Card(s: KbSettings, padded: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (s.light) Color.White.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.06f))), shape)
            .padding(if (padded) 16.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(if (padded) 10.dp else 0.dp),
        content = content,
    )
}

@Composable
private fun Section(title: String, s: KbSettings, ink: Color, content: @Composable ColumnScope.() -> Unit) {
    Text(title, color = ink.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
    Card(s, content = content)
}

@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, ink: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = ink.copy(alpha = 0.65f), fontSize = 13.sp, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = ink.copy(alpha = 0.5f))
    }
}

@Composable
private fun Step(n: Int, title: String, body: String, done: Boolean, ink: Color, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .background(if (done) Color(0xFF2BC48A) else Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) { Text(if (done) "✓" else "$n", color = if (done) Color.White else ink, fontWeight = FontWeight.Bold) }
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = ink.copy(alpha = 0.7f), fontSize = 13.sp)
        }
        Button(onClick = onClick) { Text(if (done) "Listo" else "Abrir") }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, ink: Color, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    shown: String,
    ink: Color,
    onChange: (Float) -> Unit,
) {
    Column {
        Row {
            Text(label, color = ink, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(shown, color = ink.copy(alpha = 0.6f), fontSize = 13.sp)
        }
        Slider(value = value.coerceIn(range), onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ChoiceRow(label: String, options: List<String>, selected: Int, ink: Color, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = ink, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, o ->
                val on = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
                        .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                        .clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) { Text(o, color = ink, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun PresetGrid(list: List<Preset>, s: KbSettings, ink: Color, update: (KbSettings) -> Unit) {
    list.chunked(3).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { p ->
                val on = p.id == s.presetId
                val shape = RoundedCornerShape(16.dp)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(shape)
                            .background(
                                if (p.id == "auto") Brush.horizontalGradient(listOf(Color(0xFF1C1D22), Color(0xFF1C1D22), Color(0xFFE6E8ED), Color(0xFFE6E8ED)))
                                else Brush.linearGradient(p.base + p.blobs.take(2))
                            )
                            .border(if (on) 3.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f), shape)
                            .clickable { update(s.copy(presetId = p.id)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Mini tecla de muestra
                        Box(
                            Modifier.size(34.dp, 26.dp).clip(RoundedCornerShape(7.dp))
                                .background(Color.White.copy(alpha = if (p.light) 0.7f else 0.2f))
                                .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                        )
                    }
                    Text(p.name, color = ink, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TestField(s: KbSettings, ink: Color) {
    var test by remember { mutableStateOf("") }
    Card(s) {
        Text("Pruébalo aquí", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = test,
            onValueChange = { test = it },
            placeholder = { Text("Escribe algo…") },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
