package org.example.app.ui.chat.emoji

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The emoji used last, newest first, without repeats and at most [CAP] long. */
object RecentEmoji {
    const val CAP = 32

    fun record(recent: List<String>, emoji: String): List<String> = (listOf(emoji) + recent.filter { it != emoji }).take(CAP)
}

/** The recent list kept in [prefs] (the app's shared preferences); in memory only when [prefs] is null. */
class RecentEmojiStore(private val prefs: SharedPreferences?) {
    var recent: List<String> by mutableStateOf(load())
        private set

    fun used(emoji: String) {
        recent = RecentEmoji.record(recent, emoji)
        prefs?.edit()?.putString(KEY, recent.joinToString(" "))?.apply()
    }

    private fun load(): List<String> = try {
        prefs?.getString(KEY, null)?.split(' ')?.filter { it.isNotEmpty() }?.distinct()?.take(RecentEmoji.CAP).orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        const val FILE = "emoji"
        private const val KEY = "recent"
    }
}
