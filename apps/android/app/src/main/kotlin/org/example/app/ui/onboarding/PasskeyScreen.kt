package org.example.app.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.AccountError

/**
 * Passkey: a fingerprint glyph, "No password", one line. Continue opens the system sheet; "Use email codes instead" finishes
 * without one. When passkeys can't be used the host never shows this step; the no-passkey variant stays as a safety net.
 */
@Composable
fun PasskeyScreen(
    supportsPasskeys: Boolean,
    error: AccountError?,
    busy: Boolean,
    onCreate: () -> Unit,
    onUseEmailCode: () -> Unit,
    onStartAgain: () -> Unit = {},
) {
    val expired = error == AccountError.SignupExpired
    StepPage(
        footer = {
            AccountErrorText(error, Modifier.padding(bottom = 8.dp))
            when {
                expired -> StartAgainButton(onStartAgain)
                supportsPasskeys -> {
                    PrimaryButton(stringResource(R.string.ob_continue), onCreate, busy = busy)
                    TextAction(stringResource(R.string.ob_passkey_email_instead), onUseEmailCode, enabled = !busy)
                }
                else -> PrimaryButton(stringResource(R.string.ob_continue), onUseEmailCode, busy = busy)
            }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 26.dp, bottom = 26.dp)) { HeroGlyph(R.drawable.ic_fingerprint) }
            StepTitle(stringResource(R.string.ob_passkey_title), centered = true)
            Text(
                stringResource(if (supportsPasskeys) R.string.ob_passkey_message else R.string.ob_passkey_unavailable),
                Modifier.padding(top = 10.dp), fontSize = 16.sp, lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
    }
}
