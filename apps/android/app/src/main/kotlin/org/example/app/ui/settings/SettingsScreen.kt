package org.example.app.ui.settings

import androidx.compose.ui.semantics.Role
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.core.account.ConnectionStatus
import org.example.app.core.chats.Contact
import org.example.app.ui.usernameText
import org.example.app.ui.Avatar

/** The pages the Settings tab opens. */
enum class SettingsPage(val route: String, @StringRes val title: Int, @DrawableRes val icon: Int, @StringRes val subtitle: Int) {
    Privacy("settings/privacy", R.string.settings_privacy, R.drawable.ic_lock, R.string.settings_privacy_sub),
    ChatFolders("settings/folders", R.string.settings_chats, R.drawable.ic_chats, R.string.settings_chats_sub),
    Appearance("settings/appearance", R.string.settings_appearance, R.drawable.ic_palette, R.string.settings_appearance_sub),
    Notifications("settings/notifications", R.string.settings_notifications, R.drawable.ic_bell, R.string.settings_notifications_sub),
    DataStorage("settings/data", R.string.settings_data, R.drawable.ic_data_usage, R.string.settings_data_sub),
    CallsAudio("settings/audio", R.string.settings_calls_audio, R.drawable.ic_volume_up, R.string.settings_calls_audio_sub),
    LinkedDevices("settings/devices", R.string.settings_linked_devices, R.drawable.ic_link, R.string.settings_devices_sub),
    Server("settings/server", R.string.settings_server, R.drawable.ic_server, R.string.settings_server_sub),
    Help("settings/help", R.string.settings_help, R.drawable.ic_help, R.string.settings_help_sub),
    Licenses("settings/licenses", R.string.settings_licenses, R.drawable.ic_file, R.string.settings_licenses_sub);

    companion object {
        /** Preferences first, then devices and server, then the about row. The Account row above them opens the profile. */
        val groups: List<List<SettingsPage>> = listOf(
            listOf(Privacy, ChatFolders, Appearance, Notifications, DataStorage, CallsAudio),
            listOf(LinkedDevices, Server),
            listOf(Help, Licenses),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    me: Contact,
    serverHost: String,
    linkedDevices: Int,
    onOpen: (SettingsPage) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_settings), fontWeight = FontWeight.SemiBold) }, scrollBehavior = scroll) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                val profile = stringResource(R.string.settings_profile)
                ListItem(
                    modifier = Modifier.fillMaxWidth().clickable(onClickLabel = profile, role = Role.Button, onClick = onOpenProfile).padding(vertical = 8.dp),
                    leadingContent = { Avatar(me.displayName, size = 64.dp, colorKey = me.id) },
                    headlineContent = { Text(me.displayName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(usernameText(me.username), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { Chevron() },
                )
            }
            item {
                SettingsRow(R.drawable.ic_person, stringResource(R.string.settings_account), stringResource(R.string.settings_account_sub), onClick = onOpenProfile)
            }
            for (group in SettingsPage.groups) {
                item(key = "divider-" + group.first().name) { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant) }
                items(group, key = { it.name }) { page ->
                    val sub = when (page) {
                        SettingsPage.Server -> serverHost
                        SettingsPage.LinkedDevices -> pluralStringResource(R.plurals.settings_devices_count, linkedDevices, linkedDevices)
                        else -> stringResource(page.subtitle)
                    }
                    SettingsRow(page.icon, stringResource(page.title), sub) { onOpen(page) }
                }
            }
        }
    }
}

/** One row of the settings list: a plain icon, the title, a one-line summary, no card. */
@Composable
internal fun SettingsRow(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClickLabel = title, role = Role.Button, onClick = onClick),
        leadingContent = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp)) },
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
    )
}

@Composable
private fun Chevron() {
    Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun ServerScreen(host: String, onBack: () -> Unit, modifier: Modifier = Modifier, status: ConnectionStatus = ConnectionStatus.Connected) {
    SettingsPage(stringResource(R.string.settings_server), onBack, modifier) {
        item {
            ListItem(headlineContent = { Text(stringResource(R.string.server_address)) }, trailingContent = { Text(host) })
        }
        item {
            val text = stringResource(
                when (status) {
                    ConnectionStatus.Connected -> R.string.server_connected
                    ConnectionStatus.Connecting -> R.string.status_connecting
                    ConnectionStatus.Offline -> R.string.status_offline
                    ConnectionStatus.Suspended -> R.string.status_suspended
                },
            )
            ListItem(headlineContent = { Text(stringResource(R.string.server_status)) }, trailingContent = { Text(text) })
        }
        item { FooterText(stringResource(R.string.server_footer)) }
    }
}
