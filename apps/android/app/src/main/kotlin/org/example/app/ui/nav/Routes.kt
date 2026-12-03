package org.example.app.ui.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.example.app.R

/** The four bottom tabs, in order: Chats, Calls, Contacts, Settings. [icon] (filled) is the selected one, [iconOutline] the others. */
enum class MainTab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val iconOutline: Int) {
    Chats("chats", R.string.tab_chats, R.drawable.ic_chats, R.drawable.ic_tab_chats_outline),
    Calls("calls", R.string.tab_calls, R.drawable.ic_calls, R.drawable.ic_tab_calls_outline),
    Contacts("contacts", R.string.tab_contacts, R.drawable.ic_contacts, R.drawable.ic_tab_contacts_outline),
    Settings("settings", R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_tab_settings_outline);

    companion object {
        val start = Chats
        fun fromRoute(route: String?): MainTab? = entries.firstOrNull { it.route == route }
    }
}
