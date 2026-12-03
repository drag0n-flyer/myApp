package org.example.app.ui.chat

import androidx.compose.ui.graphics.TransformOrigin
import org.example.app.ui.theme.popInWhenNew
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.example.app.R
import org.example.app.core.calls.DataFormat
import org.example.app.core.chats.DeliveryStatus
import org.example.app.core.chats.Message
import org.example.app.core.chats.MessageContent
import org.example.app.core.chats.SafeFileName
import org.example.app.core.chats.isVideo
import org.example.app.core.profile.AvatarColor
import org.example.app.core.settings.MediaKind
import org.example.app.ui.Avatar
import org.example.app.ui.dataSizeText
import org.example.app.ui.media.FileBubble
import org.example.app.ui.media.MediaHost
import org.example.app.ui.media.PhotoBubble
import org.example.app.ui.media.VoiceBubble
import org.example.app.ui.previewText
import org.example.app.ui.theme.appColors
import org.example.app.ui.theme.isDarkTheme

private val BUBBLE_RADIUS = 16.dp
private val TAIL_SIZE = 8.dp
private const val MAX_WIDTH_FRACTION = 0.8f
private val MAX_BUBBLE_WIDTH = 460.dp
private val BODY_STYLE = TextStyle(fontSize = 16.sp, lineHeight = 21.sp)

/** What a message in the chat needs from outside: who is "you", who it replies to, and the download rule. */
@Composable
fun MessageBubble(
    message: Message,
    isOwn: Boolean,
    replyTo: Message?,
    replyAuthor: String?,
    autoDownloads: (MediaKind) -> Boolean,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the message menu; null for no menu. */
    onLongPress: (() -> Unit)? = null,
    /** The menu itself, placed over the bubble (a `DropdownMenu`). */
    menu: @Composable () -> Unit = {},
    /** Tap on the quote: jump to the message it quotes. */
    onQuoteClick: () -> Unit = {},
    /** "Try again" on a message that was not sent. */
    onRetry: () -> Unit = {},
    /** Briefly true after a jump to this message. */
    highlighted: Boolean = false,
    /** What photo, file and voice bubbles need from the screen; null shows them without opening anything. */
    media: MediaHost? = null,
    /** In a group, the sender's name when this message starts a run of theirs: shown in their colour at the top of the bubble. */
    senderName: String? = null,
    /** A group message from a person I blocked: shown as one line with "Show" until the person asks to see it. */
    collapsed: Boolean = false,
    onShowCollapsed: () -> Unit = {},
    /** First and last bubble of a run by one sender: only the first has the tail and more space above. */
    runFirst: Boolean = true,
    runLast: Boolean = true,
    /** Reply to this message (swipe toward the trailing side, or the "Reply" accessibility action); null where Reply does not apply. */
    onSwipeReply: (() -> Unit)? = null,
    /** A tap on an answer of a poll: the answer's ID. */
    onVote: (String) -> Unit = {},
    /** A voter's name for the "View votes" sheet, from the account ID. */
    voterName: (String) -> String = { it },
    /** In a group, true on incoming bubbles: a 28dp column at the start holds the sender's avatar beside the last bubble of a run. */
    groupSlot: Boolean = false,
    /** The sender's name, for the avatar beside the last bubble of their run; null leaves the slot empty. */
    avatarName: String? = null,
    /** True for the newest messages: their tick, size and reactions change while the person watches. Older ones skip that machinery, which keeps scrolling light. */
    liveChanges: Boolean = true,
    /** Applied to the bubble alone (not the row around it): the lift while its menu is open. */
    bubbleModifier: Modifier = Modifier,
    /** How much of the available width a bubble may take. */
    maxWidthFraction: Float = MAX_WIDTH_FRACTION,
) {
    val content = message.content
    if (content is MessageContent.System) {
        SystemLine(previewText(message.preview), modifier)
        return
    }
    if (collapsed && !isOwn) {
        BlockedLine(modifier, onShowCollapsed)
        return
    }
    val colors = appColors()
    val base = if (isOwn) colors.bubbleOut else colors.bubbleIn
    val reduce = rememberReduceMotion()
    // The flash after a jump is a band behind the whole row (see flashBand); the bubble keeps its own colour.
    val fill = base
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The tail is the square top corner of the first bubble of a run; the little triangle beside it is drawn behind.
    val squareCorner = if (runFirst) 0.dp else BUBBLE_RADIUS
    val shape = RoundedCornerShape(
        topStart = if (isOwn) BUBBLE_RADIUS else squareCorner,
        topEnd = if (isOwn) squareCorner else BUBBLE_RADIUS,
        bottomEnd = BUBBLE_RADIUS, bottomStart = BUBBLE_RADIUS,
    )
    val optionsLabel = stringResource(R.string.chat_message_options)
    val press = if (onLongPress == null) Modifier else Modifier
        .pointerInput(onLongPress) { detectTapGestures(onLongPress = { onLongPress() }) }
        .semantics { onLongClick(optionsLabel) { onLongPress(); true } }
    val replyLabel = stringResource(R.string.chat_action_reply)
    val replyAction = if (onSwipeReply == null) Modifier else Modifier.semantics { customActions = listOf(CustomAccessibilityAction(replyLabel) { onSwipeReply(); true }) }
    val reactionCounts = remember(message.reactions) { message.reactions.groupingBy { it }.eachCount().entries.toList() }
    val reactionRoom = if (reactionCounts.isNotEmpty()) 14.dp else 0.dp
    val attachment = content.isAttachment()
    val parts = rememberMetaParts(message, isOwn, attachment, animateTick = liveChanges)
    androidx.compose.runtime.CompositionLocalProvider(LocalMessageLongPress provides onLongPress) {
    SwipeToReply(onSwipeReply, modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().then(replyAction)
                .padding(start = 8.dp, end = 8.dp, top = if (runFirst) 8.dp else 2.dp, bottom = reactionRoom),
            horizontalArrangement = if (isOwn) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (groupSlot && !isOwn) {
                Box(Modifier.size(28.dp)) { if (avatarName != null) Avatar(avatarName, size = 28.dp, colorKey = message.senderId) }
                Spacer(Modifier.width(4.dp))
            }
            Box(
                bubbleModifier
                    .capWidth(maxWidthFraction, MAX_BUBBLE_WIDTH)
                    .drawBehind { if (runFirst) drawTail(fill, isOwn != rtl, TAIL_SIZE.toPx()) },
            ) {
                // A text bubble changes size when it is edited or deleted: it moves to its new size, it does not jump.
                val sizeChange = if (liveChanges && (content is MessageContent.Text || content is MessageContent.Deleted)) Modifier.animateContentSize(Motion.standard(reduce)) else Modifier
                Surface(shape = shape, color = fill, contentColor = colors.onBubble, modifier = Modifier.then(sizeChange).then(press)) {
                    Column {
                        if (senderName != null && !isOwn) SenderLine(senderName, message.senderId)
                        if (message.replyToId != null) {
                            ReplyQuote(replyTo, replyAuthor ?: stringResource(R.string.you), onQuoteClick, isOwn, Modifier.padding(6.dp))
                        }
                        Body(message, parts, isOwn, autoDownloads, onDownload, media, onVote, voterName)
                        if (isOwn && message.status == DeliveryStatus.Failed) {
                            Row(
                                Modifier.align(Alignment.End).padding(end = 4.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = colors.danger, modifier = Modifier.size(14.dp))
                                Text(stringResource(R.string.chat_not_sent), style = MaterialTheme.typography.labelMedium, color = colors.danger)
                                TextButton(onClick = onRetry) { Text(stringResource(R.string.chat_try_again)) }
                            }
                        }
                    }
                }
                // Reactions hang under the bubble's lower edge as small pills.
                // The row pops in with the first reaction that arrives while the message is on screen.
                val wasBare = remember { booleanArrayOf(false) }
                if (reactionCounts.isEmpty()) wasBare[0] = true
                if (reactionCounts.isNotEmpty()) {
                    ReactionPills(
                        reactionCounts,
                        Modifier.align(if (isOwn) Alignment.BottomEnd else Alignment.BottomStart).offset(y = 12.dp).padding(horizontal = 8.dp)
                            .popInWhenNew(wasBare[0], TransformOrigin(if (isOwn) 1f else 0f, 0f)),
                    )
                }
                // The menu (when open) measures this box: it is exactly the bubble.
                Box(Modifier.matchParentSize()) { menu() }
            }
        }
    }
    }
}

/** Limits the width the content may take to [fraction] of what the parent offers, and to [max]. */
private fun Modifier.capWidth(fraction: Float, max: androidx.compose.ui.unit.Dp): Modifier = layout { measurable, constraints ->
    val limit = minOf((constraints.maxWidth * fraction).toInt(), max.roundToPx()).coerceAtLeast(constraints.minWidth)
    val placeable = measurable.measure(constraints.copy(maxWidth = limit))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** The small triangle at the top corner of the first bubble of a run, on the sender's side. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTail(color: Color, atRight: Boolean, size: Float) {
    val path = Path().apply {
        if (atRight) {
            moveTo(this@drawTail.size.width, 0f)
            lineTo(this@drawTail.size.width + size, 0f)
            lineTo(this@drawTail.size.width, size * 1.25f)
        } else {
            moveTo(0f, 0f)
            lineTo(-size, 0f)
            lineTo(0f, size * 1.25f)
        }
        close()
    }
    drawPath(path, color)
}

/** Light and dark sets of eight name colours for a group; the same person always gets the same one. */
private val NAME_LIGHT = listOf(
    Color(0xFFB3261E), Color(0xFFA14A00), Color(0xFF6B7A00), Color(0xFF1B6E3A),
    Color(0xFF00696B), Color(0xFF1A5FB4), Color(0xFF5B4BB8), Color(0xFFA8327A),
)
private val NAME_DARK = listOf(
    Color(0xFFFF8A80), Color(0xFFFFB74D), Color(0xFFD4E157), Color(0xFF81C784),
    Color(0xFF4DB6AC), Color(0xFF64B5F6), Color(0xFFB39DDB), Color(0xFFF48FB1),
)

/** The sender's name in their colour at the top of the first incoming bubble of a run. One element for a screen reader. */
@Composable
private fun SenderLine(name: String, accountId: String) {
    val label = stringResource(R.string.message_info_sender_label, name)
    val color = (if (isDarkTheme()) NAME_DARK else NAME_LIGHT)[AvatarColor.index(accountId)]
    Text(
        name, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp).semantics(mergeDescendants = true) { contentDescription = label },
    )
}

/** A centred pill for a system line ("Riya joined the group"). */
@Composable
internal fun SystemLine(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        Surface(shape = RoundedCornerShape(12.dp), color = appColors().bubbleIn.copy(alpha = 0.85f)) {
            Text(
                text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Message from a blocked contact" with a "Show" button; nothing of the message is in the tree until it is shown. */
@Composable
private fun BlockedLine(modifier: Modifier, onShow: () -> Unit) {
    val showLabel = stringResource(R.string.group_blocked_show_label)
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.Start) {
        Surface(shape = RoundedCornerShape(BUBBLE_RADIUS), color = appColors().bubbleIn) {
            Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.group_blocked_message), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onShow, modifier = Modifier.semantics { contentDescription = showLabel }) { Text(stringResource(R.string.group_blocked_show)) }
            }
        }
    }
}

private fun MessageContent.isAttachment() = this is MessageContent.Photo || this is MessageContent.File || this is MessageContent.Voice

/** Reaction pills under the bubble: the emoji with a count when more than one person used it. */
@Composable
private fun ReactionPills(counts: List<Map.Entry<String, Int>>, modifier: Modifier = Modifier) {
    val all = counts.joinToString(", ") { if (it.value > 1) "${it.key} ${it.value}" else it.key }
    val label = stringResource(R.string.chat_reactions_label, all)
    Surface(
        shape = RoundedCornerShape(12.dp), color = appColors().bubbleIn, shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        // Chips that were there when the row appeared stay still; a chip that comes later, or whose count changes, pops.
        val first = remember { counts.map { it.key }.toSet() }
        Row(Modifier.padding(horizontal = 6.dp, vertical = 1.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for ((emoji, n) in counts) {
                key(emoji) { ReactionChip(emoji, n, late = emoji !in first) }
            }
        }
    }
}

/** One emoji with its count. The chip pops when it is new or its count changes, and the number rolls. */
@Composable
private fun ReactionChip(emoji: String, count: Int, late: Boolean) {
    val reduce = rememberReduceMotion()
    val scale = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(count) {
        if (seen || late) {
            scale.snapTo(if (reduce) 1f else 0.7f)
            scale.animateTo(1f, Motion.pop(reduce))
        }
        seen = true
    }
    Row(
        Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(emoji, style = TextStyle(fontSize = 13.sp))
        if (count > 1) {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    if (reduce) fadeIn(Motion.quick(true)) togetherWith fadeOut(Motion.exit(true))
                    else (slideInVertically(Motion.quick()) { direction * it } + fadeIn(Motion.quick())) togetherWith
                        (slideOutVertically(Motion.exit()) { -direction * it } + fadeOut(Motion.exit()))
                },
                label = "reactionCount",
            ) { n -> Text(n.toString(), style = MaterialTheme.typography.labelSmall, color = appColors().bubbleMeta) }
        }
    }
}

/** The quote of a replied-to message. [reply] is null while the original is older than the loaded history: a tap loads it. */
@Composable
private fun ReplyQuote(reply: Message?, author: String, onClick: () -> Unit, own: Boolean, modifier: Modifier = Modifier) {
    val text = if (reply != null) previewText(reply.preview) else stringResource(R.string.chat_original_message)
    val description = if (reply != null) stringResource(R.string.reply_to, author) + ": " + text else text
    Row(
        modifier.clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = if (own) 0.07f else 0.05f))
            .height(IntrinsicSize.Min).messageClickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(MaterialTheme.colorScheme.primary))
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            if (reply != null) Text(author, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(text, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = appColors().bubbleMeta)
        }
    }
}

/** The caption under a photo, video or file: formatted like message text, with the time line on its last line. */
@Composable
private fun Caption(caption: String?, parts: MetaParts) {
    if (caption.isNullOrEmpty()) return
    TextWithMeta(rememberFormattedText(caption), parts, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), BODY_STYLE)
}

/** The time line on its own line at the end, for bubbles whose body is not text. */
@Composable
private fun ColumnMeta(parts: MetaParts) {
    Box(Modifier.fillMaxWidth().padding(end = 10.dp, bottom = 5.dp), contentAlignment = Alignment.CenterEnd) { BubbleMeta(parts) }
}

/** The time line on a dark gradient over the lower edge of a photo or video. */
@Composable
private fun BoxScope.MediaMeta(parts: MetaParts) {
    // matchParentSize: the overlay never makes the picture wider than it is.
    Box(Modifier.matchParentSize()) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.BottomEnd,
        ) {
            BubbleMeta(parts, Modifier.padding(start = 24.dp, end = 8.dp, top = 16.dp, bottom = 5.dp), Color.White)
        }
    }
}

@Composable
private fun Body(
    message: Message, parts: MetaParts, isOwn: Boolean, autoDownloads: (MediaKind) -> Boolean, onDownload: () -> Unit, media: MediaHost?,
    onVote: (String) -> Unit, voterName: (String) -> String,
) {
    // A message of mine that has not uploaded has nothing to download; it shows as sending or failed with its own retry.
    val unsent = message.media == null && (message.status == DeliveryStatus.Sending || message.status == DeliveryStatus.Failed)
    val wasDeleted = remember { message.content is MessageContent.Deleted }
    when (val c = message.content) {
        is MessageContent.Text -> {
            val text = rememberFormattedText(c.text)
            if (c.preview == null) {
                TextWithMeta(text, parts, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), BODY_STYLE)
            } else {
                Column(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(text, Modifier.padding(horizontal = 4.dp), style = BODY_STYLE)
                    LinkPreviewCardView(c.preview!!)
                    Box(Modifier.align(Alignment.End).padding(end = 4.dp)) { BubbleMeta(parts) }
                }
            }
        }
        is MessageContent.Voice -> Box(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            VoiceBubble(message, c.duration, media, onDownload, trailing = { BubbleMeta(parts) })
        }
        is MessageContent.Poll -> {
            Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                PollBody(c, enabled = message.status != DeliveryStatus.Failed && message.status != DeliveryStatus.Sending, nameOf = voterName, onVote = onVote)
            }
            ColumnMeta(parts)
        }
        is MessageContent.Photo -> {
            val noCaption = c.caption.isNullOrEmpty()
            PhotoBubble(
                message = message,
                title = stringResource(R.string.photo_with_size, dataSizeText(DataFormat.size(c.bytes))),
                wait = !autoDownloads(MediaKind.Photo) && !unsent,
                host = media,
                onDownload = onDownload,
                overlay = { if (noCaption) MediaMeta(parts) },
            )
            Caption(c.caption, parts)
        }
        // The sender's name is never shown raw: what is shown is what open and share use.
        is MessageContent.File -> {
            if (c.isVideo) {
                val noCaption = c.caption.isNullOrEmpty()
                PhotoBubble(
                    message = message,
                    title = stringResource(R.string.video_with_length, dataSizeText(DataFormat.size(c.bytes))),
                    wait = !autoDownloads(MediaKind.Video) && !unsent,
                    host = media,
                    onDownload = onDownload,
                    video = true,
                    overlay = { if (noCaption) MediaMeta(parts) },
                )
                Caption(c.caption, parts)
            } else {
                Box(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    FileBubble(
                        message = message,
                        name = SafeFileName.of(c.name, "file"),
                        title = stringResource(R.string.file_with_size, SafeFileName.of(c.name, "file"), dataSizeText(DataFormat.size(c.bytes))),
                        size = dataSizeText(DataFormat.size(c.bytes)),
                        wait = !autoDownloads(MediaKind.File) && !unsent,
                        host = media,
                        onDownload = onDownload,
                    )
                }
                if (c.caption.isNullOrEmpty()) ColumnMeta(parts) else Caption(c.caption, parts)
            }
        }
        MessageContent.Deleted -> {
            // A message that is deleted while it is on screen: the bubble shrinks to the line and the line fades in.
            val reduce = rememberReduceMotion()
            val fade = remember { Animatable(if (wasDeleted) 1f else 0f) }
            LaunchedEffect(Unit) { fade.animateTo(1f, Motion.quick(reduce)) }
            TextWithMeta(
                AnnotatedString(previewText(message.preview)), parts, Modifier.graphicsLayer { alpha = fade.value }.padding(horizontal = 10.dp, vertical = 6.dp),
                BODY_STYLE.copy(fontStyle = FontStyle.Italic), appColors().bubbleMeta,
            )
        }
        is MessageContent.Call, MessageContent.Unsupported -> TextWithMeta(
            AnnotatedString(previewText(message.preview)), parts, Modifier.padding(horizontal = 10.dp, vertical = 6.dp), BODY_STYLE,
        )
        is MessageContent.System -> Unit
    }
    if (message.undecryptable) {
        Text(stringResource(R.string.cannot_open_message), Modifier.padding(horizontal = 10.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}
