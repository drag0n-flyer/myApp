package org.example.app.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DateFormat
import java.util.Date
import org.example.app.R
import org.example.app.core.chats.DeliveryStatus
import org.example.app.core.chats.Message
import org.example.app.ui.theme.appColors

/** What the small line at the bottom right of a bubble says: "Sending", a timer mark, "edited · 10:42", and the tick. */
class MetaParts(
    /** "Sending" for an attachment still on its way, else null. */
    val note: String?,
    val timer: Boolean,
    /** "10:42", or "edited · 10:42". */
    val label: String,
    /** The tick to show: only on my own messages that have not failed. */
    val tick: DeliveryStatus?,
    val tickLabel: String?,
    val timerLabel: String,
    /** True for the newest messages, whose tick changes while the person watches; older ones just redraw. */
    val animateTick: Boolean = true,
) {
    val text: String get() = if (note != null) "$note · $label" else label
}

private val TIME_STYLE = TextStyle(fontSize = 11.sp, lineHeight = 14.sp)
private val TICK_SIZE = 16.dp
private val TIMER_SIZE = 12.dp
private val META_GAP = 3.dp

@Composable
fun rememberMetaParts(message: Message, isOwn: Boolean, attachment: Boolean, animateTick: Boolean = true): MetaParts {
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date.from(message.sentAt))
    val edited = stringResource(R.string.edited)
    val sendingNote = stringResource(R.string.media_sending)
    val timerLabel = stringResource(R.string.timer_glyph)
    val label = if (message.editedAt != null) "$edited · $time" else time
    val tick = if (isOwn && message.status != DeliveryStatus.Failed) message.status else null
    val tickLabel = tick?.let {
        stringResource(
            when (it) {
                DeliveryStatus.Sending -> R.string.delivery_sending
                DeliveryStatus.Sent -> R.string.delivery_sent
                DeliveryStatus.Delivered -> R.string.delivery_delivered
                DeliveryStatus.Read -> R.string.delivery_read
                DeliveryStatus.Failed -> R.string.chat_not_sent
            },
        )
    }
    val note = if (isOwn && message.status == DeliveryStatus.Sending && attachment) sendingNote else null
    return MetaParts(note, message.expiresAt != null, label, tick, tickLabel, timerLabel, animateTick)
}

/** The time line itself: 11sp in the bubble's meta colour, ticks after it (blue once read). */
@Composable
fun BubbleMeta(parts: MetaParts, modifier: Modifier = Modifier, color: Color = appColors().bubbleMeta) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(META_GAP)) {
        if (parts.timer) {
            Icon(painterResource(R.drawable.ic_timer), contentDescription = parts.timerLabel, tint = color, modifier = Modifier.size(TIMER_SIZE))
        }
        Text(parts.text, style = TIME_STYLE, color = color, maxLines = 1, overflow = TextOverflow.Clip)
        val tick = parts.tick
        if (tick != null) {
            val reduce = rememberReduceMotion()
            if (parts.animateTick) {
                // Clock, one tick, two ticks, blue: each change is a quick cross-fade with a small pop.
                AnimatedContent(targetState = tick, transitionSpec = { tickTransition(reduce) }, label = "tick") { status ->
                    TickIcon(status, parts.tickLabel, color)
                }
            } else {
                TickIcon(tick, parts.tickLabel, color)
            }
        }
    }
}

@Composable
private fun TickIcon(status: DeliveryStatus, label: String?, color: Color) {
    val icon = when (status) {
        DeliveryStatus.Sending -> R.drawable.ic_schedule
        DeliveryStatus.Sent -> R.drawable.ic_check
        else -> R.drawable.ic_done_all
    }
    val tint = if (status == DeliveryStatus.Read) appColors().tickRead else color
    Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(TICK_SIZE))
}

/** The change from one tick to the next: the new one fades in with a small pop while the old one fades out. */
internal fun tickTransition(reduce: Boolean): ContentTransform =
    if (reduce) fadeIn(Motion.quick(true)) togetherWith fadeOut(Motion.exit(true))
    else (fadeIn(Motion.quick()) + scaleIn(Motion.pop(), initialScale = 0.6f)) togetherWith fadeOut(Motion.exit())

/** Width of [BubbleMeta] for [parts], so text can leave room for it on its last line. */
@Composable
private fun rememberMetaWidth(parts: MetaParts): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(parts.text, parts.timer, parts.tick, density) {
        val textPx = measurer.measure(AnnotatedString(parts.text), TIME_STYLE).size.width
        var dp = with(density) { textPx.toDp() } + 2.dp
        if (parts.timer) dp += TIMER_SIZE + META_GAP
        if (parts.tick != null) dp += TICK_SIZE + META_GAP
        dp
    }
}

/**
 * Message text with the time line on its last line, right-aligned. The text ends with an invisible gap as wide as the
 * time line, so the time line drops to its own line only when the last line of text has no room for it.
 */
@Composable
fun TextWithMeta(
    text: AnnotatedString,
    parts: MetaParts,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    color: Color = appColors().onBubble,
) {
    val width = rememberMetaWidth(parts)
    val density = LocalDensity.current
    val gap = with(density) { (width + 8.dp).toSp() }
    val withGap = remember(text, gap) {
        buildAnnotatedString {
            append(text)
            append(" ")
            appendInlineContent(META_ID, "�")
        }
    }
    val inline = remember(gap) {
        mapOf(META_ID to InlineTextContent(Placeholder(gap, 14.sp, PlaceholderVerticalAlign.Bottom)) {})
    }
    Box(modifier) {
        // A screen reader and the tests read the message itself, not the gap.
        Text(withGap, Modifier.semantics { this.text = text }, style = style, color = color, inlineContent = inline)
        BubbleMeta(parts, Modifier.align(Alignment.BottomEnd))
    }
}

private const val META_ID = "meta"
