package org.example.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import org.example.app.R
import org.example.app.core.account.AccountError
import org.example.app.core.account.LinkCode
import org.example.app.ui.qr.QrImage

/**
 * Sign in on the new device: the QR code in a card, then the path on the other device as three chips. A status line shows
 * only while waiting or on error; the server row only when the server is not the default.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDeviceScreen(
    serverHost: String,
    customServer: Boolean,
    code: LinkCode?,
    expired: Boolean,
    error: AccountError?,
    canCreateAccount: Boolean,
    onNewCode: () -> Unit,
    onChangeServer: (String) -> Unit,
    onNoOldDevice: () -> Unit,
) {
    var changing by rememberSaveable { mutableStateOf(false) }
    StepPage(
        footer = {
            if (canCreateAccount) TextAction(stringResource(R.string.link_no_old_device), onNoOldDevice)
        },
    ) {
        StepTitle(stringResource(R.string.link_title), Modifier.padding(bottom = 18.dp), centered = true)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                shape = RoundedCornerShape(22.dp), color = Color.White, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(206.dp),
            ) {
                Box(Modifier.padding(8.dp), contentAlignment = Alignment.Center) {
                    if (code != null) QrImage(code.qrText, stringResource(R.string.link_qr_description), size = 190.dp)
                    else CircularProgressIndicator(Modifier.size(32.dp))
                }
            }
            Box(Modifier.padding(top = 16.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (expired || error != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccountErrorText(error ?: AccountError.LinkExpired)
                        OutlinedButton(onNewCode) { Text(stringResource(R.string.link_new_code)) }
                    }
                } else if (code != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.link_waiting), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Column(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.link_path_start), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // One line at 360 dp. Each "›" belongs to the chip after it, so a line never starts or ends with a lone one.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    PathChip(stringResource(R.string.link_path_settings))
                    PathChip(stringResource(R.string.link_path_devices), arrow = true)
                    PathChip(stringResource(R.string.link_path_link), arrow = true)
                }
            }
            if (customServer) {
                Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ic_server), contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.link_server, serverHost), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton({ changing = true }) { Text(stringResource(R.string.link_change), fontWeight = FontWeight.SemiBold) }
                }
                if (changing) {
                    ServerEntry(onDismiss = { changing = false }) { changing = false; onChangeServer(it) }
                }
            }
        }
    }
}

@Composable
private fun PathChip(text: String, arrow: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (arrow) Text("›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
        Text(
            text, Modifier.clip(RoundedCornerShape(10.dp)).background(fieldColor()).padding(horizontal = 8.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** An address field that opens under the server row, with its own confirm and cancel. Focused on open. */
@Composable
private fun ServerEntry(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StepField(
            text, { text = it }, label = stringResource(R.string.link_server, ""), placeholder = stringResource(R.string.ob_server_address_hint),
            focusRequester = focus, keyboardOptions = fieldKeyboard(KeyboardType.Uri, ImeAction.Done, autoCorrect = false),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) onConfirm(text) }),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            TextButton(onDismiss) { Text(stringResource(R.string.cancel)) }
            TextButton({ onConfirm(text) }, enabled = text.isNotBlank()) { Text(stringResource(R.string.ob_continue), fontWeight = FontWeight.SemiBold) }
        }
    }
}
