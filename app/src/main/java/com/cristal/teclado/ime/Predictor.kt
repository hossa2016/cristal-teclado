package com.cristal.teclado.ime

import android.content.Context
import java.io.File
import java.text.Normalizer

/**
 * Predicción en el teléfono, sin red:
 * - completa la palabra actual por prefijo (sin importar acentos),
 * - corrige errores de una letra y acentos olvidados ("tambien" → "también"),
 * - sugiere la siguiente palabra con lo que la persona suele escribir,
 * - aprende palabras y pares de palabras nuevas.
 */
class Predictor(private val context: Context, val lang: String) {
    private val base = HashMap<String, Int>()
    private val user = HashMap<String, Int>()
    private val bigrams = HashMap<String, HashMap<String, Int>>()
    private val userFile = File(context.filesDir, "aprendizaje_$lang.tsv")
    private var dirty = false

    init {
        runCatching {
            val words = context.assets.open("dict_$lang.txt").bufferedReader().useLines { lines ->
                lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toList()
            }
            words.forEachIndexed { i, w -> base.putIfAbsent(w, words.size - i) }
        }
        loadUser()
    }

    private fun score(w: String) = (base[w] ?: 0) + (user[w] ?: 0) * 300

    private fun candidates(): Set<String> = base.keys + user.keys

    fun isKnown(word: String): Boolean {
        val lc = word.lowercase()
        return base.containsKey(lc) || user.containsKey(lc)
    }

    /** Hasta 3 sugerencias; la primera es la mejor. */
    fun suggest(before: String, capitalize: Boolean): List<String> {
        val cur = WORD_END.find(before)?.value ?: ""
        val out = LinkedHashSet<String>()
        if (cur.isNotEmpty()) {
            val lc = cur.lowercase()
            val n = norm(lc)
            val fix = correction(cur)
            if (fix != null) out += fix
            candidates()
                .filter { it != lc && it.length > lc.length && norm(it).startsWith(n) }
                .sortedByDescending(::score)
                .take(3)
                .forEach { out += matchCase(cur, it) }
            // Si vamos a corregir, también ofrecemos lo que escribió tal cual.
            if (fix != null) {
                val list = out.take(2).toMutableList()
                list += cur
                return list
            }
            return out.take(3).toList()
        }
        val prev = lastWord(before)
        bigrams[prev]?.entries?.sortedByDescending { it.value }?.take(3)?.forEach { out += it.key }
        val start = before.isBlank() || before.trimEnd().lastOrNull() in setOf('.', '!', '?', '\n')
        if (lang == "es") {
            NEXT[prev]?.forEach { out += it }
            (if (start) STARTERS else COMMON).forEach { out += it }
        } else if (lang == "en") {
            (if (start) EN_STARTERS else EN_COMMON).forEach { out += it }
        }
        val list = out.take(3)
        return if (capitalize) list.map(::cap) else list
    }

    /** Devuelve la palabra corregida, o null si no hace falta corregir. */
    fun correction(word: String): String? {
        val lc = word.lowercase()
        if (lc.length < 2 || !lc.all { it.isLetter() } || isKnown(lc)) return null
        val n = norm(lc)
        var best: String? = null
        var bestScore = 0
        for (c in candidates()) {
            val nc = norm(c)
            val s = when {
                nc == n -> score(c) + 1_000_000                                // solo faltaba el acento
                lc.length >= 4 && withinOneEdit(n, nc) && (base[c] ?: 0) > 0 -> score(c)
                else -> 0
            }
            if (s > bestScore) {
                bestScore = s
                best = c
            }
        }
        return best?.let { matchCase(word, it) }
    }

    fun learn(prev: String, word: String) {
        val w = clean(word)
        if (w.isEmpty() || !w.any { it.isLetter() }) return
        user[w] = (user[w] ?: 0) + 1
        val p = clean(prev)
        if (p.isNotEmpty()) {
            val m = bigrams.getOrPut(p) { HashMap() }
            m[w] = (m[w] ?: 0) + 1
        }
        dirty = true
    }

    fun save() {
        if (!dirty) return
        runCatching {
            val sb = StringBuilder()
            user.entries.sortedByDescending { it.value }.take(5000)
                .forEach { sb.append("u\t").append(it.key).append('\t').append(it.value).append('\n') }
            bigrams.entries.take(5000).forEach { (p, m) ->
                m.entries.sortedByDescending { it.value }.take(8).forEach {
                    sb.append("b\t").append(p).append('\t').append(it.key).append('\t').append(it.value).append('\n')
                }
            }
            userFile.writeText(sb.toString())
            dirty = false
        }
    }

    fun clearLearned() {
        user.clear()
        bigrams.clear()
        userFile.delete()
        dirty = false
    }

    private fun loadUser() {
        if (!userFile.exists()) return
        runCatching {
            userFile.forEachLine { line ->
                val f = line.split('\t')
                when {
                    f.size == 3 && f[0] == "u" -> user[f[1]] = f[2].toIntOrNull() ?: 1
                    f.size == 4 && f[0] == "b" ->
                        bigrams.getOrPut(f[1]) { HashMap() }[f[2]] = f[3].toIntOrNull() ?: 1
                }
            }
        }
    }

    companion object {
        val WORD_END = Regex("[\\p{L}\\p{M}'’]+$")

        fun lastWord(before: String): String =
            clean(before.trimEnd().split(Regex("\\s+")).lastOrNull() ?: "")

        fun clean(w: String) = w.lowercase().trim { !it.isLetterOrDigit() }

        fun norm(s: String): String =
            Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

        fun cap(w: String) = if (w.isEmpty() || w[0] == '¿' || w[0] == '¡') w else w[0].uppercaseChar() + w.substring(1)

        fun matchCase(src: String, w: String): String = when {
            src.length > 1 && src.all { !it.isLetter() || it.isUpperCase() } -> w.uppercase()
            src.firstOrNull()?.isUpperCase() == true -> cap(w)
            else -> w
        }

        fun withinOneEdit(a: String, b: String): Boolean {
            if (kotlin.math.abs(a.length - b.length) > 1) return false
            var i = 0
            var j = 0
            var d = 0
            while (i < a.length && j < b.length) {
                if (a[i] == b[j]) { i++; j++; continue }
                if (++d > 1) return false
                when {
                    a.length > b.length -> i++
                    b.length > a.length -> j++
                    else -> { i++; j++ }
                }
            }
            return d + (a.length - i) + (b.length - j) <= 1
        }

        private val EN_STARTERS = listOf("I", "the", "hi", "thanks", "yes", "ok")
        private val EN_COMMON = listOf("the", "to", "and", "a", "of", "you")
        private val STARTERS = listOf("hola", "sí", "gracias", "no", "bueno", "ya")
        private val COMMON = listOf("que", "de", "y", "a", "en", "no")
        private val NEXT = mapOf(
            "hola" to listOf("¿cómo", "qué", "buenos"),
            "cómo" to listOf("estás", "vas", "te"),
            "buenos" to listOf("días", "noches"),
            "buenas" to listOf("noches", "tardes"),
            "muchas" to listOf("gracias"),
            "gracias" to listOf("por", "a", "igualmente"),
            "de" to listOf("nada", "verdad", "acuerdo"),
            "qué" to listOf("tal", "haces", "bien"),
            "te" to listOf("quiero", "llamo", "escribo"),
            "nos" to listOf("vemos", "vamos"),
            "por" to listOf("favor", "qué", "cierto"),
            "estoy" to listOf("bien", "en", "llegando"),
            "muy" to listOf("bien", "bueno", "rápido"),
            "lo" to listOf("siento", "sé", "que"),
            "me" to listOf("encanta", "gusta", "parece"),
            "ya" to listOf("voy", "llegué", "está"),
            "en" to listOf("casa", "la", "el"),
            "sí" to listOf("claro", "vale", "gracias"),
            "no" to listOf("sé", "te", "pasa"),
            "tal" to listOf("vez"),
            "fin" to listOf("de"),
            "es" to listOf("que", "muy", "verdad"),
            "está" to listOf("bien", "muy", "aquí"),
            "voy" to listOf("a", "en", "para"),
            "feliz" to listOf("cumpleaños", "día", "navidad"),
        )
    }
}
