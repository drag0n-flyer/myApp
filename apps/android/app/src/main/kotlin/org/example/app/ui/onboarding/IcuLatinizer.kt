package org.example.app.ui.onboarding

import android.icu.text.Transliterator
import org.example.app.core.account.Latinizer

/** The phone's own transliterator: any script to plain Latin letters. Falls back to no change if it is missing. */
fun icuLatinizer(): Latinizer {
    val t = runCatching { Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull() ?: return Latinizer.None
    return Latinizer { text -> runCatching { t.transliterate(text) }.getOrDefault(text) }
}
