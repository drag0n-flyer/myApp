package org.example.app.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import org.example.app.ui.theme.Haptics
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.pressScale
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import org.example.app.ui.theme.appColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.ui.media.AttachChoice
import org.example.app.ui.media.CaptureState
import org.example.app.core.chats.VoiceGesture
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import org.example.app.ui.chat.emoji.EmojiEdit
import org.example.app.ui.chat.emoji.EmojiInput
import org.example.app.ui.chat.emoji.EmojiPanel
import org.example.app.ui.chat.emoji.RecentEmojiStore
import org.example.app.messaging.content.TextLimit

/** The bar above the composer: who is being replied to, or that a message is being edited. */
sealed interface ComposerBar {
    data class Replying(val author: String, val preview: String) : ComposerBar
    data object Editing : ComposerBar
}

/**
 * Attach, message field, and a mic that turns into send once there is text. The text belongs to the caller, which keeps
 * a draft per chat and fills the field when a message is edited. [bar] shows above the field with a close button.
 */
@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun Composer(
    enabled: Boolean,
    text: String,
    onTextChange: (String) -> Unit,
    onSend: (String) -> Unit,
    onAttach: (AttachChoice) -> Unit,
    onRecordVoice: () -> Unit,
    modifier: Modifier = Modifier,
    bar: ComposerBar? = null,
    onCloseBar: () -> Unit = {},
    /** False hides the Camera row (a phone without a camera). */
    showCamera: Boolean = true,
    /** The voice message in progress (hold bar, locked bar, preview) and the microphone's gesture callbacks. */
    voice: VoiceUi = VoiceUi.None,
    /** The preview made for the first link of the text, shown above the field with a remove control. */
    preview: org.example.app.core.chats.LinkPreviewCard? = null,
    onRemovePreview: () -> Unit = {},
    /** True while a photo's or file's caption is being edited: sending nothing then removes the caption. */
    allowBlankSend: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val reduce = rememberReduceMotion()
    val recordingPhase = (voice.state as? CaptureState.Recording)?.phase
    LaunchedEffect(voice.state is CaptureState.Recording) {
        if (voice.state is CaptureState.Recording) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(recordingPhase) {
        if (recordingPhase == VoiceGesture.State.willCancel || recordingPhase == VoiceGesture.State.willLock) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    var across by remember { mutableFloatStateOf(0f) }
    // Replying or editing puts the cursor in the field at once, as the person goes on to type.
    val fieldFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(bar) { if (bar != null && enabled) runCatching { fieldFocus.requestFocus() } }
    var sheet by rememberSaveable { mutableStateOf(false) }
    // The caller owns the text; the cursor lives here and goes to the end whenever the caller replaces the text.
    var field by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
    if (field.text != text) field = TextFieldValue(text, TextRange(text.length))
    // The emoji panel takes the keyboard's place. Panel and keyboard share one total height, so nothing jumps when
    // switching: the panel is that height minus whatever the keyboard (or the navigation bar) already covers.
    val context = LocalContext.current
    val recentStore = remember { RecentEmojiStore(runCatching { context.getSharedPreferences(RecentEmojiStore.FILE, android.content.Context.MODE_PRIVATE) }.getOrNull()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    var panel by rememberSaveable { mutableStateOf(false) }
    var toKeyboard by remember { mutableStateOf(false) }
    val imePx = WindowInsets.ime.getBottom(density)
    val navPx = WindowInsets.navigationBars.getBottom(density)
    val imeInsets = WindowInsets.ime
    LaunchedEffect(Unit) { snapshotFlow { imeInsets.getBottom(density) }.debounce(120).collect { if (it > 0) KeyboardMemory.px = it } }
    val screenPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.roundToPx() }
    val totalPx = minOf(if (KeyboardMemory.px > 0) KeyboardMemory.px else with(density) { 280.dp.roundToPx() } + navPx, (screenPx * 0.45f).toInt())
    val panelPx = (totalPx - maxOf(imePx, navPx)).coerceAtLeast(0)
    LaunchedEffect(panel, toKeyboard, imePx) { if (panel && toKeyboard && imePx >= totalPx - 2) { panel = false; toKeyboard = false } }
    LaunchedEffect(toKeyboard) { if (toKeyboard) { kotlinx.coroutines.delay(1500); if (toKeyboard) { panel = false; toKeyboard = false } } }
    BackHandler(enabled = panel) { panel = false; toKeyboard = false }
    val fieldTouches = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    LaunchedEffect(fieldTouches) {
        fieldTouches.interactions.collect { if (it is PressInteraction.Release && panel) { toKeyboard = true; keyboard?.show() } }
    }
    fun applyEmojiEdit(edit: EmojiEdit) {
        val cut = TextLimit.truncate(edit.text)
        field = TextFieldValue(cut, TextRange(if (cut == edit.text) edit.cursor else cut.length))
        onTextChange(cut)
    }
    Column(modifier.fillMaxWidth().imePadding().navigationBarsPadding()) {
        // The reply or edit bar slides up from behind the composer and back; it keeps its last text while it leaves.
        val lastBar = remember { arrayOf(bar) }
        if (bar != null) lastBar[0] = bar
        AnimatedVisibility(
            visible = bar != null,
            enter = slideInVertically(Motion.standard(reduce)) { it } + expandVertically(Motion.standard(reduce), expandFrom = Alignment.Bottom) + fadeIn(Motion.standard(reduce)),
            exit = slideOutVertically(Motion.exit(reduce)) { it } + shrinkVertically(Motion.exit(reduce), shrinkTowards = Alignment.Bottom) + fadeOut(Motion.exit(reduce)),
        ) { lastBar[0]?.let { ReplyEditBar(it, onCloseBar) } }
        if (preview != null) {
            LinkPreviewCardView(preview, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), onRemove = onRemovePreview)
        }
        val locked = voice.state as? CaptureState.Recording
        if (voice.hint && voice.state == CaptureState.Idle) VoiceHint()
        if (voice.state is CaptureState.Preview) {
            PreviewBar(voice.state, voice)
        } else if (locked != null && !voice.holding) {
            LockedBar(locked, voice)
        } else Row(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (locked != null) {
                HoldBar(locked, across, Modifier.weight(1f))
            } else {
                // The field is one rounded pill: attach at its start, the camera at its end while it is empty.
                // The field grows line by line: its height follows the text instead of jumping.
                Surface(shape = RoundedCornerShape(24.dp), color = appColors().bubbleIn, shadowElevation = 1.dp, modifier = Modifier.weight(1f).animateContentSize(Motion.quick(reduce))) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        val showingPanel = panel && !toKeyboard
                        IconButton(
                            onClick = {
                                if (showingPanel) {
                                    toKeyboard = true
                                    runCatching { fieldFocus.requestFocus() }
                                    keyboard?.show()
                                } else {
                                    toKeyboard = false
                                    panel = true
                                    runCatching { fieldFocus.requestFocus() }
                                    keyboard?.hide()
                                }
                            },
                            enabled = enabled,
                        ) {
                            Icon(
                                painterResource(if (showingPanel) R.drawable.ic_keyboard else R.drawable.ic_emoji),
                                contentDescription = stringResource(if (showingPanel) R.string.keyboard_button else R.string.emoji_button),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextField(
                            value = field,
                            onValueChange = { value ->
                                val cut = TextLimit.truncate(value.text)
                                field = if (cut == value.text) value else TextFieldValue(cut, TextRange(cut.length))
                                onTextChange(cut)
                            },
                            enabled = enabled,
                            placeholder = { Text(stringResource(if (enabled) R.string.message_hint else R.string.sending_paused_hint)) },
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodyLarge,
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
                            ),
                            interactionSource = fieldTouches,
                            modifier = Modifier.weight(1f).focusRequester(fieldFocus),
                        )
                        IconButton(onClick = { panel = false; toKeyboard = false; sheet = true }, enabled = enabled) {
                            Icon(painterResource(R.drawable.ic_attach), contentDescription = stringResource(R.string.attach), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        // The camera slides away once there is text, and comes back when the field is empty.
                        AnimatedVisibility(
                            visible = text.isBlank() && showCamera,
                            enter = expandHorizontally(Motion.standard(reduce)) + fadeIn(Motion.standard(reduce)),
                            exit = shrinkHorizontally(Motion.exit(reduce)) + slideOutHorizontally(Motion.exit(reduce)) { it / 2 } + fadeOut(Motion.exit(reduce)),
                        ) {
                            IconButton(onClick = { onAttach(AttachChoice.Camera) }, enabled = enabled) {
                                Icon(painterResource(R.drawable.ic_camera), contentDescription = stringResource(R.string.attach_camera), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // The microphone and the send button turn into each other: one scales and fades out as the other scales and fades in.
            AnimatedContent(
                targetState = text.isNotBlank() || allowBlankSend,
                transitionSpec = {
                    if (reduce) fadeIn(Motion.quick(true)) togetherWith fadeOut(Motion.exit(true))
                    else (scaleIn(Motion.pop(), initialScale = 0.5f) + fadeIn(Motion.quick())) togetherWith
                        (scaleOut(Motion.exit(), targetScale = 0.5f) + fadeOut(Motion.exit()))
                },
                label = "sendOrMic",
            ) { sending ->
                if (sending) {
                    val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    FilledIconButton(
                        onClick = { Haptics.send(haptic); onSend(text) }, enabled = enabled, interactionSource = press,
                        modifier = Modifier.size(48.dp).pressScale(press, 0.94f),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) {
                        Icon(painterResource(R.drawable.ic_send), contentDescription = stringResource(R.string.send))
                    }
                } else {
                    MicButton(enabled, voice, onRecordVoice) { across = it }
                }
            }
        }
        if (panel && locked == null && voice.state !is CaptureState.Preview) {
            EmojiPanel(
                recent = recentStore.recent,
                onEmoji = { emoji ->
                    recentStore.used(emoji)
                    applyEmojiEdit(EmojiInput.insert(field.text, field.selection.start, field.selection.end, emoji))
                },
                onBackspace = { EmojiInput.backspace(field.text, field.selection.start, field.selection.end)?.let(::applyEmojiEdit) },
                modifier = Modifier.height(with(density) { panelPx.toDp() }),
            )
        }
    }
    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 24.dp, top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                AttachTile(R.string.attach_photo, R.drawable.ic_image, Modifier.weight(1f)) { sheet = false; onAttach(AttachChoice.Photo) }
                if (showCamera) AttachTile(R.string.attach_camera, R.drawable.ic_camera, Modifier.weight(1f)) { sheet = false; onAttach(AttachChoice.Camera) }
                AttachTile(R.string.attach_file, R.drawable.ic_file, Modifier.weight(1f)) { sheet = false; onAttach(AttachChoice.File) }
                AttachTile(R.string.attach_poll, R.drawable.ic_poll, Modifier.weight(1f)) { sheet = false; onAttach(AttachChoice.Poll) }
            }
        }
    }
}

/** The reply or edit bar above the field: an accent bar, who is answered and what they said, and Close. */
@Composable
private fun ReplyEditBar(bar: ComposerBar, onClose: () -> Unit) {
    val label = when (bar) {
        is ComposerBar.Replying -> stringResource(R.string.chat_replying_to, bar.author)
        ComposerBar.Editing -> stringResource(R.string.chat_editing)
    }
    Surface(
        shape = RoundedCornerShape(16.dp), color = appColors().bubbleIn, shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 6.dp),
    ) {
        Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp).width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp).semantics(mergeDescendants = true) {}) {
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                if (bar is ComposerBar.Replying) {
                    Text(bar.preview, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.chat_bar_close))
            }
        }
    }
}

/** One entry of the attach sheet: a round accent tile with the icon, and its name under it. */
@Composable
private fun AttachTile(label: Int, icon: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(56.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

/** The keyboard's last height in this process, so the emoji panel can take exactly its place. */
private object KeyboardMemory {
    @Volatile var px = 0
}
