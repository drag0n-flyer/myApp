package org.example.app.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.AccountError
import org.example.app.ui.qr.PermissionedQrScanner

/**
 * Invite, and "Other server" ([addressMode]: title "Your server", placeholder "Server address", no help line): one smart field for an invite code, an invite link or a server address. [server] is a server that needs an invite
 * (chip above the field, placeholder "Invite code"). The icon scans a QR code; [scanner] is the camera view (a fake in tests).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InviteScreen(
    server: String?,
    addressMode: Boolean,
    error: AccountError?,
    notInviteLink: Boolean,
    busy: Boolean,
    onSubmit: (String) -> Unit,
    onEdited: () -> Unit,
    onRemoveServer: () -> Unit,
    scanner: @Composable (onResult: (String) -> Unit) -> Unit = { PermissionedQrScanner(it) },
) {
    var text by rememberSaveable { mutableStateOf("") }
    var scanning by rememberSaveable { mutableStateOf(false) }
    var sheet by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    // The chip appeared or went: a new field to type in.
    var shownServer by rememberSaveable { mutableStateOf(server) }
    LaunchedEffect(server) { if (server != shownServer) { shownServer = server; text = "" } }
    LaunchedEffect(scanning) { if (!scanning) focus.requestFocus() }

    if (scanning) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = STEP_MARGIN, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ob_scan_qr), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton({ scanning = false }) { Text(stringResource(R.string.cancel)) }
            }
            scanner { scanned ->
                scanning = false
                text = scanned
                onSubmit(scanned)
            }
        }
        return
    }

    val fieldError = notInviteLink || error != null
    StepPage(
        footer = { PrimaryButton(stringResource(R.string.ob_continue), { onSubmit(text) }, enabled = text.isNotBlank(), busy = busy) },
    ) {
        StepTitle(stringResource(if (addressMode) R.string.ob_server_title else R.string.ob_invite_title), Modifier.padding(bottom = 20.dp))
        if (server != null) ServerChip(server, onRemoveServer)
        StepField(
            value = text, onValueChange = { text = it; onEdited() },
            label = stringResource(if (addressMode && server == null) R.string.ob_server_hint else R.string.ob_invite_title),
            placeholder = stringResource(
                when {
                    server != null -> R.string.ob_invite_code_hint
                    addressMode -> R.string.ob_server_hint
                    else -> R.string.ob_invite_hint
                },
            ),
            focusRequester = focus, isError = fieldError,
            keyboardOptions = fieldKeyboard(KeyboardType.Uri, ImeAction.Done, autoCorrect = false),
            keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank() && !busy) onSubmit(text) }),
            trailing = {
                IconButton({ scanning = true }, Modifier.padding(end = 4.dp)) {
                    Icon(painterResource(R.drawable.ic_qr_scan), contentDescription = stringResource(R.string.ob_scan_qr), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
        when {
            notInviteLink -> ErrorLine(stringResource(R.string.ob_not_invite_link), Modifier.padding(top = 10.dp))
            error != null -> AccountErrorText(error, Modifier.padding(top = 10.dp))
            addressMode -> {}
            else -> {
                val noInvite = stringResource(R.string.ob_no_invite)
                val link = MaterialTheme.colorScheme.primary
                val help = buildAnnotatedString {
                    withLink(LinkAnnotation.Clickable("no-invite", TextLinkStyles(SpanStyle(color = link, fontWeight = FontWeight.SemiBold))) { sheet = true }) {
                        append(noInvite)
                    }
                }
                Text(help, Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp), fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Column(Modifier.fillMaxWidth().padding(start = STEP_MARGIN, end = STEP_MARGIN, bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ob_invite_only_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.ob_invite_only_text, stringResource(R.string.app_name)), fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.padding(top = 12.dp)) { PrimaryButton(stringResource(R.string.ob_ok), { sheet = false }) }
            }
        }
    }
}

/** The server a typed address named: its name and a remove button. */
@Composable
private fun ServerChip(host: String, onRemove: () -> Unit) {
    val remove = stringResource(R.string.ob_remove_server, host)
    Row(
        Modifier.padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.primaryContainer).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_server), contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(host, Modifier.padding(start = 6.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        IconButton(onRemove, Modifier.size(40.dp).semantics { contentDescription = remove; role = Role.Button }) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}
