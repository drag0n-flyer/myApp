package org.example.app.ui.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.example.app.R
import org.example.app.core.account.AccountError
import org.example.app.core.chats.DeliveryStatus
import org.example.app.core.chats.Message
import org.example.app.core.chats.MessageContent
import org.example.app.ui.chat.MessageBubble
import org.example.app.ui.theme.appColors

/** The text and the two buttons under the picture (or beside it, in two panes). [showChat] is false when the host draws the chat itself. */
@Composable
fun WelcomeScreen(
    canCreateAccount: Boolean,
    busy: Boolean,
    error: AccountError?,
    onGetStarted: () -> Unit,
    onHaveAccount: () -> Unit,
    onOtherServer: () -> Unit,
    showChat: Boolean = true,
) {
    val brand = stringResource(R.string.app_name)
    val title: @Composable (Modifier) -> Unit = { m ->
        Column(m.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                brand, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.ob_welcome_line), Modifier.padding(top = 6.dp), fontSize = 16.sp, lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
    }
    val buttons: @Composable () -> Unit = {
        if (error != null && error != AccountError.Cancelled) ErrorLine(accountErrorText(error), Modifier.padding(bottom = 8.dp))
        if (canCreateAccount) {
            PrimaryButton(stringResource(R.string.ob_get_started), onGetStarted, busy = busy)
            Row(Modifier.fillMaxWidth()) {
                TextAction(stringResource(R.string.ob_have_account), onHaveAccount, Modifier.weight(1f), enabled = !busy)
                TextAction(stringResource(R.string.ob_other_server), onOtherServer, Modifier.weight(1f), enabled = !busy)
            }
        } else {
            PrimaryButton(stringResource(R.string.ob_have_account), onHaveAccount)
        }
    }
    if (showChat) {
        Column(Modifier.fillMaxSize()) {
            WelcomeChat(Modifier.weight(1f).fillMaxWidth().heightIn(min = 140.dp), rounded = true)
            title(Modifier.padding(start = STEP_MARGIN, end = STEP_MARGIN, top = 22.dp))
            Column(Modifier.padding(start = STEP_MARGIN, end = STEP_MARGIN, top = 14.dp, bottom = 20.dp).navigationBarsPadding()) { buttons() }
        }
    } else {
        // Two panes: the name, the line and the buttons, stacked and centred in the step's pane.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 340.dp).padding(horizontal = STEP_MARGIN), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                title(Modifier)
                Column { buttons() }
            }
        }
    }
}

/** The sample conversation, built once; times read 18:02 and 18:03 in the phone's own clock. */
private fun sampleMessages(landed: String, finally: String, onMyWay: String): List<Message> {
    val zone = ZoneId.systemDefault()
    fun at(minute: Int) = LocalDate.now(zone).atTime(LocalTime.of(18, minute)).atZone(zone).toInstant()
    fun msg(id: String, own: Boolean, content: MessageContent, minute: Int, status: DeliveryStatus, reactions: List<String> = emptyList()) =
        Message(id, if (own) "me" else "maya", at(minute), content, status, replyToId = null, reactions = reactions)
    return listOf(
        msg("w1", false, MessageContent.Text(landed), 2, DeliveryStatus.Read),
        msg("w2", true, MessageContent.Text(finally), 2, DeliveryStatus.Sent),
        msg("w3", false, MessageContent.Voice(7.0), 2, DeliveryStatus.Read),
        msg("w4", true, MessageContent.Text(onMyWay), 3, DeliveryStatus.Sent),
    )
}

/**
 * The picture that shows the product: the chat wallpaper with a short conversation drawn by the app's own message bubbles.
 * Plays once, holds, and repeats about every ten seconds ([loop]; beside a form it plays once and holds). It pauses while the
 * screen is not visible. With animations off, or under an instrumented test, it shows the last picture and nothing moves.
 * Hidden from screen readers and from touch.
 */
@Composable
fun WelcomeChat(modifier: Modifier = Modifier, rounded: Boolean, loop: Boolean = true) {
    val colors = appColors()
    val landed = stringResource(R.string.ob_demo_landed)
    val finally = stringResource(R.string.ob_demo_finally)
    val onMyWay = stringResource(R.string.ob_demo_on_my_way)
    val base = remember(landed, finally, onMyWay) { sampleMessages(landed, finally, onMyWay) }
    val reduce = rememberReduceMotion()

    val enter = remember { List(4) { Animatable(if (reduce) 1f else 0f) } }
    var read by remember { mutableStateOf(reduce) }
    var heart by remember { mutableStateOf(reduce) }
    val pill = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }

    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(reduce, loop) {
        if (reduce) {
            enter.forEach { it.snapTo(1f) }
            read = true; heart = true
            return@LaunchedEffect
        }
        val bubbleSpring = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
        // Runs only while the screen is visible: stopped when the app goes to the background, started again when it returns.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            do {
                enter.forEach { it.snapTo(0f) }
                read = false; heart = false
                pill.snapTo(0f); fade.snapTo(1f)
                delay(300)
                launch { enter[0].animateTo(1f, bubbleSpring) }
                delay(1300)
                launch { enter[1].animateTo(1f, bubbleSpring) }
                delay(1800)
                launch { enter[2].animateTo(1f, bubbleSpring) }
                read = true
                delay(1800)
                launch { enter[3].animateTo(1f, bubbleSpring) }
                delay(1200)
                heart = true
                delay(600)
                pill.animateTo(1f, tween(500))
                delay(1900)
                if (loop) launch { fade.animateTo(0f, tween(400)) }
                pill.animateTo(0f, tween(400))
                delay(300)
            } while (loop)
        }
    }

    val shape = if (rounded) RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp) else RoundedCornerShape(0.dp)
    val messages = base.mapIndexed { i, m ->
        when (i) {
            1 -> m.copy(status = if (read) DeliveryStatus.Read else DeliveryStatus.Sent)
            2 -> m.copy(reactions = if (heart) listOf("❤️") else emptyList())
            3 -> m.copy(status = if (read) DeliveryStatus.Delivered else DeliveryStatus.Sent)
            else -> m
        }
    }
    Box(modifier.clip(shape).background(colors.chatWallpaper).clearAndSetSemantics {}) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().padding(top = 44.dp, bottom = 18.dp).graphicsLayer { alpha = fade.value },
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
        ) {
            messages.forEachIndexed { i, m ->
                val p = enter[i].value
                Box(
                    Modifier.graphicsLayer {
                        alpha = p.coerceIn(0f, 1f)
                        translationY = (1f - p) * 14.dp.toPx()
                        val s = 0.96f + 0.04f * p
                        scaleX = s; scaleY = s
                    }.animateContentSize(),
                ) {
                    MessageBubble(
                        message = m, isOwn = m.senderId == "me", replyTo = null, replyAuthor = null,
                        autoDownloads = { false }, onDownload = {},
                    )
                }
            }
        }
        CallPill(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp), pill.value)
        // The picture is not touchable: a tap on the sample voice message does nothing.
        Box(
            Modifier.matchParentSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    down.consume()
                }
            },
        )
    }
}

/** "Maya is calling" with a round green call button; slides down from above the top edge and back. */
@Composable
private fun CallPill(modifier: Modifier, shown: Float) {
    Surface(
        modifier.graphicsLayer {
            translationY = -(1f - shown) * 160.dp.toPx()
            alpha = if (shown <= 0f) 0f else 1f
        },
        shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.background, shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 7.dp, end = 8.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.ob_demo_calling), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Box(Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_call), contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
