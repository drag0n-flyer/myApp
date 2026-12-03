package org.example.app.ui.onboarding

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.core.account.AccountError

/** Email: one field (email keyboard, email autofill) and one line of help. Continue sends the sign-up. */
@Composable
fun EmailScreen(
    email: String,
    error: AccountError?,
    busy: Boolean,
    onEmail: (String) -> Unit,
    onContinue: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val ready = looksLikeEmail(email)
    val fieldError = error.isEmailFieldError()
    StepPage(
        footer = {
            if (!fieldError) AccountErrorText(error, Modifier.padding(bottom = 8.dp))
            PrimaryButton(stringResource(R.string.ob_continue), onContinue, enabled = ready, busy = busy)
        },
    ) {
        StepTitle(stringResource(R.string.ob_email_title), Modifier.padding(bottom = 20.dp))
        StepField(
            value = email, onValueChange = onEmail, label = stringResource(R.string.ob_email),
            placeholder = stringResource(R.string.ob_email_hint), focusRequester = focus, isError = fieldError,
            keyboardOptions = fieldKeyboard(KeyboardType.Email, ImeAction.Done, autoCorrect = false),
            keyboardActions = KeyboardActions(onDone = { if (ready && !busy) onContinue() }),
            semanticsModifier = Modifier.semantics { contentType = ContentType.EmailAddress },
        )
        if (fieldError) ErrorLine(accountErrorText(error!!), Modifier.padding(top = 10.dp))
        else HelpText(stringResource(R.string.ob_email_help))
    }
}

/** Enough of an address to send: something, an at sign, something with a dot. The server checks the rest. */
fun looksLikeEmail(text: String): Boolean {
    val t = text.trim()
    val at = t.indexOf('@')
    return at > 0 && t.indexOf('.', at) > at + 1 && !t.endsWith(".")
}
