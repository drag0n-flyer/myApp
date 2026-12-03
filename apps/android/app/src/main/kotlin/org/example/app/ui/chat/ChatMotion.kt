package org.example.app.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawBehind
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.sin
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.appColors
import org.example.app.ui.theme.rememberReduceMotion

/**
 * While a message's menu is open the message lifts a little (2 percent, about its outer edge, with a small shadow) and the rest of the list dims.
 * [progress] is 0 to 1 and read while drawing. Not applied (no layer) when [active] is false.
 */
internal fun Modifier.menuLift(active: Boolean, id: String, own: Boolean, progress: () -> Float, targetId: () -> String?): Modifier =
    if (!active) this else graphicsLayer {
        if (id == targetId()) {
            val p = progress()
            val s = 1f + 0.02f * p
            scaleX = s
            scaleY = s
            transformOrigin = TransformOrigin(if (own) 1f else 0f, 0.5f)
            shadowElevation = 6.dp.toPx() * p
            shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            clip = false
        }
    }

/** Dims every row but the target while a menu is open; the pressed message stays fully visible. */
internal fun Modifier.menuDim(active: Boolean, id: String, progress: () -> Float, targetId: () -> String?): Modifier =
    if (!active) this else graphicsLayer { if (id != targetId()) alpha = 1f - 0.5f * progress() }

/**
 * The flash after a jump to a message: a band across the whole row, the accent container at 60 percent (45 in dark),
 * fading out over [Motion.FLASH_FADE_MS]. The bubble's own colour does not change.
 */
@Composable
internal fun Modifier.flashBand(on: Boolean): Modifier {
    val reduce = rememberReduceMotion()
    val level = androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, Motion.flashFade(on, reduce), label = "flashBand")
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val color = scheme.primaryContainer
    val alpha = if (dark) 0.45f else 0.6f
    return this.drawBehind {
        val l = level.value
        if (l > 0f) drawRect(color.copy(alpha = alpha * l))
    }
}

/** The key of the typing bubble row in the message list. */
internal const val TYPING_KEY = "typing"

/**
 * Decides which messages rise into place: only a message that appears after the chat was opened and is the newest one,
 * once. Messages loaded with the chat or with an older page, and a message scrolled back into view, never move.
 */
internal class ArrivalTracker {
    private var opened = false
    private var baseline: String? = null
    private val done = HashSet<String>()

    /** Called with the newest message's ID on every composition; the first one that is not null is the state the chat opened with. */
    fun open(newestId: String?) {
        if (!opened && newestId != null) {
            opened = true
            baseline = newestId
        }
    }

    /** True once, for the newest message when it is new since the chat opened. */
    fun arrives(id: String, newestId: String?): Boolean = opened && id == newestId && id != baseline && done.add(id)
}

/**
 * A message that has just been sent or has just arrived rises into place: a sent one starts 12 dp lower at 98 percent size,
 * an incoming one 8 dp lower, both fading in (Standard). Everything is read while drawing; nothing recomposes per frame.
 */
@Composable
internal fun Modifier.arrival(enabled: Boolean, own: Boolean): Modifier {
    if (!enabled) return this
    val reduce = rememberReduceMotion()
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, Motion.standard(reduce)) }
    return this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * (if (own) 12.dp else 8.dp).toPx()
        if (own) {
            val s = 0.98f + 0.02f * p
            scaleX = s
            scaleY = s
        }
    }
}

/**
 * The incoming bubble with three dots that bounce in turn. It grows in and shrinks out with [visible]. Decorative: the header
 * says who is typing, so a screen reader skips it. [indent] makes room for a group's avatar column.
 */
@Composable
internal fun TypingBubble(visible: Boolean, indent: Boolean, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    // Starts hidden and turns visible, so the bubble grows in when the row is added.
    val state = remember { MutableTransitionState(false) }
    state.targetState = visible
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = (if (reduce) fadeIn(Motion.quick(true)) else expandVertically(Motion.standard(), expandFrom = Alignment.Bottom) + fadeIn(Motion.standard()) +
            scaleIn(Motion.pop(), initialScale = 0.8f, transformOrigin = TransformOrigin(0f, 1f))),
        exit = (if (reduce) fadeOut(Motion.exit(true)) else shrinkVertically(Motion.exit(), shrinkTowards = Alignment.Bottom) + fadeOut(Motion.exit())),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = if (indent) 40.dp else 8.dp, end = 8.dp, top = 8.dp).clearAndSetSemantics { }) {
            Surface(shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp), color = appColors().bubbleIn) {
                TypingDots(Modifier.padding(horizontal = 14.dp, vertical = 14.dp))
            }
        }
    }
}

/** Three dots, one phase value for all (read while drawing); with "remove animations" they stand still. */
@Composable
private fun TypingDots(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val phase = if (reduce) null else rememberInfiniteTransition(label = "typingDots").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "typingPhase",
    )
    val color = appColors().bubbleMeta
    Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(5.dp)) {
        for (i in 0 until 3) {
            Spacer(
                Modifier.size(8.dp)
                    .graphicsLayer { translationY = -dotLift(phase?.value ?: 0f, i) * 4.dp.toPx() }
                    .background(color, CircleShape),
            )
        }
    }
}

/** How far dot [index] is lifted (0 to 1) at [phase] of the cycle: each dot rises and falls once, 0.18 of a cycle after the one before. */
internal fun dotLift(phase: Float, index: Int): Float {
    val t = ((phase - index * 0.18f) % 1f + 1f) % 1f
    return if (t < 0.3f) sin(t / 0.3f * PI.toFloat()) else 0f
}

/**
 * The date of the messages at the top of the list, floating while the person scrolls and for a second after. [dayAt] gives the
 * day for the oldest row on screen. Only this composable recomposes while scrolling.
 */
@Composable
internal fun FloatingDate(list: LazyListState, dayAt: (Int) -> LocalDate?, headerAt: (Int) -> LocalDate?, modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    var shown by remember { mutableStateOf(false) }
    val scrolling = list.isScrollInProgress
    LaunchedEffect(scrolling) {
        if (scrolling) shown = true else {
            kotlinx.coroutines.delay(FLOAT_HIDE_MS)
            shown = false
        }
    }
    // The day changes rarely: the derived value triggers recomposition only then.
    // Nothing to float while that day's own header is on screen: two pills of the same day never show together.
    val day by remember(list) {
        derivedStateOf {
            val visible = list.layoutInfo.visibleItemsInfo
            val day = visible.lastOrNull()?.index?.let(dayAt)
            if (day != null && visible.any { headerAt(it.index) == day }) null else day
        }
    }
    val last = remember { arrayOf<LocalDate?>(null) }
    if (day != null) last[0] = day
    AnimatedVisibility(
        visible = shown && day != null, modifier = modifier,
        enter = fadeIn(Motion.quick(reduce)), exit = fadeOut(Motion.exit(reduce)),
    ) {
        last[0]?.let { DateChip(it, modifier = Modifier.padding(top = 4.dp)) }
    }
}

internal const val FLOAT_HIDE_MS = 1_000L

/** The day of a message's moment, in the person's time zone. */
internal fun dayOf(instant: java.time.Instant, zone: ZoneId): LocalDate = instant.atZone(zone).toLocalDate()

/** The day a list row belongs to; null for the "Unread messages" line. */
internal fun dayOfRow(row: org.example.app.core.chats.ChatRow, zone: ZoneId): LocalDate? = when (row) {
    is org.example.app.core.chats.ChatRow.DateRow -> row.day
    is org.example.app.core.chats.ChatRow.MessageRow -> dayOf(row.message.sentAt, zone)
    else -> null
}
