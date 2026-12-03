package org.example.app.ui.onboarding

import androidx.compose.foundation.layout.widthIn

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.example.app.R

@Composable
fun WelcomeScreen(canCreateAccount: Boolean, onGetStarted: () -> Unit, onHaveAccount: () -> Unit) {
    val brand = stringResource(R.string.app_name)
    // The buttons sit at the bottom of the screen; the column stays narrow on tablets.
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = ONBOARDING_MAX_WIDTH).fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WelcomeIllustration()
            Text(stringResource(R.string.ob_welcome_title, brand), style = MaterialTheme.typography.headlineLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.ob_welcome_pitch), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Point(R.drawable.ic_signal, R.string.ob_point_data_title, R.string.ob_point_data_text)
                Point(R.drawable.ic_lock, R.string.ob_point_private_title, R.string.ob_point_private_text)
                Point(R.drawable.ic_server, R.string.ob_point_server_title, R.string.ob_point_server_text)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canCreateAccount) {
                PrimaryButton(stringResource(R.string.ob_get_started), onGetStarted)
                TextButton(onHaveAccount, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.ob_have_account)) }
            } else {
                PrimaryButton(stringResource(R.string.ob_link_to_phone), onHaveAccount)
                Text(
                    stringResource(R.string.ob_create_on_phone_first, brand), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

@Composable
private fun Point(icon: Int, title: Int, text: Int) {
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Two chat bubbles over a soft disc with a lock badge: drawn from shapes and icons, no image assets. */
@Composable
private fun WelcomeIllustration() {
    val colors = org.example.app.ui.theme.appColors()
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Box(Modifier.size(232.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(216.dp).clip(androidx.compose.foundation.shape.CircleShape).background(scheme.primaryContainer),
        )
        // Incoming bubble, upper left.
        Bubble(Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 40.dp), colors.bubbleIn, tailEnd = false, lines = listOf(88.dp, 56.dp), lineColor = scheme.outlineVariant)
        // Outgoing bubble, lower right.
        Bubble(Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 48.dp), colors.bubbleOut, tailEnd = true, lines = listOf(80.dp, 40.dp), lineColor = scheme.primary.copy(alpha = 0.35f))
        androidx.compose.foundation.layout.Box(
            Modifier.align(Alignment.Center).size(72.dp).clip(androidx.compose.foundation.shape.CircleShape).background(scheme.primary),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(36.dp)) }
    }
}

@Composable
private fun Bubble(modifier: Modifier, color: androidx.compose.ui.graphics.Color, tailEnd: Boolean, lines: List<androidx.compose.ui.unit.Dp>, lineColor: androidx.compose.ui.graphics.Color) {
    val r = 18.dp
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = r, topEnd = r, bottomStart = if (tailEnd) r else 4.dp, bottomEnd = if (tailEnd) 4.dp else r,
    )
    Column(
        modifier.shadow(2.dp, shape).clip(shape).background(color).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (w in lines) androidx.compose.foundation.layout.Box(
            Modifier.size(w, 8.dp).clip(androidx.compose.foundation.shape.CircleShape).background(lineColor),
        )
    }
}
