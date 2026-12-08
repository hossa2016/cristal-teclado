package com.cristal.teclado.ime

import com.cristal.teclado.KbSettings

sealed interface KeyAction {
    data class Text(val text: String, val alts: List<String> = emptyList()) : KeyAction
    data object Shift : KeyAction
    data object Delete : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
    data object Emoji : KeyAction
    data object Language : KeyAction
    data object Gap : KeyAction
    data class Switch(val to: Layer) : KeyAction
}

enum class Layer { Abc, Num, Sym, Pad }
enum class Panel { Keys, Emoji }
enum class ShiftMode { Off, Once, Lock }

/** [hint] es el símbolo pequeño que se ve en la esquina y sale con pulsación larga. */
data class KeySpec(
    val label: String,
    val action: KeyAction,
    val weight: Float = 1f,
    val hint: String? = null,
)

/** Acentos y variantes: pulsación larga y deslizar. */
private val ACCENTS = mapOf(
    "a" to listOf("á", "à", "ä", "â", "ã", "ª"),
    "e" to listOf("é", "è", "ë", "ê", "€"),
    "i" to listOf("í", "ì", "ï", "î"),
    "o" to listOf("ó", "ò", "ö", "ô", "õ", "º"),
    "u" to listOf("ú", "ü", "ù", "û"),
    "n" to listOf("ñ"),
    "c" to listOf("ç"),
    "s" to listOf("ß"),
    "y" to listOf("ÿ"),
    "." to listOf("?", "!", "¿", "¡", ";", ":", "…"),
    "," to listOf("'", "\"", ";", ":"),
)

// Símbolos por posición, como en Gboard: no dependen del idioma.
private const val TOP_DIGITS = "1234567890"
private const val TOP_SYMBOLS = "%\\|=[]<>{}"
private const val MID_SYMBOLS = "@#\$_&-+()/"
private const val LOW_SYMBOLS = "*\"':;!?"

private fun letter(c: String, hint: String?): KeySpec {
    val alts = buildList {
        if (hint != null) add(hint)
        addAll(ACCENTS[c].orEmpty())
    }
    return KeySpec(c, KeyAction.Text(c, alts), hint = hint)
}

private fun plain(chars: String) = chars.map { KeySpec(it.toString(), KeyAction.Text(it.toString(), ACCENTS[it.toString()].orEmpty())) }

/** Fila corta (9 teclas): medio hueco a cada lado para que quede centrada. */
private fun centered(keys: List<KeySpec>, target: Int): List<KeySpec> {
    val missing = target - keys.size
    if (missing <= 0) return keys
    val gap = KeySpec("", KeyAction.Gap, missing / 2f)
    return listOf(gap) + keys + gap
}

private fun bottomRow(s: KbSettings, switchLabel: String, to: Layer): List<KeySpec> {
    val multi = s.layouts.size > 1
    var spaceWeight = 4.5f
    if (!s.emojiKey) spaceWeight += 1f
    if (multi) spaceWeight -= 1f
    return buildList {
        add(KeySpec(switchLabel, KeyAction.Switch(to), 1.5f))
        if (s.emojiKey) add(KeySpec("emoji", KeyAction.Emoji))
        if (multi) add(KeySpec("idioma", KeyAction.Language))
        add(KeySpec(",", KeyAction.Text(",", ACCENTS[","].orEmpty())))
        add(KeySpec(s.layout.spaceLabel, KeyAction.Space, spaceWeight))
        add(KeySpec(".", KeyAction.Text(".", ACCENTS["."].orEmpty())))
        add(KeySpec("enter", KeyAction.Enter, 1.5f))
    }
}

private val DEL = KeySpec("borrar", KeyAction.Delete, 1.5f)

fun keyRows(layer: Layer, s: KbSettings): List<List<KeySpec>> = when (layer) {
    Layer.Abc -> {
        val r = s.layout.rows
        val width = r.take(2).maxOf { it.length }
        val showHints = s.symbolHints
        val top = r[0].mapIndexed { i, c ->
            val h = if (s.numberRow) TOP_SYMBOLS.getOrNull(i) else TOP_DIGITS.getOrNull(i)
            letter(c.toString(), h?.toString()).let { if (showHints) it else it.copy(hint = null) }
        }
        val mid = r[1].mapIndexed { i, c ->
            letter(c.toString(), MID_SYMBOLS.getOrNull(i)?.toString()).let { if (showHints) it else it.copy(hint = null) }
        }
        val low = r[2].mapIndexed { i, c ->
            letter(c.toString(), LOW_SYMBOLS.getOrNull(i)?.toString()).let { if (showHints) it else it.copy(hint = null) }
        }
        buildList {
            if (s.numberRow) add(plain(TOP_DIGITS))
            add(centered(top, width))
            add(centered(mid, width))
            add(listOf(KeySpec("mayús", KeyAction.Shift, 1.5f)) + low + DEL)
            add(bottomRow(s, "?123", Layer.Num))
        }
    }
    Layer.Num -> listOf(
        plain("1234567890"),
        plain("@#$%&-+()/"),
        listOf(KeySpec("=\\<", KeyAction.Switch(Layer.Sym), 1.5f)) + plain("*\"':;!?") + DEL,
        bottomRow(s, "ABC", Layer.Abc),
    )
    Layer.Sym -> listOf(
        plain("~`|•√π÷×{}"),
        plain("€£¥^°=_[]\\"),
        listOf(KeySpec("?123", KeyAction.Switch(Layer.Num), 1.5f)) + plain("©®™<>…¿¡") + DEL,
        bottomRow(s, "ABC", Layer.Abc),
    )
    Layer.Pad -> numberPadRows()
}

/** Teclado numérico grande para campos de número o teléfono. */
fun numberPadRows(): List<List<KeySpec>> = listOf(
    plain("123") + KeySpec("-", KeyAction.Text("-")),
    plain("456") + KeySpec(",", KeyAction.Text(",")),
    plain("789") + DEL.copy(weight = 1f),
    listOf(
        KeySpec("ABC", KeyAction.Switch(Layer.Abc)),
        KeySpec("0", KeyAction.Text("0")),
        KeySpec(".", KeyAction.Text(".")),
        KeySpec("enter", KeyAction.Enter),
    ),
)

val EMOJI_CATEGORIES: List<Pair<String, List<String>>> = listOf(
    "Recientes" to emptyList(),
    "Caras" to "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 😊 😇 🙂 😉 😌 😍 🥰 😘 😋 😛 😜 🤪 😎 🤩 🥳 😏 😒 😔 😢 😭 😤 😡 🤯 😳 🥺 😱 🤔 🫠 🤫 😴 🤗 🙄 😬 🤐 🤒 🤠 😈 💀 👻 🤖".split(" "),
    "Gestos" to "👍 👎 👌 ✌️ 🤞 🤟 🤘 👏 🙌 👐 🤝 🙏 💪 👋 ✍️ 👀 🫶 🤙 👉 👈 ☝️ 🫡".split(" "),
    "Corazones" to "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🔥 💯".split(" "),
    "Animales" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🦄 🐝 🦋 🐢 🐬 🐳 🌸 🌻 🌴 🌈".split(" "),
    "Comida" to "🍎 🍌 🍉 🍇 🍓 🍑 🍍 🥑 🌮 🌯 🍕 🍔 🍟 🌭 🍿 🍩 🍪 🎂 🍰 ☕ 🍺 🍷 🥤 🧉 🍦".split(" "),
    "Objetos" to "⚽ 🏀 🎮 🎧 🎸 🎤 📱 💻 📷 🎁 🎉 🎈 💡 📚 ✈️ 🚗 🏠 ⏰ 💰 🔑 🏆 🎬".split(" "),
)
