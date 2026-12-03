package org.example.app.ui.chatlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.ConnectionStatus

/** A thin banner under the app bar, only while the app is not connected: "Connecting…" or "No connection". Nothing when connected. */
@Composable
fun ConnectionBanner(status: ConnectionStatus, modifier: Modifier = Modifier) {
    if (status == ConnectionStatus.Connected) return
    val label = stringResource(
        when (status) {
            ConnectionStatus.Connecting -> R.string.status_connecting
            ConnectionStatus.Suspended -> R.string.status_suspended
            else -> R.string.status_offline
        },
    )
    val suspended = status == ConnectionStatus.Suspended
    // The suspended notice is an important sentence: error-container colours, body size, wraps at any text size.
    val container = if (suspended) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainer
    val content = if (suspended) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(modifier.fillMaxWidth(), color = container) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = if (suspended) 12.dp else 6.dp).semantics(mergeDescendants = true) { contentDescription = label },
            verticalAlignment = if (suspended) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (suspended) 12.dp else 8.dp),
        ) {
            if (status == ConnectionStatus.Connecting) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp)
            } else {
                Icon(painterResource(R.drawable.ic_warning), contentDescription = null, modifier = Modifier.size(if (suspended) 20.dp else 14.dp), tint = content)
            }
            if (suspended) Text(label, style = MaterialTheme.typography.bodyMedium, color = content, modifier = Modifier.weight(1f))
            else Text(label, fontSize = 12.sp, color = content, maxLines = 1)
        }
    }
}
