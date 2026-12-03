package org.example.app.core.account

import kotlin.random.Random

/** Turns text in any script into Latin letters. The phone's own transliterator sits behind this; tests use fakes. */
fun interface Latinizer {
    fun toLatin(text: String): String

    companion object {
        /** No transliteration: non-Latin names get no suggestion. */
        val None = Latinizer { it }
    }
}

/** The username offered from a typed name. */
object UsernameSuggestion {
    private const val MIN = 3
    private const val MAX = 32

    /**
     * Latin letters, lower case, keeping `a-z 0-9 _`; it must start with a letter (leading digits and underscores are dropped)
     * and be 3 to 32 characters (longer is cut). Null when nothing usable is left.
     */
    fun from(name: String, latinizer: Latinizer = Latinizer.None): String? {
        val latin = try { latinizer.toLatin(name) } catch (_: Exception) { name }
        val kept = latin.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
        val start = kept.indexOfFirst { it in 'a'..'z' }
        if (start < 0) return null
        val result = kept.substring(start).take(MAX)
        return result.takeIf { it.length >= MIN }
    }

    /** [base] with two random digits, for when [base] is taken; still within 32 characters. */
    fun withDigits(base: String, random: Random = Random.Default): String =
        base.take(MAX - 2) + random.nextInt(0, 100).toString().padStart(2, '0')
}
