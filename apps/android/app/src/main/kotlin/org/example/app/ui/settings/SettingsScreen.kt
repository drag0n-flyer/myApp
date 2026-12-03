package org.example.app.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.core.account.ConnectionStatus
import org.example.app.core.chats.Contact
import org.example.app.ui.Avatar
import org.example.app.ui.theme.SettingsTileColors
import org.example.app.ui.theme.appColors
import org.example.app.ui.usernameText

/** The pages the Settings tab opens; [tile] picks the row's icon-tile colour (same colour per row as on iPhone). */
enum class SettingsPage(
    val route: String,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val tile: (SettingsTileColors) -> Color,
) {
    Privacy("settings/privacy", R.string.settings_privacy, R.drawable.ic_lock, { it.blue }),
    LinkedDevices("settings/devices", R.string.settings_linked_devices, R.drawable.ic_link, { it.green }),
    Server("settings/server", R.string.settings_server, R.drawable.ic_server, { it.indigo }),
    ChatFolders("settings/folders", R.string.settings_folders, R.drawable.ic_folder, { it.orange }),
    Appearance("settings/appearance", R.string.settings_appearance, R.drawable.ic_palette, { it.purple }),
    Notifications("settings/notifications", R.string.settings_notifications, R.drawable.ic_bell, { it.red }),
    DataStorage("settings/data", R.string.settings_data, R.drawable.ic_data_usage, { it.teal }),
    CallsAudio("settings/audio", R.string.settings_calls_audio, R.drawable.ic_waveform, { it.pink }),
    Help("settings/help", R.string.settings_help, R.drawable.ic_help, { it.blue }),
    Licenses("settings/licenses", R.string.settings_licenses, R.drawable.ic_file, { it.gray });

    companion object {
        /** The same groups and order as the iPhone Settings; the profile card above them opens the profile. */
        val groups: List<List<SettingsPage>> = listOf(
            listOf(Privacy, LinkedDevices, Server),
            listOf(ChatFolders, Appearance, Notifications),
            listOf(DataStorage, CallsAudio),
            listOf(Help, Licenses),
        )
    }
}

/**
 * The Settings root: the profile card, then rounded cards of rows with colour tiles. [dataLabel] is the call data mode
 * shown beside "Storage and data" (null hides it).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    me: Contact,
    serverHost: String,
    linkedDevices: Int,
    onOpen: (SettingsPage) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
    connection: ConnectionStatus = ConnectionStatus.Connected,
    dataLabel: String? = null,
) {
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val tiles = appColors().tiles
    Scaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = appColors().groupedBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val page = appColors().groupedBackground
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings), fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)) {
            item(key = "profile") { ProfileCard(me, onOpenProfile) }
            for (group in SettingsPage.groups) {
                cardItem(key = "group-" + group.first().name, tiled = true) {
                    for (page in group) row {
                        val value = when (page) {
                            SettingsPage.Server -> serverHost
                            SettingsPage.LinkedDevices -> linkedDevices.toString()
                            SettingsPage.DataStorage -> dataLabel
                            else -> null
                        }
                        val dot = if (page == SettingsPage.Server) connection.dotColor() else null
                        SettingsRow(page.icon, page.tile(tiles), stringResource(page.title), value, dot) { onOpen(page) }
                    }
                }
            }
        }
    }
}

/** The status dot beside the server host: accent when connected, danger when suspended, grey otherwise. */
@Composable
private fun ConnectionStatus.dotColor(): Color = when (this) {
    ConnectionStatus.Connected -> MaterialTheme.colorScheme.primary
    ConnectionStatus.Suspended -> appColors().danger
    ConnectionStatus.Connecting, ConnectionStatus.Offline -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** The top card: avatar, name, username, a hint, chevron. Opens the profile page. */
@Composable
private fun ProfileCard(me: Contact, onOpenProfile: () -> Unit) {
    val profile = stringResource(R.string.settings_profile)
    val avatar = 64.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = SettingsDims.Edge, vertical = SettingsDims.Gap / 2),
        shape = RoundedCornerShape(SettingsDims.CardRadius),
        color = appColors().groupedCard,
    ) {
        Row(
            Modifier.clickable(onClickLabel = profile, role = Role.Button, onClick = onOpenProfile)
                .defaultMinSize(minHeight = 88.dp).padding(horizontal = SettingsDims.RowPadding, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Avatar(me.displayName, size = avatar, colorKey = me.id)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(me.displayName, style = MaterialTheme.typography.titleLarge)
                Text(usernameText(me.username), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ServerScreen(host: String, onBack: () -> Unit, modifier: Modifier = Modifier, status: ConnectionStatus = ConnectionStatus.Connected) {
    SettingsPage(stringResource(R.string.settings_server), onBack, modifier) {
        cardItem {
            row { SettingsItem(stringResource(R.string.server_address), value = host) }
            row {
                val text = stringResource(
                    when (status) {
                        ConnectionStatus.Connected -> R.string.server_connected
                        ConnectionStatus.Connecting -> R.string.status_connecting
                        ConnectionStatus.Offline -> R.string.status_offline
                        ConnectionStatus.Suspended -> R.string.status_suspended
                    },
                )
                SettingsItem(stringResource(R.string.server_status), value = text, valueDot = status.dotColor())
            }
        }
        item { FooterText(stringResource(R.string.server_footer)) }
    }
}
