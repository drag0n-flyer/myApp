package org.example.app.ui.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.AccountError

/**
 * Sign in without the old device. First two choices: "Use passkey" (primary) and "Use email code", which shows the email
 * field and then the same six code cells as sign-up. With no passkey support the email field is the first thing shown.
 */
@Composable
fun LostDeviceScreen(
    codeSent: Boolean,
    emailEntry: Boolean,
    error: AccountError?,
    busy: Boolean,
    onPasskey: () -> Unit,
    onUseEmail: () -> Unit,
    onSendCode: (email: String) -> Unit,
    onChangeEmail: () -> Unit,
    onSignIn: (email: String, code: String) -> Unit,
    supportsPasskeys: Boolean = true,
    /** Counts failed tries (from the view model): a second wrong code in a row is a new event. */
    failures: Int = 0,
) {
    var email by rememberSaveable { mutableStateOf("") }
    val showEmail = emailEntry || !supportsPasskeys
    if (!showEmail) {
        StepPage(
            footer = {
                AccountErrorText(error, Modifier.padding(bottom = 8.dp))
                PrimaryButton(stringResource(R.string.lost_passkey), onPasskey, busy = busy)
                TextAction(stringResource(R.string.lost_use_email), onUseEmail, enabled = !busy)
            },
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.padding(top = 26.dp, bottom = 26.dp)) { HeroGlyph(R.drawable.ic_fingerprint) }
                StepTitle(stringResource(R.string.lost_title), centered = true)
                Text(
                    stringResource(R.string.lost_message), Modifier.padding(top = 10.dp), fontSize = 16.sp, lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    val focus = remember { FocusRequester() }
    val emailError = error.isEmailFieldError()
    if (!codeSent) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        val ready = looksLikeEmail(email)
        StepPage(
            footer = {
                if (!emailError) AccountErrorText(error, Modifier.padding(bottom = 8.dp))
                PrimaryButton(stringResource(R.string.ob_continue), { onSendCode(email.trim()) }, enabled = ready, busy = busy)
            },
        ) {
            StepTitle(stringResource(R.string.lost_title), Modifier.padding(bottom = 20.dp))
            StepField(
                value = email, onValueChange = { email = it }, label = stringResource(R.string.ob_email),
                placeholder = stringResource(R.string.ob_email_hint), focusRequester = focus, isError = emailError,
                keyboardOptions = fieldKeyboard(KeyboardType.Email, ImeAction.Done, autoCorrect = false),
                keyboardActions = KeyboardActions(onDone = { if (ready && !busy) onSendCode(email.trim()) }),
                semanticsModifier = Modifier.semantics { contentType = ContentType.EmailAddress },
            )
            if (emailError) ErrorLine(accountErrorText(error!!), Modifier.padding(top = 10.dp))
        }
    } else {
        var code by rememberSaveable { mutableStateOf("") }
        var shakeKey by remember { mutableStateOf(0) }
        var handled by rememberSaveable { mutableStateOf(-1) }
        LaunchedEffect(Unit) { focus.requestFocus() }
        LaunchedEffect(error, failures) {
            if (error != null && handled != failures) {
                handled = failures
                code = ""
                if (error == AccountError.CodeInvalid) shakeKey++
                focus.requestFocus()
            }
        }
        val checking = stringResource(R.string.ob_code_checking)
        StepPage {
            StepTitle(stringResource(R.string.ob_code_title), Modifier.padding(bottom = 20.dp))
            CodeCells(code, { code = it }, { if (!busy) onSignIn(email.trim(), it) }, enabled = !busy, focusRequester = focus, shakeKey = shakeKey)
            if (error != null && error != AccountError.Cancelled) {
                AccountErrorText(error, Modifier.padding(top = 10.dp))
            } else if (busy) {
                CircularProgressIndicator(
                    Modifier.padding(start = 4.dp, top = 10.dp).size(18.dp).semantics { contentDescription = checking },
                    strokeWidth = 2.dp,
                )
            } else {
                TextWithLink(stringResource(R.string.ob_code_sent, email.trim()), stringResource(R.string.ob_code_change), onChangeEmail)
            }
        }
    }
}
