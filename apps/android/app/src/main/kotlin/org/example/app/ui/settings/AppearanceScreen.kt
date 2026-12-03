package org.example.app.ui.settings

import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.example.app.R
import org.example.app.ui.theme.Appearance

/** The words for a choice. */
internal fun Appearance.titleRes(): Int = when (this) {
    Appearance.System -> R.string.appearance_system
    Appearance.Light -> R.string.appearance_light
    Appearance.Dark -> R.string.appearance_dark
}

/** Settings > Appearance: System, Light or Dark, applied at once. */
@Composable
fun AppearanceScreen(settings: SettingsStore, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val current by settings.appearance.collectAsStateWithLifecycle()
    SettingsPage(stringResource(R.string.settings_appearance), onBack, modifier) {
        cardItem {
            for (choice in Appearance.entries) row {
                RadioRow(stringResource(choice.titleRes()), null, current == choice) { settings.setAppearance(choice) }
            }
        }
    }
}
