package org.example.app.core.account

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UsernameSuggestionTest {
    @Test fun lowercasesAndDropsSpaces() {
        assertEquals("shimul", UsernameSuggestion.from("Shimul"))
        assertEquals("shimuldas", UsernameSuggestion.from("Shimul Das"))
    }

    @Test fun keepsDigitsAndUnderscoresButDropsOtherMarks() {
        assertEquals("a_b2", UsernameSuggestion.from("A_B-2!"))
        assertEquals("oreilly", UsernameSuggestion.from("O'Reilly"))
    }

    @Test fun mustStartWithALetter() {
        assertEquals("abc", UsernameSuggestion.from("123abc"))
        assertEquals("abc", UsernameSuggestion.from("__abc"))
        assertNull(UsernameSuggestion.from("12345"))
    }

    @Test fun needsThreeCharacters() {
        assertNull(UsernameSuggestion.from("Al"))
        assertEquals("ali", UsernameSuggestion.from("Ali"))
    }

    @Test fun cutsAtThirtyTwo() {
        assertEquals(32, UsernameSuggestion.from("a".repeat(50))!!.length)
    }

    @Test fun emptyOrNonLatinWithoutATransliteratorHasNoSuggestion() {
        assertNull(UsernameSuggestion.from(""))
        assertNull(UsernameSuggestion.from("   "))
        assertNull(UsernameSuggestion.from("শিমুল"))
        assertNull(UsernameSuggestion.from("😀😀😀"))
    }

    @Test fun usesTheTransliteratorBeforeFiltering() {
        val fake = Latinizer { if (it == "শিমুল") "Shimul" else if (it == "Zoë") "Zoe" else it }
        assertEquals("shimul", UsernameSuggestion.from("শিমুল", fake))
        assertEquals("zoe", UsernameSuggestion.from("Zoë", fake))
    }

    @Test fun aTransliteratorThatThrowsFallsBackToTheTypedText() {
        val broken = Latinizer { error("no data") }
        assertEquals("ali", UsernameSuggestion.from("Ali", broken))
    }

    @Test fun twoDigitsAreAddedWithinThirtyTwo() {
        val r = UsernameSuggestion.withDigits("shimul", Random(1))
        assertTrue(Regex("shimul[0-9]{2}").matches(r), r)
        val long = UsernameSuggestion.withDigits("a".repeat(32), Random(2))
        assertEquals(32, long.length)
        assertTrue(UsernameCheck.isValid(long))
    }
}
