package org.example.app.ui.onboarding

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.AccountError

/** Widest the step content grows, so tablets and foldables don't stretch it. */
val ONBOARDING_MAX_WIDTH = 460.dp

/** Height of the bar with Back and the progress line. */
val STEP_BAR_HEIGHT = 52.dp

/** Side margin of every step. */
val STEP_MARGIN = 22.dp

/** The field fill: the brief's field colour, one step above the page. */
@Composable
fun fieldColor(): Color = MaterialTheme.colorScheme.surfaceContainer

/** True in an instrumented test: the test APK's runner is on the class path. Loops and slides would make tests wait forever. */
private fun runningUnderInstrumentation(): Boolean =
    try { Class.forName("androidx.test.platform.app.InstrumentationRegistry"); true } catch (_: ClassNotFoundException) { false }

/** True when the person turned animations off in the system settings ("remove animations"): show final states, no movement. */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f || runningUnderInstrumentation()
    }
}

/**
 * One step: the content scrolls, the footer (the main button) stays pinned above the keyboard. [reserveBar] leaves room
 * under the host's bar with Back; pages shown outside the host pass false.
 */
@Composable
fun StepPage(
    modifier: Modifier = Modifier,
    reserveBar: Boolean = true,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = ONBOARDING_MAX_WIDTH).fillMaxSize().then(if (reserveBar) Modifier.statusBarsPadding().padding(top = STEP_BAR_HEIGHT) else Modifier)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = STEP_MARGIN, end = STEP_MARGIN, top = 22.dp),
                content = content,
            )
            Column(
                Modifier.padding(start = STEP_MARGIN, end = STEP_MARGIN, top = 14.dp, bottom = 20.dp).then(if (reserveBar) Modifier.navigationBarsPadding() else Modifier),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                content = footer,
            )
        }
    }
}

@Composable
fun StepTitle(text: String, modifier: Modifier = Modifier, centered: Boolean = false) {
    Text(
        text,
        modifier.fillMaxWidth().semantics { heading() },
        style = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = if (centered) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
    )
}

/** The page's main button: 52 dp, pill, full width. Shows a spinner and ignores taps while [busy]. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, busy: Boolean = false) {
    Button(
        { if (!busy) onClick() }, modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled || busy,
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
            disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
        ),
    ) {
        if (busy) CircularProgressIndicator(Modifier.padding(end = 10.dp).size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A text button under the main one: 48 dp tall, accent, semibold. */
@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    TextButton(onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * A filled field: 58 dp high, 16 dp corners, 19 sp text, an accent outline while focused and an error outline when
 * [isError]. [label] is what a screen reader says; [placeholder] is the hint shown while empty.
 */
@Composable
fun StepField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = label,
    focusRequester: FocusRequester? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    isError: Boolean = false,
    semanticsModifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    /** Text that is always left to right, such as a username. */
    ltr: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val outline = when {
        isError -> MaterialTheme.colorScheme.error
        focused -> MaterialTheme.colorScheme.primary
        else -> Color.Transparent
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 58.dp).clip(shape).background(fieldColor()).border(2.dp, outline, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value, onValueChange,
            Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 8.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .then(semanticsModifier)
                .semantics { contentDescription = label },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface,
                textDirection = if (ltr) androidx.compose.ui.text.style.TextDirection.Ltr else androidx.compose.ui.text.style.TextDirection.Unspecified,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(placeholder, fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.clearAndSetSemantics {})
                    }
                    inner()
                }
            },
        )
        trailing?.invoke()
    }
}

/** Keyboard options for the common one-line fields. */
fun fieldKeyboard(type: KeyboardType = KeyboardType.Text, ime: ImeAction = ImeAction.Done, autoCorrect: Boolean = true) =
    KeyboardOptions(keyboardType = type, imeAction = ime, autoCorrectEnabled = autoCorrect)

/** A line of help or error under a field, 13 sp, in the secondary colour. */
@Composable
fun HelpText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp), fontSize = 13.sp, lineHeight = 18.sp, color = color)
}

/** A round tile with one icon: 104 dp, accent container, the hero of the steps that have no other picture. */
@Composable
fun HeroGlyph(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(104.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

/** The plain-words text for an error, announced to TalkBack when it appears. */
@Composable
fun accountErrorText(error: AccountError): String = when (error) {
    AccountError.Suspended -> stringResource(R.string.err_account_suspended)
    AccountError.InviteRequired -> stringResource(R.string.err_invite_required)
    AccountError.InviteInvalid -> stringResource(R.string.err_invite_invalid)
    AccountError.UsernameTaken -> stringResource(R.string.err_username_taken)
    AccountError.InvalidUsername -> stringResource(R.string.err_invalid_username)
    AccountError.InvalidEmail -> stringResource(R.string.err_invalid_email)
    AccountError.CodeInvalid -> stringResource(R.string.err_code_invalid)
    AccountError.CodeExpired -> stringResource(R.string.err_code_expired)
    is AccountError.TooManyAttempts ->
        error.retryAfterSeconds?.let { stringResource(R.string.err_too_many_minutes, (it + 59) / 60) } ?: stringResource(R.string.err_too_many)
    AccountError.LinkExpired -> stringResource(R.string.err_link_expired)
    AccountError.SignupExpired -> stringResource(R.string.err_signup_expired)
    AccountError.InvalidServerAddress -> stringResource(R.string.err_invalid_address)
    AccountError.WrongServer -> stringResource(R.string.err_wrong_server)
    AccountError.PasskeyUnavailable -> stringResource(R.string.err_passkey_unavailable)
    AccountError.PasskeyTemporary -> stringResource(R.string.err_passkey_temporary)
    AccountError.BiometricsUnavailable -> stringResource(R.string.err_biometrics)
    AccountError.Network -> stringResource(R.string.err_network)
    AccountError.Server, AccountError.Cancelled -> stringResource(R.string.err_server)
}

/** An error in the error colour with an icon, announced to TalkBack when it appears. */
@Composable
fun AccountErrorText(error: AccountError?, modifier: Modifier = Modifier) {
    if (error == null || error == AccountError.Cancelled) return
    ErrorLine(accountErrorText(error), modifier)
}

/** One error line (icon and text) in a polite live region, so TalkBack reads it when it shows. */
@Composable
fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 4.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        Text(text, fontSize = 14.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.error)
    }
}

/** Errors that belong to a typed field and show under it instead of above the button. */
fun AccountError?.isEmailFieldError() = this == AccountError.InvalidEmail
fun AccountError?.isUsernameFieldError() = this == AccountError.InvalidUsername || this == AccountError.UsernameTaken
fun AccountError?.isCodeFieldError() =
    this == AccountError.CodeInvalid || this == AccountError.CodeExpired || this is AccountError.TooManyAttempts

/** The page's primary action when the sign-up can no longer finish: starts it again with the typed details kept. */
@Composable
fun StartAgainButton(onStartAgain: () -> Unit) = PrimaryButton(stringResource(R.string.ob_start_again), onStartAgain)

/** A sideways shake, once; no movement when the person turned animations off. */
@OptIn(ExperimentalComposeUiApi::class)
suspend fun Animatable<Float, *>.shake(reduceMotion: Boolean) {
    if (reduceMotion) return
    for (target in listOf(-12f, 12f, -9f, 9f, -5f, 5f, 0f)) animateTo(target, tween(55))
}

/** The bar progress: animates to [target] unless animations are off. */
@Composable
fun animatedProgress(target: Float, reduceMotion: Boolean): Float {
    val value by animateFloatAsState(target, if (reduceMotion) tween(0) else tween(350), label = "progress")
    return value
}

/** Used by screens that need a full-width box without extra padding. */
@Composable
fun FullSize(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) { content() }
