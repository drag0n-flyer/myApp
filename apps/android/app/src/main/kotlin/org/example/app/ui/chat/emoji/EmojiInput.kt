package org.example.app.ui.chat.emoji

/** The text and cursor after an edit. */
data class EmojiEdit(val text: String, val cursor: Int)

/** Edits the message text for the emoji panel: insert at the cursor, and delete one whole character cluster. */
object EmojiInput {
    private const val ZWJ = 0x200D

    /** Puts [emoji] at the cursor, replacing the selection [selStart]..[selEnd] (either order). */
    fun insert(text: String, selStart: Int, selEnd: Int, emoji: String): EmojiEdit {
        val a = minOf(selStart, selEnd).coerceIn(0, text.length)
        val b = maxOf(selStart, selEnd).coerceIn(0, text.length)
        return EmojiEdit(text.substring(0, a) + emoji + text.substring(b), a + emoji.length)
    }

    /** Deletes the selection, or the one character cluster before the cursor. Returns null when nothing can be deleted. */
    fun backspace(text: String, selStart: Int, selEnd: Int): EmojiEdit? {
        val a = minOf(selStart, selEnd).coerceIn(0, text.length)
        val b = maxOf(selStart, selEnd).coerceIn(0, text.length)
        if (a != b) return EmojiEdit(text.removeRange(a, b), a)
        if (a == 0) return null
        val start = clusterStart(text, a)
        return EmojiEdit(text.removeRange(start, a), start)
    }

    /** Where the character cluster that ends at [end] starts: flags, skin tones, keycaps, tags and joined emoji are one. */
    fun clusterStart(text: String, end: Int): Int {
        var start = prev(text, end)
        while (true) {
            val cp = text.codePointAt(start)
            if (isExtender(cp) || cp == ZWJ) {
                if (start == 0) return 0
                start = prev(text, start)
                continue
            }
            if (isRegionalIndicator(cp)) {
                var run = 1
                var p = start
                while (p > 0 && isRegionalIndicator(text.codePointBefore(p))) { p = prev(text, p); run++ }
                // Flags are pairs counted from the start of the run: an even position closes a pair.
                return if (run % 2 == 0) prev(text, start) else start
            }
            if (start > 0 && text.codePointBefore(start) == ZWJ) {
                start = prev(text, start)
                continue
            }
            return start
        }
    }

    private fun prev(text: String, index: Int) = index - Character.charCount(text.codePointBefore(index))

    private fun isRegionalIndicator(cp: Int) = cp in 0x1F1E6..0x1F1FF

    private fun isExtender(cp: Int) =
        cp in 0xFE00..0xFE0F || cp in 0x1F3FB..0x1F3FF || cp == 0x20E3 || cp in 0xE0020..0xE007F || cp in 0x0300..0x036F
}
