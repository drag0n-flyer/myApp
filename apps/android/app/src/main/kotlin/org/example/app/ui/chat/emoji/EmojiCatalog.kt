package org.example.app.ui.chat.emoji

/** The emoji the panel shows. */
object EmojiCatalog {
    /** [EmojiData] without every emoji [hasGlyph] says the device cannot draw, and without categories left empty. */
    fun filtered(hasGlyph: (String) -> Boolean, data: Map<EmojiCategory, List<String>> = EmojiData.byCategory): Map<EmojiCategory, List<String>> =
        data.mapValues { (_, list) -> list.filter(hasGlyph) }.filterValues { it.isNotEmpty() }

    /** [filtered] for this device, using [android.graphics.Paint.hasGlyph]. */
    fun forThisDevice(): Map<EmojiCategory, List<String>> {
        val paint = android.graphics.Paint()
        return filtered(hasGlyph = { paint.hasGlyph(it) })
    }
}
