package org.example.app.ui.chat.emoji

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class EmojiLogicTest {
    private val smile = "😀"
    private val flag = "🇩🇪" // DE
    private val family = "👨‍👩‍👧‍👦"
    private val thumbsDark = "👍🏿"
    private val heart = "❤️"
    private val keycap = "1️⃣"

    @Test fun insertsAtTheCursor() {
        assertEquals(EmojiEdit("ab${smile}cd", 4), EmojiInput.insert("abcd", 2, 2, smile))
    }

    @Test fun insertsOverASelectionInEitherDirection() {
        assertEquals(EmojiEdit("a${smile}d", 3), EmojiInput.insert("abcd", 1, 3, smile))
        assertEquals(EmojiEdit("a${smile}d", 3), EmojiInput.insert("abcd", 3, 1, smile))
    }

    @Test fun insertsIntoEmptyText() {
        assertEquals(EmojiEdit(smile, 2), EmojiInput.insert("", 0, 0, smile))
    }

    @Test fun backspaceRemovesAPlainLetter() {
        assertEquals(EmojiEdit("ab", 2), EmojiInput.backspace("abc", 3, 3))
    }

    @Test fun backspaceRemovesOneEmoji() {
        assertEquals(EmojiEdit("a", 1), EmojiInput.backspace("a$smile", 3, 3))
    }

    @Test fun backspaceRemovesAFlagAsOne() {
        assertEquals(EmojiEdit("a", 1), EmojiInput.backspace("a$flag", 5, 5))
        // Two flags in a row: only the last goes.
        assertEquals(EmojiEdit(flag, 4), EmojiInput.backspace(flag + flag, 8, 8))
    }

    @Test fun backspaceRemovesAJoinedFamilyAsOne() {
        assertEquals(EmojiEdit("x", 1), EmojiInput.backspace("x$family", 1 + family.length, 1 + family.length))
    }

    @Test fun backspaceRemovesSkinToneHeartAndKeycapAsOne() {
        assertEquals(EmojiEdit("", 0), EmojiInput.backspace(thumbsDark, thumbsDark.length, thumbsDark.length))
        assertEquals(EmojiEdit("", 0), EmojiInput.backspace(heart, heart.length, heart.length))
        assertEquals(EmojiEdit("", 0), EmojiInput.backspace(keycap, keycap.length, keycap.length))
    }

    @Test fun backspaceInTheMiddleKeepsTheRest() {
        assertEquals(EmojiEdit("a$smile", 1), EmojiInput.backspace("a${family}$smile", 1 + family.length, 1 + family.length))
    }

    @Test fun backspaceDeletesTheSelection() {
        assertEquals(EmojiEdit("ad", 1), EmojiInput.backspace("abcd", 1, 3))
    }

    @Test fun backspaceAtTheStartDoesNothing() {
        assertNull(EmojiInput.backspace("abc", 0, 0))
    }

    @Test fun recentIsNewestFirstWithoutRepeats() {
        var r = emptyList<String>()
        for (e in listOf("a", "b", "c", "b")) r = RecentEmoji.record(r, e)
        assertEquals(listOf("b", "c", "a"), r)
    }

    @Test fun recentKeepsAtMost32() {
        var r = emptyList<String>()
        for (i in 1..40) r = RecentEmoji.record(r, "e$i")
        assertEquals(32, r.size)
        assertEquals("e40", r.first())
        assertEquals("e9", r.last())
        assertFalse("e8" in r)
    }

    @Test fun glyphFilterDropsWhatCannotBeDrawnAndEmptyCategories() {
        val data = mapOf(
            EmojiCategory.Smileys to listOf("a", "b"),
            EmojiCategory.Food to listOf("x"),
        )
        val out = EmojiCatalog.filtered({ it != "b" && it != "x" }, data)
        assertEquals(mapOf(EmojiCategory.Smileys to listOf("a")), out)
    }

    @Test fun theCuratedListsAreUsableSizes() {
        for ((category, list) in EmojiData.byCategory) {
            assertTrue(list.size in 60..170, "$category has ${list.size}")
            assertEquals(list.size, list.toSet().size, "$category has repeats")
        }
        assertEquals(EmojiCategory.entries.filter { it != EmojiCategory.Recent }.toSet(), EmojiData.byCategory.keys)
    }
}
