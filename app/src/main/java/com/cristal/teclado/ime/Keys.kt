package com.cristal.teclado.ime

sealed interface KeyAction {
    data class Text(val text: String, val alts: List<String> = emptyList()) : KeyAction
    data object Shift : KeyAction
    data object Delete : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
    data object Emoji : KeyAction
    data class Switch(val to: Layer) : KeyAction
}

enum class Layer { Abc, Num, Sym }
enum class Panel { Keys, Emoji }
enum class ShiftMode { Off, Once, Lock }

data class KeySpec(val label: String, val action: KeyAction, val weight: Float = 1f)

/** Letras con acento: se ven manteniendo pulsada la tecla y deslizando. */
private val ALTS = mapOf(
    "a" to listOf("á", "à", "ä", "â", "ª"),
    "e" to listOf("é", "è", "ë", "ê", "€"),
    "i" to listOf("í", "ì", "ï", "î"),
    "o" to listOf("ó", "ò", "ö", "ô", "º"),
    "u" to listOf("ú", "ü", "ù", "û"),
    "n" to listOf("ñ"),
    "c" to listOf("ç"),
    "s" to listOf("ß", "$"),
    "." to listOf("?", "!", "¿", "¡", ";", ":", "…"),
    "," to listOf("'", "\"", ";", ":"),
)

private fun t(s: String) = KeySpec(s, KeyAction.Text(s, ALTS[s].orEmpty()))
private fun row(chars: String) = chars.map { t(it.toString()) }

private fun bottom(switchLabel: String, to: Layer) = listOf(
    KeySpec(switchLabel, KeyAction.Switch(to), 1.5f),
    KeySpec("emoji", KeyAction.Emoji),
    t(","),
    KeySpec("espacio", KeyAction.Space, 4.5f),
    t("."),
    KeySpec("enter", KeyAction.Enter, 1.5f),
)

private val DEL = KeySpec("borrar", KeyAction.Delete, 1.5f)

fun layout(layer: Layer): List<List<KeySpec>> = when (layer) {
    Layer.Abc -> listOf(
        row("qwertyuiop"),
        row("asdfghjklñ"),
        listOf(KeySpec("mayús", KeyAction.Shift, 1.5f)) + row("zxcvbnm") + DEL,
        bottom("?123", Layer.Num),
    )
    Layer.Num -> listOf(
        row("1234567890"),
        row("@#$%&-+()/"),
        listOf(KeySpec("=\\<", KeyAction.Switch(Layer.Sym), 1.5f)) + row("*\"':;!?") + DEL,
        bottom("ABC", Layer.Abc),
    )
    Layer.Sym -> listOf(
        row("~`|•√π÷×{}"),
        row("€£¥^°=_[]\\"),
        listOf(KeySpec("?123", KeyAction.Switch(Layer.Num), 1.5f)) + row("©®™<>…¿¡") + DEL,
        bottom("ABC", Layer.Abc),
    )
}

val EMOJI_CATEGORIES: List<Pair<String, List<String>>> = listOf(
    "Recientes" to emptyList(),
    "Caras" to "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 😊 😇 🙂 😉 😌 😍 🥰 😘 😋 😛 😜 🤪 😎 🤩 🥳 😏 😒 😔 😢 😭 😤 😡 🤯 😳 🥺 😱 🤔 🫠 🤫 😴 🤗 🙄 😬 🤐 🤒 🤠 😈 💀 👻 🤖".split(" "),
    "Gestos" to "👍 👎 👌 ✌️ 🤞 🤟 🤘 👏 🙌 👐 🤝 🙏 💪 👋 ✍️ 👀 🫶 🤙 👉 👈 ☝️ 🫡".split(" "),
    "Corazones" to "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 ✨ ⭐ 🔥 💯".split(" "),
    "Animales" to "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🦄 🐝 🦋 🐢 🐬 🐳 🌸 🌻 🌴 🌈".split(" "),
    "Comida" to "🍎 🍌 🍉 🍇 🍓 🍑 🍍 🥑 🌮 🌯 🍕 🍔 🍟 🌭 🍿 🍩 🍪 🎂 🍰 ☕ 🍺 🍷 🥤 🧉 🍦".split(" "),
    "Objetos" to "⚽ 🏀 🎮 🎧 🎸 🎤 📱 💻 📷 🎁 🎉 🎈 💡 📚 ✈️ 🚗 🏠 ⏰ 💰 🔑 🏆 🎬".split(" "),
)
