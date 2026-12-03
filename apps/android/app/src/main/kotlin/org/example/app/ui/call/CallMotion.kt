package org.example.app.ui.call

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import org.example.app.core.calls.CallPhase
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion

/**
 * Two soft rings that pulse out from a round shape while [active] (a call that is ringing). They are drawn, so they take no
 * room and catch no touches; the values are read while drawing. Still when motion is reduced.
 */
@Composable
internal fun Modifier.ringingRings(active: Boolean, color: Color = Color.White): Modifier {
    if (!active || rememberReduceMotion()) return this
    val phase = rememberInfiniteTransition(label = "rings").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart), label = "ringsPhase",
    )
    return this.drawBehind {
        val base = size.minDimension / 2f
        for (k in 0..1) {
            val p = (phase.value + k * 0.5f) % 1f
            drawCircle(color.copy(alpha = 0.28f * (1f - p)), radius = base * (1f + 0.5f * p), style = Stroke(3.dp.toPx()))
        }
    }
}

/** What the status line shows: [key] groups the phases (the timer is one group, so the seconds do not cross-fade), [text] is what is written. */
internal data class StatusShown(val key: Int, val text: String)

internal fun statusKey(phase: CallPhase): Int = when (phase) {
    CallPhase.Active, CallPhase.Reconnecting -> 1
    CallPhase.Connecting -> 2
    CallPhase.Ringing -> 3
    CallPhase.Incoming -> 4
    is CallPhase.Ended -> 5
}

/** The status under the name: "Ringing" cross-fades into "Connecting" and into the timer; the timer ticking changes text only. */
@Composable
internal fun StatusLine(phase: CallPhase, text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    AnimatedContent(
        targetState = StatusShown(statusKey(phase), text),
        transitionSpec = { fadeIn(Motion.standard(reduce)) togetherWith fadeOut(Motion.exit(reduce)) },
        contentKey = { it.key },
        modifier = modifier,
        label = "callStatus",
    ) { shown -> Text(shown.text, style = style, color = color) }
}
