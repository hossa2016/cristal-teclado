package com.cristal.teclado.ime

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cristal.teclado.GlassBackground
import com.cristal.teclado.KbSettings
import com.cristal.teclado.inkOf
import com.cristal.teclado.accentOf
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

interface KeyActions {
    fun onText(text: String)
    fun onDelete()
    fun onEnter()
    fun onSpace()
    fun onShift()
    fun onSuggestion(word: String)
    fun onEmoji(emoji: String)
    fun openSettings()
    fun hideKeyboard()
    fun showPicker()
    fun nextLayout()
    fun moveCursor(steps: Int)
    fun setMode(mode: String)
    fun click(action: KeyAction)
}

/** Estado que la interfaz observa; el servicio del teclado lo actualiza. */
class KbState {
    var layer by mutableStateOf(Layer.Abc)
    var panel by mutableStateOf(Panel.Keys)
    var shift by mutableStateOf(ShiftMode.Once)
    var suggestions by mutableStateOf<List<String>>(emptyList())
    var settings by mutableStateOf(KbSettings())
    var toolbar by mutableStateOf(false)
    var preview by mutableStateOf<KeyPreview?>(null)
    var rootSize by mutableStateOf(IntSize.Zero)
    var recents by mutableStateOf<List<String>>(emptyList())
    /** Posición de la luz que se refleja en el cristal (coordenadas del teclado). */
    val light: MutableState<Offset> = mutableStateOf(Offset.Unspecified)
}

data class KeyPreview(
    val label: String,
    val bounds: Rect,
    val alts: List<String> = emptyList(),
    val selected: Int = 0,
)

private val CANCELLED = Any()
@Composable
fun KeyboardRoot(state: KbState, actions: KeyActions, systemInsets: Boolean = true) {
    val s = state.settings
    val ink = inkOf(s)
    Box(
        Modifier
            .fillMaxWidth()
            .onSizeChanged { state.rootSize = it }
    ) {
        GlassBackground(s, Modifier.matchParentSize())
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (s.light) 0.45f else 0.10f),
                            Color.White.copy(alpha = if (s.light) 0.25f else 0.03f),
                        )
                    )
                )
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.45f)))
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (systemInsets) Modifier.navigationBarsPadding() else Modifier)
                .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp)
        ) {
            TopBar(state, actions, ink)
            Spacer(Modifier.height(6.dp))
            val mode = s.mode
            if (mode == "left" || mode == "right") {
                // Modo una mano: el teclado se encoge hacia un lado.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (mode == "right") OneHandSide(state, actions, ink, toLeft = true)
                    Box(Modifier.weight(1f)) { KeysOrPanel(state, actions, ink) }
                    if (mode == "left") OneHandSide(state, actions, ink, toLeft = false)
                }
            } else {
                KeysOrPanel(state, actions, ink)
            }
        }
        PreviewOverlay(state, ink)
    }
}

@Composable
private fun KeysOrPanel(state: KbState, actions: KeyActions, ink: Color) {
    when (state.panel) {
        Panel.Keys -> KeyRows(state, actions, ink)
        Panel.Emoji -> EmojiPanel(state, actions, ink)
    }
}

@Composable
private fun OneHandSide(state: KbState, actions: KeyActions, ink: Color, toLeft: Boolean) {
    Column(
        Modifier.width(56.dp).padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BarButton({ actions.setMode("normal") }) { ExpandIcon(ink) }
        BarButton({ actions.setMode(if (toLeft) "left" else "right") }) {
            Icon(
                if (toLeft) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = if (toLeft) "Mover a la izquierda" else "Mover a la derecha",
                tint = ink,
            )
        }
    }
}

/* ---------------- barra superior ---------------- */

@Composable
private fun TopBar(state: KbState, actions: KeyActions, ink: Color) {
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        BarButton({ state.toolbar = !state.toolbar }, active = state.toolbar) {
            Icon(Icons.Filled.Menu, contentDescription = "Herramientas", tint = ink)
        }
        Spacer(Modifier.width(4.dp))
        if (state.toolbar || !state.settings.suggestions) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                BarButton({
                    state.panel = if (state.panel == Panel.Emoji) Panel.Keys else Panel.Emoji
                    state.toolbar = false
                }, active = state.panel == Panel.Emoji) {
                    Icon(Icons.Filled.Face, contentDescription = "Emojis", tint = ink)
                }
                BarButton({ actions.openSettings() }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Temas y ajustes", tint = ink)
                }
                BarButton({ actions.setMode(if (state.settings.mode == "normal") "right" else "normal") },
                    active = state.settings.mode != "normal") { OneHandIcon(ink) }
                BarButton({ actions.showPicker() }) { GlobeIcon(ink) }
                BarButton({ actions.hideKeyboard() }) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Ocultar teclado", tint = ink)
                }
            }
        } else {
            SuggestionBar(state, actions, ink, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BarButton(onClick: () -> Unit, active: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) Color.White.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun SuggestionBar(state: KbState, actions: KeyActions, ink: Color, modifier: Modifier) {
    val s = state.suggestions
    // La mejor sugerencia va en el centro, como en SwiftKey.
    val order = listOf(s.getOrNull(1), s.getOrNull(0), s.getOrNull(2))
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = if (state.settings.light) 0.45f else 0.12f))
            .border(1.dp, Color.White.copy(alpha = 0.3f), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        order.forEachIndexed { i, w ->
            if (i > 0) {
                Box(
                    Modifier.width(1.dp).fillMaxHeight().padding(vertical = 10.dp)
                        .background(ink.copy(alpha = 0.25f))
                )
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(enabled = w != null) { if (w != null) actions.onSuggestion(w) },
                contentAlignment = Alignment.Center,
            ) {
                if (w != null) {
                    Text(
                        w,
                        color = ink,
                        fontSize = 16.sp,
                        fontWeight = if (i == 1) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

/* ---------------- teclas ---------------- */

@Composable
private fun KeyRows(state: KbState, actions: KeyActions, ink: Color) {
    val s = state.settings
    val keyH = s.keyHeightDp
    val rows = keyRows(state.layer, s)
    val hasNumberRow = state.layer == Layer.Abc && s.numberRow
    Column(verticalArrangement = Arrangement.spacedBy(if (s.heightLevel == 0) 7.dp else 9.dp)) {
        rows.forEachIndexed { r, row ->
            val h = if (hasNumberRow && r == 0) keyH - 8 else if (state.layer == Layer.Pad) keyH + 6 else keyH
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { spec ->
                    if (spec.action is KeyAction.Gap) {
                        Spacer(Modifier.weight(spec.weight))
                    } else {
                        GlassKey(spec, state, actions, ink, Modifier.weight(spec.weight).height(h.dp))
                    }
                }
            }
        }
    }
}

private fun displayLabel(spec: KeySpec, state: KbState): String {
    val a = spec.action
    return if (a is KeyAction.Text && state.shift != ShiftMode.Off && state.layer == Layer.Abc) {
        a.text.uppercase()
    } else spec.label
}

/** Pinta la tecla según el estilo elegido. */
private fun Modifier.keySurface(
    style: String,
    shape: Shape,
    fill: Color,
    light: State<Offset>,
    origin: State<Offset>,
    effects: Boolean,
    borders: Boolean,
    ink: Color,
    accentKey: Boolean,
): Modifier = when (style) {
    "plano" -> this.clip(shape).background(fill)
    "contorno" -> this.clip(shape)
        .background(if (accentKey) fill else Color.Transparent)
        .border(1.4.dp, if (accentKey) fill else ink.copy(alpha = 0.45f), shape)
    "relieve" -> this
        .shadow(3.dp, shape, clip = false)
        .clip(shape)
        .drawBehind {
            val edge = 3.dp.toPx()
            drawRect(Color.Black.copy(alpha = 0.35f))
            drawRect(fill)
            drawRect(Color.Black.copy(alpha = 0.22f), topLeft = Offset(0f, size.height - edge), size = androidx.compose.ui.geometry.Size(size.width, edge))
            drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.18f), 0.35f to Color.Transparent))
        }
    "minimal" -> if (accentKey) this.clip(shape).background(fill) else this
    else -> this.glass(shape, fill, light, origin, effects, borders) // cristal y burbuja
}

/** Superficie de cristal: relleno translúcido, brillo superior, reflejo móvil y borde de luz. */
private fun Modifier.glass(
    shape: Shape,
    fill: Color,
    light: State<Offset>,
    origin: State<Offset>,
    effects: Boolean = true,
    borders: Boolean = true,
): Modifier = this
    .shadow(if (effects) 2.dp else 0.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.25f))
    .clip(shape)
    .drawBehind {
        drawRect(fill)
        if (!effects) return@drawBehind
        drawRect(
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.24f),
                0.6f to Color.Transparent,
            )
        )
        val l = light.value
        if (l.isSpecified) {
            val c = l - origin.value
            val r = 140.dp.toPx()
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), c, r),
                radius = r,
                center = c,
            )
        }
    }
    .then(
        if (borders) Modifier.border(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = if (effects) 0.85f else 0.35f), Color.White.copy(alpha = 0.12f))),
            shape,
        ) else Modifier
    )

@Composable
private fun GlassKey(spec: KeySpec, state: KbState, actions: KeyActions, ink: Color, modifier: Modifier) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    val ripple = remember { Animatable(1f) }
    var rippleAt by remember { mutableStateOf(Offset.Zero) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val label = displayLabel(spec, state)
    val currentLabel by rememberUpdatedState(label)
    val currentSpec by rememberUpdatedState(spec)
    val s = state.settings
    val style = s.keyStyle
    val accent = accentOf(s)
    val shape = if (style == "burbuja") RoundedCornerShape(50) else RoundedCornerShape(s.corner.dp)

    val isFn = spec.action is KeyAction.Shift || spec.action is KeyAction.Delete ||
        spec.action is KeyAction.Switch || spec.action is KeyAction.Emoji || spec.action is KeyAction.Language
    val fill = when {
        spec.action is KeyAction.Enter -> accent.copy(alpha = if (style == "plano" || style == "relieve") 1f else 0.85f)
        style == "plano" || style == "relieve" -> when {
            s.light && isFn -> Color(0xFFD3D7DE)
            s.light -> Color.White
            isFn -> Color(0xFF26292F)
            else -> Color(0xFF353840)
        }
        s.light -> Color.White.copy(alpha = (s.alpha + if (isFn) 0.18f else 0.38f).coerceAtMost(0.95f))
        else -> Color.White.copy(alpha = if (isFn) s.alpha * 0.55f else s.alpha)
    }

    fun fire(sp: KeySpec, text: String) {
        when (val a = sp.action) {
            is KeyAction.Text -> actions.onText(text)
            KeyAction.Shift -> actions.onShift()
            KeyAction.Delete -> Unit // ya se borró al pulsar
            KeyAction.Enter -> actions.onEnter()
            KeyAction.Space -> actions.onSpace()
            KeyAction.Emoji -> state.panel = Panel.Emoji
            KeyAction.Language -> actions.nextLayout()
            KeyAction.Gap -> Unit
            is KeyAction.Switch -> {
                state.layer = a.to
                state.panel = Panel.Keys
            }
        }
    }

    Box(
        modifier
            .onGloballyPositioned {
                val b = it.boundsInRoot()
                bounds = b
                origin.value = b.topLeft
            }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .keySurface(style, shape, fill, state.light, origin, s.glassEffects, s.keyBorders, ink, spec.action is KeyAction.Enter)
            .drawWithContent {
                drawContent()
                val p = ripple.value
                if (p < 1f && state.settings.glassEffects && (style == "cristal" || style == "burbuja")) {
                    drawCircle(
                        Color.White.copy(alpha = 0.55f * (1f - p)),
                        radius = size.maxDimension * 1.2f * p,
                        center = rippleAt,
                    )
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val sp = currentSpec
                    val text = currentLabel
                    rippleAt = down.position
                    scope.launch { scale.animateTo(0.9f, tween(60)) }
                    scope.launch {
                        ripple.snapTo(0f)
                        ripple.animateTo(1f, tween(450))
                    }
                    if (state.settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    actions.click(sp.action)
                    val textAction = sp.action as? KeyAction.Text
                    if (textAction != null && state.settings.popup) state.preview = KeyPreview(text, bounds)
                    if (sp.action is KeyAction.Delete) actions.onDelete()

                    if (sp.action is KeyAction.Space && state.settings.spaceCursor) {
                        // Deslizar sobre la barra espaciadora mueve el cursor.
                        val step = 14.dp.toPx()
                        var lastX = down.position.x
                        var moved = false
                        while (true) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull() ?: break
                            if (!c.pressed) {
                                if (!moved) {
                                    if (c.uptimeMillis - down.uptimeMillis > state.settings.longPressMs) actions.showPicker()
                                    else fire(sp, text)
                                }
                                break
                            }
                            val dx = c.position.x - lastX
                            if (kotlin.math.abs(dx) >= step) {
                                val n = (dx / step).toInt()
                                actions.moveCursor(n)
                                lastX += n * step
                                moved = true
                                if (state.settings.haptics) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            c.consume()
                        }
                        state.preview = null
                        scope.launch { scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
                        return@awaitEachGesture
                    }

                    val first = withTimeoutOrNull(state.settings.longPressMs.toLong()) { waitForUpOrCancellation() ?: CANCELLED }
                    when {
                        first == null -> { // pulsación larga
                            when {
                                sp.action is KeyAction.Delete -> {
                                    while (true) {
                                        val e = withTimeoutOrNull(55L) { waitForUpOrCancellation() ?: CANCELLED }
                                        if (e != null) break
                                        actions.onDelete()
                                    }
                                }
                                textAction != null && textAction.alts.isNotEmpty() -> {
                                    val upper = text != textAction.text
                                    val alts = textAction.alts.map { if (upper) it.uppercase() else it }
                                    val cell = with(density) { 44.dp.toPx() }
                                    val startX = altsStartX(bounds, alts.size, cell, state.rootSize.width.toFloat())
                                    var sel = 0
                                    state.preview = KeyPreview(text, bounds, alts, 0)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val c = ev.changes.firstOrNull() ?: break
                                        if (!c.pressed) {
                                            actions.onText(alts[sel])
                                            break
                                        }
                                        c.consume()
                                        sel = ((bounds.left + c.position.x - startX) / cell).toInt().coerceIn(alts.indices)
                                        state.preview = state.preview?.copy(selected = sel)
                                    }
                                }
                                sp.action is KeyAction.Space -> {
                                    actions.showPicker()
                                    waitForUpOrCancellation()
                                }
                                else -> {
                                    if (waitForUpOrCancellation() != null) fire(sp, text)
                                }
                            }
                        }
                        first !== CANCELLED -> fire(sp, text)
                    }
                    state.preview = null
                    scope.launch {
                        scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        when (spec.action) {
            is KeyAction.Text -> {
                Text(
                    label,
                    color = ink,
                    fontSize = (if (label.length > 1) 16f else 22f).times(s.fontScale).sp,
                )
                if (spec.hint != null) {
                    Text(
                        spec.hint,
                        color = ink.copy(alpha = 0.55f),
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp),
                    )
                }
            }
            KeyAction.Language -> GlobeIcon(ink)
            KeyAction.Gap -> Unit
            KeyAction.Shift -> ShiftIcon(ink, filled = state.shift != ShiftMode.Off, locked = state.shift == ShiftMode.Lock)
            KeyAction.Delete -> DeleteIcon(ink)
            KeyAction.Enter -> EnterIcon(Color.White)
            KeyAction.Space -> Text(spec.label, color = ink.copy(alpha = 0.6f), fontSize = 14.sp, maxLines = 1)
            KeyAction.Emoji -> Icon(Icons.Filled.Face, contentDescription = "Emojis", tint = ink)
            is KeyAction.Switch -> Text(label, color = ink, fontSize = 15.sp)
        }
    }
}

private fun altsStartX(bounds: Rect, count: Int, cell: Float, rootWidth: Float): Float =
    (bounds.left).coerceIn(0f, max(0f, rootWidth - count * cell))

/* ---------------- burbuja de vista previa ---------------- */

@Composable
private fun PreviewOverlay(state: KbState, ink: Color) {
    val p = state.preview ?: return
    val density = LocalDensity.current
    val shape = RoundedCornerShape(16.dp)
    val bubbleFill = if (state.settings.light) Color.White.copy(alpha = 0.92f) else Color(0xCC2A2E3A)
    with(density) {
        val h = 58.dp.toPx()
        val y = (p.bounds.top - h + 4.dp.toPx()).coerceAtLeast(0f)
        if (p.alts.isEmpty()) {
            val w = max(p.bounds.width * 1.3f, 52.dp.toPx())
            val x = (p.bounds.center.x - w / 2).coerceIn(0f, max(0f, state.rootSize.width - w))
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(w.toDp(), h.toDp())
                    .shadow(10.dp, shape)
                    .clip(shape)
                    .background(bubbleFill)
                    .border(1.dp, Color.White.copy(alpha = 0.6f), shape),
                contentAlignment = Alignment.Center,
            ) { Text(p.label, color = ink, fontSize = 28.sp) }
        } else {
            val cell = 44.dp.toPx()
            val x = altsStartX(p.bounds, p.alts.size, cell, state.rootSize.width.toFloat())
            Row(
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .height(h.toDp())
                    .shadow(10.dp, shape)
                    .clip(shape)
                    .background(bubbleFill)
                    .border(1.dp, Color.White.copy(alpha = 0.6f), shape),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                p.alts.forEachIndexed { i, a ->
                    Box(
                        Modifier
                            .size(cell.toDp(), h.toDp())
                            .background(if (i == p.selected) accentOf(state.settings).copy(alpha = 0.9f) else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(a, color = if (i == p.selected) Color.White else ink, fontSize = 24.sp)
                    }
                }
            }
        }
    }
}

/* ---------------- emojis ---------------- */

@Composable
private fun EmojiPanel(state: KbState, actions: KeyActions, ink: Color) {
    var cat by remember { mutableIntStateOf(if (state.recents.isEmpty()) 1 else 0) }
    val list = if (cat == 0) state.recents else EMOJI_CATEGORIES[cat].second
    Column(Modifier.height(222.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(EMOJI_CATEGORIES) { i, (name, _) ->
                Box(
                    Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (i == cat) Color.White.copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { cat = i }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(name, color = ink, fontSize = 13.sp) }
            }
        }
        if (list.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Aquí aparecerán tus emojis recientes", color = ink.copy(alpha = 0.7f), fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.weight(1f)) {
                items(list) { e ->
                    Box(
                        Modifier.height(44.dp).clickable { actions.onEmoji(e) },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 26.sp) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val abc = KeySpec("ABC", KeyAction.Switch(Layer.Abc), 1.5f)
            val space = KeySpec(state.settings.layout.spaceLabel, KeyAction.Space, 5f)
            val del = KeySpec("borrar", KeyAction.Delete, 1.5f)
            listOf(abc, space, del).forEach {
                GlassKey(it, state, actions, ink, Modifier.weight(it.weight).height(44.dp))
            }
        }
    }
}

/* ---------------- iconos dibujados ---------------- */

@Composable
private fun ShiftIcon(color: Color, filled: Boolean, locked: Boolean) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.5f, h * 0.1f)
            lineTo(w * 0.92f, h * 0.52f)
            lineTo(w * 0.68f, h * 0.52f)
            lineTo(w * 0.68f, h * 0.8f)
            lineTo(w * 0.32f, h * 0.8f)
            lineTo(w * 0.32f, h * 0.52f)
            lineTo(w * 0.08f, h * 0.52f)
            close()
        }
        if (filled) drawPath(p, color)
        else drawPath(p, color, style = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round))
        if (locked) drawLine(color, Offset(w * 0.3f, h * 0.95f), Offset(w * 0.7f, h * 0.95f), 2.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun DeleteIcon(color: Color) {
    Canvas(Modifier.size(24.dp, 22.dp)) {
        val w = size.width
        val h = size.height
        val st = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.35f, h * 0.2f)
            lineTo(w * 0.92f, h * 0.2f)
            lineTo(w * 0.92f, h * 0.8f)
            lineTo(w * 0.35f, h * 0.8f)
            lineTo(w * 0.06f, h * 0.5f)
            close()
        }
        drawPath(p, color, style = st)
        drawLine(color, Offset(w * 0.5f, h * 0.36f), Offset(w * 0.76f, h * 0.64f), st.width, StrokeCap.Round)
        drawLine(color, Offset(w * 0.76f, h * 0.36f), Offset(w * 0.5f, h * 0.64f), st.width, StrokeCap.Round)
    }
}

@Composable
private fun EnterIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val st = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.85f, h * 0.2f)
            lineTo(w * 0.85f, h * 0.55f)
            lineTo(w * 0.18f, h * 0.55f)
            moveTo(w * 0.38f, h * 0.35f)
            lineTo(w * 0.18f, h * 0.55f)
            lineTo(w * 0.38f, h * 0.75f)
        }
        drawPath(p, color, style = st)
    }
}

@Composable
private fun GlobeIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val r = size.minDimension / 2 - 1.dp.toPx()
        val st = Stroke(1.6.dp.toPx())
        drawCircle(color, r, style = st)
        drawOval(
            color,
            topLeft = Offset(center.x - r * 0.45f, center.y - r),
            size = androidx.compose.ui.geometry.Size(r * 0.9f, r * 2),
            style = st,
        )
        drawLine(color, Offset(center.x - r, center.y), Offset(center.x + r, center.y), st.width)
    }
}

@Composable
private fun OneHandIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val st = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round)
        drawRoundRect(color, topLeft = Offset(size.width * 0.38f, size.height * 0.2f),
            size = androidx.compose.ui.geometry.Size(size.width * 0.55f, size.height * 0.6f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()), style = st)
        drawLine(color, Offset(size.width * 0.08f, size.height * 0.5f), Offset(size.width * 0.28f, size.height * 0.5f), st.width, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.08f, size.height * 0.5f), Offset(size.width * 0.16f, size.height * 0.4f), st.width, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.08f, size.height * 0.5f), Offset(size.width * 0.16f, size.height * 0.6f), st.width, StrokeCap.Round)
    }
}

@Composable
private fun ExpandIcon(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.8.dp.toPx()
        val p = Path().apply {
            moveTo(w * 0.15f, h * 0.4f); lineTo(w * 0.15f, h * 0.15f); lineTo(w * 0.4f, h * 0.15f)
            moveTo(w * 0.6f, h * 0.85f); lineTo(w * 0.85f, h * 0.85f); lineTo(w * 0.85f, h * 0.6f)
            moveTo(w * 0.6f, h * 0.15f); lineTo(w * 0.85f, h * 0.15f); lineTo(w * 0.85f, h * 0.4f)
            moveTo(w * 0.15f, h * 0.6f); lineTo(w * 0.15f, h * 0.85f); lineTo(w * 0.4f, h * 0.85f)
        }
        drawPath(p, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
