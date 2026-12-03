package org.example.app.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext

/**
 * The app's three timings and one spring (alive pass). Nothing else sets a duration: Quick (120 ms) for icon and colour
 * changes, Standard (200 ms, ease-out) for things that enter or move, the Pop spring (damping 0.7, stiffness 400) for
 * things that pop, and [EXIT_MS] (120 ms) for everything leaving. Every spec takes [reduce]: with the system's
 * "remove animations" on, a movement is a cut (`snap`) and the transitions are a plain fade.
 */
object Motion {
    const val QUICK_MS = 120
    const val STANDARD_MS = 200
    const val EXIT_MS = 120
    const val POP_DAMPING = 0.7f
    const val POP_STIFFNESS = 400f

    fun <T> quick(reduce: Boolean = false): FiniteAnimationSpec<T> =
        if (reduce) snap() else tween(QUICK_MS, easing = LinearOutSlowInEasing)

    fun <T> standard(reduce: Boolean = false): FiniteAnimationSpec<T> =
        if (reduce) snap() else tween(STANDARD_MS, easing = LinearOutSlowInEasing)

    fun <T> exit(reduce: Boolean = false): FiniteAnimationSpec<T> =
        if (reduce) snap() else tween(EXIT_MS, easing = FastOutLinearInEasing)

    fun <T> pop(reduce: Boolean = false): FiniteAnimationSpec<T> =
        if (reduce) snap() else spring(dampingRatio = POP_DAMPING, stiffness = POP_STIFFNESS)

    /** The flash on a message after a jump to it fades out over this long (the one named exception to the three timings). */
    const val FLASH_FADE_MS = 600

    /** The tint comes in quickly and leaves slowly. */
    fun flashFade(entering: Boolean, reduce: Boolean = false): FiniteAnimationSpec<androidx.compose.ui.graphics.Color> =
        if (reduce) snap() else if (entering) tween(QUICK_MS, easing = LinearOutSlowInEasing) else tween(FLASH_FADE_MS, easing = LinearOutSlowInEasing)

    /** What stays of a movement when motion is reduced: a plain fade of [STANDARD_MS]. */
    fun <T> crossFade(): FiniteAnimationSpec<T> = tween(STANDARD_MS, easing = LinearOutSlowInEasing)

    /** A fade of [QUICK_MS]: what stays of every movement when motion is reduced. */
    private fun <T> fade(ms: Int): FiniteAnimationSpec<T> = tween(ms, easing = LinearOutSlowInEasing)

    /** Something that pops in (a badge, a reaction chip, a button): a spring scale from 60 percent with a quick fade. */
    fun popIn(reduce: Boolean = false, origin: TransformOrigin = TransformOrigin.Center): EnterTransition =
        if (reduce) fadeIn(fade(QUICK_MS)) else scaleIn(pop(), initialScale = 0.6f, transformOrigin = origin) + fadeIn(fade(QUICK_MS))

    /** The way out of [popIn]: faster than the way in. */
    fun popOut(reduce: Boolean = false, origin: TransformOrigin = TransformOrigin.Center): ExitTransition =
        if (reduce) fadeOut(fade(EXIT_MS)) else scaleOut(tween(EXIT_MS, easing = FastOutLinearInEasing), targetScale = 0.6f, transformOrigin = origin) + fadeOut(fade(EXIT_MS))
}

/** True when the system's animator scale is zero: "Remove animations" in the accessibility settings (or developer options). */
fun reduceMotionFor(animatorScale: Float): Boolean = animatorScale == 0f

/** The system's animator duration scale; 1 when it was never set. */
fun readAnimatorScale(context: Context): Float =
    runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f)

/** Provided once by [AppTheme]; read with [rememberReduceMotion] or directly. A preview or a test that sets nothing animates. */
val LocalReduceMotion = compositionLocalOf { false }

/** The system's "remove animations" setting, kept up to date while this is in composition. */
@Composable
fun rememberReduceMotionSetting(): Boolean {
    val context = LocalContext.current
    var reduce by remember { mutableStateOf(reduceMotionFor(readAnimatorScale(context))) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reduce = reduceMotionFor(readAnimatorScale(context)) }
        }
        val resolver = runCatching { context.contentResolver }.getOrNull()
        runCatching { resolver?.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer) }
        onDispose { runCatching { resolver?.unregisterContentObserver(observer) } }
    }
    return reduce
}

@Composable
fun rememberReduceMotion(): Boolean = LocalReduceMotion.current

/**
 * The control shrinks to [scale] while it is pressed and springs back (a press on a button the finger covers).
 * Reads the animated value in the draw phase, so a press recomposes nothing.
 */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource, scale: Float = 0.94f): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val reduce = rememberReduceMotion()
    val value by animateFloatAsState(if (pressed && !reduce) scale else 1f, Motion.quick(reduce), label = "pressScale")
    return this.graphicsLayer {
        scaleX = value
        scaleY = value
    }
}

/**
 * The field shakes once, sideways, within [Motion.QUICK_MS], each time [trigger] goes up (an error count; 0 is "no error yet").
 * Nothing moves when motion is reduced.
 */
@Composable
fun Modifier.shakeOnError(trigger: Int): Modifier {
    val reduce = rememberReduceMotion()
    val x = remember { Animatable(0f) }
    LaunchedEffect(trigger) {
        if (trigger > 0 && !reduce) {
            for (target in listOf(-8f, 8f, -4f, 0f)) x.animateTo(target, tween(Motion.QUICK_MS / 4, easing = LinearEasing))
        }
    }
    return this.graphicsLayer { translationX = x.value.dp.toPx() }
}

/**
 * Pops the element in (a spring from 60 percent, fading in) when [late] is true, that is when it appears while the screen is
 * already showing; an element that was there from the start gets no animation object at all. Read while drawing.
 */
@Composable
fun Modifier.popInWhenNew(late: Boolean, origin: TransformOrigin = TransformOrigin.Center): Modifier {
    if (!late) return this
    val reduce = rememberReduceMotion()
    val p = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, Motion.pop(reduce)) }
    return this.graphicsLayer {
        val s = 0.6f + 0.4f * p.value
        scaleX = s
        scaleY = s
        alpha = p.value.coerceIn(0f, 1f)
        transformOrigin = origin
    }
}

/** The light taps of the app. Only these are used, so haptics stay rare and alike. */
object Haptics {
    fun send(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.ContextClick)
    fun menu(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.LongPress)
    fun reaction(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.ContextClick)
    fun threshold(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.SegmentTick)
    fun toggle(h: HapticFeedback, on: Boolean) = h.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
    fun connected(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.Confirm)
    fun ended(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.ContextClick)
    fun error(h: HapticFeedback) = h.performHapticFeedback(HapticFeedbackType.Reject)
}
