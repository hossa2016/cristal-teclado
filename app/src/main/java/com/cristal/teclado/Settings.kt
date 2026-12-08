package com.cristal.teclado

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color

/** Un fondo sobre el que flota el cristal. */
data class Preset(
    val id: String,
    val name: String,
    val base: List<Color>,
    val blobs: List<Color>,
    val light: Boolean,
    val colorful: Boolean = false,
)

private val GRAFITO = Preset(
    "grafito", "Grafito",
    listOf(Color(0xFF1C1D22), Color(0xFF101115)),
    listOf(Color(0xFF3A3D46), Color(0xFF2A2C33), Color(0xFF474B55), Color(0xFF24262C)),
    light = false,
)
private val NIEBLA = Preset(
    "niebla", "Niebla",
    listOf(Color(0xFFECEEF2), Color(0xFFD9DCE3)),
    listOf(Color(0xFFFFFFFF), Color(0xFFE2E5EB), Color(0xFFCDD1D9), Color(0xFFF4F5F7)),
    light = true,
)

/** "Automático" no es un fondo propio: usa Grafito o Niebla según el modo del sistema. */
val PRESETS = listOf(
    Preset("auto", "Automático", GRAFITO.base, GRAFITO.blobs, light = false),
    GRAFITO,
    NIEBLA,
    Preset(
        "medianoche", "Medianoche",
        listOf(Color(0xFF121826), Color(0xFF0A0E17)),
        listOf(Color(0xFF22304A), Color(0xFF1A2438), Color(0xFF2B3A57), Color(0xFF141C2C)),
        light = false,
    ),
    Preset(
        "pizarra", "Pizarra",
        listOf(Color(0xFF2B3036), Color(0xFF1D2126)),
        listOf(Color(0xFF3B434C), Color(0xFF323941), Color(0xFF46505A), Color(0xFF262B31)),
        light = false,
    ),
    Preset(
        "arena", "Arena",
        listOf(Color(0xFFF2EEE8), Color(0xFFE2DCD3)),
        listOf(Color(0xFFFFFFFF), Color(0xFFEAE4DA), Color(0xFFD8D0C4), Color(0xFFF6F3EE)),
        light = true,
    ),
    Preset(
        "aurora", "Aurora",
        listOf(Color(0xFF2A1260), Color(0xFF0B2A5C)),
        listOf(Color(0xFFFF4FA3), Color(0xFF3D7BFF), Color(0xFF00D6B4), Color(0xFFFFB13D)),
        light = false, colorful = true,
    ),
    Preset(
        "ocaso", "Ocaso",
        listOf(Color(0xFFFF9A5A), Color(0xFF5B1D6E)),
        listOf(Color(0xFFFFD36B), Color(0xFFFF5E62), Color(0xFFC2357A), Color(0xFFFF9A5A)),
        light = false, colorful = true,
    ),
    Preset(
        "oceano", "Océano",
        listOf(Color(0xFF0A4B7A), Color(0xFF04142E)),
        listOf(Color(0xFF5FF2FF), Color(0xFF1F6BFF), Color(0xFF00B39B), Color(0xFF7A5CFF)),
        light = false, colorful = true,
    ),
)

/** Una distribución de teclas. */
data class KeyboardLayout(
    val id: String,
    val name: String,
    val spaceLabel: String,
    val rows: List<String>,
)

val LAYOUTS = listOf(
    KeyboardLayout("es", "Español (QWERTY)", "Español", listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm")),
    KeyboardLayout("en", "English (QWERTY)", "English", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")),
    KeyboardLayout("pt", "Português (QWERTY)", "Português", listOf("qwertyuiop", "asdfghjklç", "zxcvbnm")),
    KeyboardLayout("fr", "Français (AZERTY)", "Français", listOf("azertyuiop", "qsdfghjklm", "wxcvbn")),
    KeyboardLayout("de", "Deutsch (QWERTZ)", "Deutsch", listOf("qwertzuiopü", "asdfghjklöä", "yxcvbnm")),
)

fun layoutById(id: String): KeyboardLayout = LAYOUTS.firstOrNull { it.id == id } ?: LAYOUTS[0]

/** Todas las preferencias del teclado. */
data class KbSettings(
    // Tema
    val presetId: String = "auto",
    val blur: Float = 20f,
    val alpha: Float = 0.14f,
    val wave: Float = 4f,
    val bright: Float = 1f,
    // Preferencias
    val numberRow: Boolean = false,
    val symbolHints: Boolean = true,
    val emojiKey: Boolean = true,
    val popup: Boolean = true,
    val haptics: Boolean = true,
    val sound: Boolean = false,
    val heightLevel: Int = 1,
    val keyStyle: String = "cristal",
    val mode: String = "normal",
    val accent: Int = 0,
    val keyBorders: Boolean = true,
    val glassEffects: Boolean = true,
    val animateBg: Boolean = true,
    val corner: Float = 12f,
    val fontScale: Float = 1f,
    val longPressMs: Int = 380,
    val spaceCursor: Boolean = true,
    val numberPad: Boolean = true,
    // Corrección
    val suggestions: Boolean = true,
    val autocorrect: Boolean = true,
    val autoCaps: Boolean = true,
    val doubleSpace: Boolean = true,
    val learn: Boolean = true,
    // Idiomas
    val layouts: List<String> = listOf("es"),
    val currentLayout: String = "es",
    // No se guarda: lo pone el sistema al cargar.
    val systemDark: Boolean = true,
) {
    val preset: Preset
        get() {
            val p = PRESETS.firstOrNull { it.id == presetId } ?: PRESETS[0]
            return if (p.id == "auto") (if (systemDark) GRAFITO else NIEBLA) else p
        }
    val light: Boolean get() = preset.light
    val layout: KeyboardLayout get() = layoutById(currentLayout)
    val keyHeightDp: Int get() = when (heightLevel) { 0 -> 42; 2 -> 54; else -> 48 }
}

data class KeyStyle(val id: String, val name: String, val description: String)

val KEY_STYLES = listOf(
    KeyStyle("cristal", "Cristal", "Translúcidas con brillo y reflejos"),
    KeyStyle("plano", "Plano", "Teclas sólidas, sin efectos"),
    KeyStyle("contorno", "Contorno", "Solo el borde de cada tecla"),
    KeyStyle("burbuja", "Burbuja", "Teclas redondas de vidrio"),
    KeyStyle("relieve", "Relieve", "Teclas con volumen, estilo mecánico"),
    KeyStyle("minimal", "Minimal", "Solo las letras, sin teclas"),
)

val ACCENT_COLORS = listOf(
    "Azul" to Color(0xFF3C78FF),
    "Verde" to Color(0xFF22A06B),
    "Morado" to Color(0xFF8B5CF6),
    "Rosa" to Color(0xFFE5488A),
    "Naranja" to Color(0xFFF2762E),
    "Grafito" to Color(0xFF5B606B),
)

fun accentOf(s: KbSettings): Color = ACCENT_COLORS.getOrElse(s.accent) { ACCENT_COLORS[0] }.second

fun inkOf(s: KbSettings): Color = if (s.light) Color(0xFF15171C) else Color.White

object SettingsStore {
    private const val NAME = "cristal"

    fun isSystemDark(context: Context): Boolean =
        (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun load(context: Context): KbSettings {
        val p = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        val d = KbSettings()
        val layouts = p.getString("layouts", null)?.split(',')?.filter { id -> LAYOUTS.any { it.id == id } }
            ?.takeIf { it.isNotEmpty() } ?: d.layouts
        val current = p.getString("currentLayout", d.currentLayout)!!.takeIf { it in layouts } ?: layouts.first()
        return KbSettings(
            presetId = p.getString("presetId", d.presetId)!!,
            blur = p.getFloat("blur", d.blur),
            alpha = p.getFloat("alpha", d.alpha),
            wave = p.getFloat("wave", d.wave),
            bright = p.getFloat("bright", d.bright),
            numberRow = p.getBoolean("numberRow", d.numberRow),
            symbolHints = p.getBoolean("symbolHints", d.symbolHints),
            emojiKey = p.getBoolean("emojiKey", d.emojiKey),
            popup = p.getBoolean("popup", d.popup),
            haptics = p.getBoolean("haptics", d.haptics),
            sound = p.getBoolean("sound", d.sound),
            heightLevel = p.getInt("heightLevel", d.heightLevel),
            keyStyle = p.getString("keyStyle", d.keyStyle)!!,
            mode = p.getString("mode", d.mode)!!,
            accent = p.getInt("accent", d.accent),
            keyBorders = p.getBoolean("keyBorders", d.keyBorders),
            glassEffects = p.getBoolean("glassEffects", d.glassEffects),
            animateBg = p.getBoolean("animateBg", d.animateBg),
            corner = p.getFloat("corner", d.corner),
            fontScale = p.getFloat("fontScale", d.fontScale),
            longPressMs = p.getInt("longPressMs", d.longPressMs),
            spaceCursor = p.getBoolean("spaceCursor", d.spaceCursor),
            numberPad = p.getBoolean("numberPad", d.numberPad),
            suggestions = p.getBoolean("suggestions", d.suggestions),
            autocorrect = p.getBoolean("autocorrect", d.autocorrect),
            autoCaps = p.getBoolean("autoCaps", d.autoCaps),
            doubleSpace = p.getBoolean("doubleSpace", d.doubleSpace),
            learn = p.getBoolean("learn", d.learn),
            layouts = layouts,
            currentLayout = current,
            systemDark = isSystemDark(context),
        )
    }

    fun save(context: Context, s: KbSettings) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putString("presetId", s.presetId)
            .putFloat("blur", s.blur)
            .putFloat("alpha", s.alpha)
            .putFloat("wave", s.wave)
            .putFloat("bright", s.bright)
            .putBoolean("numberRow", s.numberRow)
            .putBoolean("symbolHints", s.symbolHints)
            .putBoolean("emojiKey", s.emojiKey)
            .putBoolean("popup", s.popup)
            .putBoolean("haptics", s.haptics)
            .putBoolean("sound", s.sound)
            .putInt("heightLevel", s.heightLevel)
            .putString("keyStyle", s.keyStyle)
            .putString("mode", s.mode)
            .putInt("accent", s.accent)
            .putBoolean("keyBorders", s.keyBorders)
            .putBoolean("glassEffects", s.glassEffects)
            .putBoolean("animateBg", s.animateBg)
            .putFloat("corner", s.corner)
            .putFloat("fontScale", s.fontScale)
            .putInt("longPressMs", s.longPressMs)
            .putBoolean("spaceCursor", s.spaceCursor)
            .putBoolean("numberPad", s.numberPad)
            .putBoolean("suggestions", s.suggestions)
            .putBoolean("autocorrect", s.autocorrect)
            .putBoolean("autoCaps", s.autoCaps)
            .putBoolean("doubleSpace", s.doubleSpace)
            .putBoolean("learn", s.learn)
            .putString("layouts", s.layouts.joinToString(","))
            .putString("currentLayout", s.currentLayout)
            .apply()
    }

    fun clearedAt(context: Context): Long =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).getLong("clearedAt", 0L)

    /** Borra lo aprendido; el teclado lo descarta también la próxima vez que se abre. */
    fun clearLearned(context: Context) {
        context.filesDir.listFiles()?.filter { it.name.startsWith("aprendizaje") }?.forEach { it.delete() }
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putLong("clearedAt", System.currentTimeMillis())
            .putString("recents", "")
            .apply()
    }

    fun loadRecents(context: Context): List<String> =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            .getString("recents", "")!!.split(' ').filter { it.isNotBlank() }

    fun saveRecents(context: Context, list: List<String>) {
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putString("recents", list.joinToString(" ")).apply()
    }
}
