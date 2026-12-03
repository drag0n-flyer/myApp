package org.example.app.ui.theme

/** Settings > Appearance: follow the phone, or always light or dark. Stored on the device, not per account. */
enum class Appearance {
    System, Light, Dark;

    /** Whether the app draws dark, given what the phone's own setting says. */
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark -> true
    }

    companion object {
        /** The stored name, or [System] for nothing or a name this version does not know. */
        fun fromName(name: String?): Appearance = entries.firstOrNull { it.name == name } ?: System
    }
}
