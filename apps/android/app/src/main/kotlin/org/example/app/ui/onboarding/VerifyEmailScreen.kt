package org.example.app.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.account.AccountError

const val CODE_LENGTH = 6

/** Keeps only the first six digits of whatever was typed or pasted. */
fun sixDigits(text: String): String = text.filter { it in '0'..'9' }.take(CODE_LENGTH)

/**
 * Six cells drawn over one hidden text field: number pad, one-time-code autofill, a pasted code fills all six. The sixth
 * digit calls [onComplete]. [shakeKey] changes when the cells should shake once (no movement with animations off).
 */
@Composable
fun CodeCells(
    code: String,
    onCode: (String) -> Unit,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    focusRequester: FocusRequester = remember { FocusRequester() },
    shakeKey: Int = 0,
) {
    var focused by remember { mutableStateOf(false) }
    val reduce = rememberReduceMotion()
    val shake = remember { Animatable(0f) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(shakeKey) {
        if (shakeKey > 0) {
            haptic.performHapticFeedback(HapticFeedbackType.Reject)
            shake.shake(reduce)
        }
    }
    val label = stringResource(R.string.ob_code)
    val blink = if (reduce) 1f else {
        val t = rememberInfiniteTransition(label = "caret")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Restart), label = "caret").value.let { if (it < 0.5f) 1f else 0f }
    }
    Box(modifier.fillMaxWidth().graphicsLayer { translationX = shake.value.dp.toPx() }) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 0 until CODE_LENGTH) {
                val current = focused && i == code.length
                Box(
                    Modifier.weight(1f).height(60.dp).clip(RoundedCornerShape(14.dp)).background(fieldColor())
                        .border(2.dp, if (current) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val digit = code.getOrNull(i)
                    if (digit != null) {
                        Text(digit.toString(), fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    } else if (current) {
                        Box(Modifier.width(2.dp).height(28.dp).graphicsLayer { alpha = blink }.background(MaterialTheme.colorScheme.primary))
                    }
                }
            }
        }
        BasicTextField(
            // Only the sixth digit sends: a seventh (which changes nothing) must not send the same code again.
            code, { val digits = sixDigits(it); onCode(digits); if (digits.length == CODE_LENGTH && code.length < CODE_LENGTH) onComplete(digits) },
            Modifier.matchParentSize().focusRequester(focusRequester).onFocusChanged { focused = it.isFocused }
                .semantics { contentDescription = label; contentType = ContentType.SmsOtpCode },
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            keyboardOptions = fieldKeyboard(KeyboardType.NumberPassword, ImeAction.Done, autoCorrect = false),
            keyboardActions = KeyboardActions(onDone = { if (code.length == CODE_LENGTH) onComplete(code) }),
        )
    }
}

/** A line of help with a button at its end: "Sent to a@b.c." and "Change". The button is a real 48 dp target. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TextWithLink(text: String, link: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.FlowRow(
        modifier.fillMaxWidth().padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.material3.TextButton(onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) {
            Text(link, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Code: six cells, no button. The sixth digit sends it; while it is checked a small spinner replaces the help line. A wrong
 * code shakes the cells once, clears them and says so. An expired sign-up offers "Start again".
 */
@Composable
fun VerifyEmailScreen(
    email: String,
    error: AccountError?,
    busy: Boolean,
    onStartAgain: () -> Unit = {},
    onChangeEmail: () -> Unit = {},
    /** Counts failed tries (from the view model): a second wrong code in a row is a new event. */
    failures: Int = 0,
    onVerify: (String) -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    var shakeKey by remember { mutableStateOf(0) }
    var handled by rememberSaveable { mutableStateOf(-1) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // Every failed try empties the cells so the next six digits are a new try; a wrong code also shakes them once.
    // Turning the phone does not replay it: [handled] remembers which failure was already shown.
    LaunchedEffect(error, failures) {
        if (error != null && handled != failures) {
            handled = failures
            code = ""
            if (error == AccountError.CodeInvalid) shakeKey++
            if (error != AccountError.SignupExpired) focus.requestFocus()
        }
    }
    val checking = stringResource(R.string.ob_code_checking)
    StepPage(
        footer = { if (error == AccountError.SignupExpired) StartAgainButton(onStartAgain) },
    ) {
        StepTitle(stringResource(R.string.ob_code_title), Modifier.padding(bottom = 20.dp))
        CodeCells(code, { code = it }, { if (!busy) onVerify(it) }, enabled = !busy && error != AccountError.SignupExpired, focusRequester = focus, shakeKey = shakeKey)
        if (error != null && error != AccountError.Cancelled) {
            AccountErrorText(error, Modifier.padding(top = 10.dp))
        } else if (busy) {
            CircularProgressIndicator(
                Modifier.padding(start = 4.dp, top = 10.dp).size(18.dp).semantics { contentDescription = checking },
                strokeWidth = 2.dp,
            )
        } else {
            TextWithLink(stringResource(R.string.ob_code_sent, email), stringResource(R.string.ob_code_change), onChangeEmail)
        }
    }
}
