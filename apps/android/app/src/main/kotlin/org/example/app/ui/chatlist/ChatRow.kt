package org.example.app.ui.chatlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.example.app.R
import org.example.app.ui.theme.appColors
import org.example.app.core.chats.DeliveryStatus
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import org.example.app.core.chats.MessagePreview
import org.example.app.ui.Avatar
import org.example.app.ui.previewText
import org.example.app.ui.relativeTimeText

/** What a chat row can do. [setPinned] returns false when the limit of five is reached. */
class ChatRowActions(
    val setPinned: (chatId: String, pinned: Boolean) -> Boolean,
    val setMuted: (chatId: String, muted: Boolean) -> Unit,
    val setArchived: (chatId: String, archived: Boolean) -> Unit,
    val markRead: (chatId: String) -> Unit,
    val markUnread: (chatId: String) -> Unit,
    /** Removes the chat from this device; the row asks first. */
    val delete: (chatId: String) -> Unit,
    val onPinRefused: () -> Unit,
)

/** The small icon before a call, voice or photo preview; [alert] draws it in the error colour (a missed call). */
data class PreviewGlyph(val icon: Int, val alert: Boolean)

internal fun previewGlyph(preview: MessagePreview?): PreviewGlyph? {
    val key = (preview as? MessagePreview.Resource)?.key ?: return null
    return when (key) {
        "preview_voice" -> PreviewGlyph(R.drawable.ic_mic, false)
        "preview_photo" -> PreviewGlyph(R.drawable.ic_image, false)
        "preview_missed_audio_call" -> PreviewGlyph(R.drawable.ic_call, true)
        "preview_missed_video_call" -> PreviewGlyph(R.drawable.ic_videocam, true)
        "preview_audio_call" -> PreviewGlyph(R.drawable.ic_call, false)
        "preview_video_call" -> PreviewGlyph(R.drawable.ic_videocam, false)
        else -> null
    }
}

/** One chat row (72dp): avatar, name and time on the first line, tick and preview with the pin, mute and unread marks on the second. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatRow(
    row: ChatRowModel, onClick: () -> Unit, modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
    /** Null: no selection state (one pane). True or false: the two-pane list, where the open chat's row is selected. */
    selected: Boolean? = null,
) {
    val plainPreview = row.preview?.let { previewText(it) }.orEmpty()
    // A group's last message says who wrote it: "Name: text", or "You: text" for mine.
    val preview = when {
        row.previewFromMe -> stringResource(R.string.group_you_preview, plainPreview)
        row.previewSender != null -> stringResource(R.string.group_sender_preview, row.previewSender.ifEmpty { stringResource(R.string.group_someone) }, plainPreview)
        else -> plainPreview
    }
    val clickable = if (onLongClick == null) {
        modifier.combinedClickable(role = Role.Button, onClick = onClick)
    } else {
        modifier.combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
    }
    val unread = row.unreadCount > 0 || row.markedUnread
    val reduce = rememberReduceMotion()
    val scheme = MaterialTheme.colorScheme
    val name = row.name.ifEmpty { stringResource(if (row.isGroup) R.string.group_untitled else R.string.group_someone) }
    Column(
        modifier = (if (selected == null) clickable else clickable.semantics { this.selected = selected })
            .background(if (selected == true) scheme.secondaryContainer else scheme.surface),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(name, size = 52.dp, colorKey = row.colorKey)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), fontWeight = FontWeight.SemiBold,
                    )
                    row.time?.let {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            relativeTimeText(it), maxLines = 1, fontSize = 12.sp,
                            color = if (unread && !row.muted) scheme.primary else scheme.onSurfaceVariant,
                            fontWeight = if (unread && !row.muted) FontWeight.Medium else null,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { PreviewLine(row, preview, unread) }
                    if (row.muted || row.pinned || unread) Spacer(Modifier.width(8.dp))
                    if (row.muted) {
                        Icon(
                            painterResource(R.drawable.ic_bell_off), contentDescription = stringResource(R.string.chat_muted),
                            modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant,
                        )
                    }
                    if (row.pinned) {
                        if (row.muted) Spacer(Modifier.width(4.dp))
                        Icon(
                            painterResource(R.drawable.ic_pin), contentDescription = stringResource(R.string.chat_pinned),
                            modifier = Modifier.size(16.dp), tint = scheme.onSurfaceVariant,
                        )
                    }
                    // The count it shows while it leaves: the last one, so the badge never turns into a dot on the way out.
                    val lastCount = remember { intArrayOf(0) }
                    if (row.unreadCount > 0) lastCount[0] = row.unreadCount
                    val shownCount = if (row.unreadCount > 0) row.unreadCount else if (row.markedUnread) 0 else lastCount[0]
                    AnimatedVisibility(visible = unread, enter = Motion.popIn(reduce), exit = Motion.popOut(reduce)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (row.muted || row.pinned) Spacer(Modifier.width(6.dp))
                            if (shownCount > 0) UnreadBadge(shownCount, muted = row.muted) else UnreadDot(muted = row.muted)
                        }
                    }
                }
            }
        }
        // A hairline that starts after the photo.
        HorizontalDivider(Modifier.padding(start = 80.dp), thickness = 0.5.dp, color = scheme.outlineVariant)
    }
}

/** The second line: typing, the draft, or [preview] with a tick (my last message) or a type icon (photo, voice, call). Changes between them cross-fade. */
@Composable
private fun PreviewLine(row: ChatRowModel, preview: String, unread: Boolean) {
    val reduce = rememberReduceMotion()
    Crossfade(previewKind(row), animationSpec = Motion.quick(reduce), label = "previewLine") { kind ->
        PreviewContent(row, kind, preview, unread)
    }
}

/** Which of the three second lines a row shows. */
internal enum class PreviewKind { Typing, Draft, Last }

internal fun previewKind(row: ChatRowModel): PreviewKind = when {
    row.typing -> PreviewKind.Typing
    row.draft != null -> PreviewKind.Draft
    else -> PreviewKind.Last
}

@Composable
private fun PreviewContent(row: ChatRowModel, kind: PreviewKind, preview: String, unread: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val draft = row.draft
    if (kind == PreviewKind.Typing) {
        val typingText = when {
            row.typers.size == 1 -> stringResource(R.string.group_typing_one, row.typers[0] ?: stringResource(R.string.group_someone))
            row.typers.size > 1 -> stringResource(R.string.group_typing_many, row.typers.size)
            else -> stringResource(R.string.signal_typing)
        }
        Text(typingText, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.primary, fontSize = 15.sp)
    } else if (kind == PreviewKind.Draft && draft != null) {
        val label = stringResource(R.string.chat_draft_label)
        val red = scheme.error
        // The word Draft in the error colour, then the text, on one line.
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = red)) { append(label) }
                append(" ")
                append(draft.lines().firstOrNull { it.isNotBlank() }?.trim().orEmpty())
            },
            maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, color = scheme.onSurfaceVariant,
        )
    } else {
        val glyph = previewGlyph(row.preview)
        val status = row.lastStatus
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (status != null && !row.previewFromMe) {
                val reduce = rememberReduceMotion()
                // The tick cross-fades when the message goes from sending to sent to delivered to read.
                Crossfade(status, animationSpec = Motion.quick(reduce), label = "previewTick") { s ->
                    val (icon, tint, label) = when (s) {
                        DeliveryStatus.Sending -> Triple(R.drawable.ic_schedule, scheme.onSurfaceVariant, R.string.delivery_sending)
                        DeliveryStatus.Sent -> Triple(R.drawable.ic_check, scheme.onSurfaceVariant, R.string.delivery_sent)
                        DeliveryStatus.Delivered -> Triple(R.drawable.ic_done_all, scheme.onSurfaceVariant, R.string.delivery_delivered)
                        DeliveryStatus.Read -> Triple(R.drawable.ic_done_all, appColors().tickRead, R.string.delivery_read)
                        DeliveryStatus.Failed -> Triple(R.drawable.ic_warning, scheme.error, R.string.chat_not_sent)
                    }
                    Icon(painterResource(icon), contentDescription = stringResource(label), modifier = Modifier.size(18.dp), tint = tint)
                }
                Spacer(Modifier.width(4.dp))
            }
            if (glyph != null) {
                Icon(
                    painterResource(glyph.icon), contentDescription = null, modifier = Modifier.size(16.dp),
                    tint = if (glyph.alert) scheme.error else scheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                preview, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp,
                color = if (glyph?.alert == true) scheme.error else if (unread) scheme.onSurface else scheme.onSurfaceVariant,
            )
        }
    }
}

/** The mark of a chat set unread by hand: a small dot, accent or neutral for a muted chat. */
@Composable
fun UnreadDot(muted: Boolean, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.chat_marked_unread)
    val scheme = MaterialTheme.colorScheme
    Box(modifier.semantics { contentDescription = description }.size(12.dp).background(if (muted) scheme.outline else scheme.primary, CircleShape))
}

/** True when the count grew: the new number rolls in from below and the old one leaves upwards; false rolls the other way. */
internal fun badgeRollsUp(old: Int, new: Int): Boolean = new > old

/** The unread count in a pill: accent, or neutral for a muted chat. A new number rolls in. */
@Composable
fun UnreadBadge(count: Int, muted: Boolean, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.unread_badge, count)
    val scheme = MaterialTheme.colorScheme
    val reduce = rememberReduceMotion()
    Box(
        modifier.semantics { contentDescription = description }.defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
            .background(if (muted) scheme.outline else scheme.primary, CircleShape).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                val direction = if (badgeRollsUp(initialState, targetState)) 1 else -1
                if (reduce) {
                    fadeIn(Motion.quick(true)) togetherWith fadeOut(Motion.exit(true))
                } else {
                    (slideInVertically(Motion.quick()) { direction * it } + fadeIn(Motion.quick())) togetherWith
                        (slideOutVertically(Motion.exit()) { -direction * it } + fadeOut(Motion.exit()))
                }
            },
            label = "badgeCount",
        ) { n ->
            Text(
                if (n > 99) "99+" else n.toString(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                color = if (muted) scheme.surface else scheme.onPrimary,
            )
        }
    }
}

/**
 * A chat row with swipe actions and a long-press menu. Swiping from the end edge archives (unarchives in the archive),
 * from the start edge pins or unpins. The long-press menu has the same actions, plus Mute and Mark as read, and
 * screen readers get them as custom actions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SwipeableChatRow(
    row: ChatRowModel,
    inArchive: Boolean,
    actions: ChatRowActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
) {
    val current by rememberUpdatedState(row)
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    fun togglePin() {
        if (!actions.setPinned(current.chatId, !current.pinned)) actions.onPinRefused()
    }
    fun toggleArchive() = actions.setArchived(current.chatId, !inArchive)

    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> togglePin()
                SwipeToDismissBoxValue.EndToStart -> toggleArchive()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // The row stays: the chat list is rebuilt from the store, and a pinned row only moves.
            false
        },
    )

    val pinLabel = stringResource(if (row.pinned) R.string.chat_action_unpin else R.string.chat_action_pin)
    val archiveLabel = stringResource(if (inArchive) R.string.chat_action_unarchive else R.string.chat_action_archive)
    val muteLabel = stringResource(if (row.muted) R.string.call_ctrl_unmute else R.string.call_ctrl_mute)
    val readLabel = stringResource(R.string.chat_action_mark_read)
    val unreadLabel = stringResource(R.string.chat_action_mark_unread)
    val deleteLabel = stringResource(R.string.chat_row_delete)

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = !inArchive,
        backgroundContent = {
            when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> SwipeBackground(
                    R.drawable.ic_pin, pinLabel, MaterialTheme.colorScheme.primaryContainer, Alignment.CenterStart,
                )
                SwipeToDismissBoxValue.EndToStart -> SwipeBackground(
                    if (inArchive) R.drawable.ic_unarchive else R.drawable.ic_archive, archiveLabel,
                    MaterialTheme.colorScheme.secondaryContainer, Alignment.CenterEnd,
                )
                SwipeToDismissBoxValue.Settled -> Box(Modifier.fillMaxSize())
            }
        },
    ) {
        Box {
            ChatRow(
                row, onClick, selected = selected,
                modifier = Modifier.semantics {
                    // No Pin in the archive: an archived chat is never pinned. Mark as read only with unread messages.
                    customActions = buildList {
                            if (!inArchive) add(CustomAccessibilityAction(pinLabel) { togglePin(); true })
                            add(CustomAccessibilityAction(muteLabel) { actions.setMuted(current.chatId, !current.muted); true })
                            add(CustomAccessibilityAction(archiveLabel) { toggleArchive(); true })
                            if (current.unreadCount > 0 || current.markedUnread) add(CustomAccessibilityAction(readLabel) { actions.markRead(current.chatId); true })
                            else add(CustomAccessibilityAction(unreadLabel) { actions.markUnread(current.chatId); true })
                            if (current.canDelete) add(CustomAccessibilityAction(deleteLabel) { confirmDelete = true; true })
                    }
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuOpen = true
                },
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (!inArchive) DropdownMenuItem(text = { Text(pinLabel) }, onClick = { menuOpen = false; togglePin() })
                DropdownMenuItem(text = { Text(muteLabel) }, onClick = { menuOpen = false; actions.setMuted(current.chatId, !current.muted) })
                DropdownMenuItem(text = { Text(archiveLabel) }, onClick = { menuOpen = false; toggleArchive() })
                if (row.unreadCount > 0 || row.markedUnread) {
                    DropdownMenuItem(text = { Text(readLabel) }, onClick = { menuOpen = false; actions.markRead(current.chatId) })
                } else {
                    DropdownMenuItem(text = { Text(unreadLabel) }, onClick = { menuOpen = false; actions.markUnread(current.chatId) })
                }
                if (row.canDelete) {
                    DropdownMenuItem(
                        text = { Text(deleteLabel, color = MaterialTheme.colorScheme.error) },
                        onClick = { menuOpen = false; confirmDelete = true },
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.chat_delete_title)) },
            text = { Text(stringResource(R.string.chat_delete_body)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDelete = false; actions.delete(current.chatId) }) {
                    Text(stringResource(R.string.chat_action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmDelete = false }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SwipeBackground(icon: Int, label: String, color: androidx.compose.ui.graphics.Color, align: Alignment) {
    Box(Modifier.fillMaxSize().background(color).padding(horizontal = 24.dp), contentAlignment = align) {
        Icon(painterResource(icon), contentDescription = label)
    }
}
