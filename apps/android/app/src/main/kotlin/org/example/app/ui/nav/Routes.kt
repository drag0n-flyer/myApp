package org.example.app.ui.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.example.app.R

/** The four bottom tabs, in order: Chats, Calls, Contacts, Settings. */
enum class MainTab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    Chats("chats", R.string.tab_chats, R.drawable.ic_chats),
    Calls("calls", R.string.tab_calls, R.drawable.ic_calls),
    Contacts("contacts", R.string.tab_contacts, R.drawable.ic_contacts),
    Settings("settings", R.string.tab_settings, R.drawable.ic_settings);

    companion object {
        val start = Chats
        fun fromRoute(route: String?): MainTab? = entries.firstOrNull { it.route == route }
    }
}
