package org.example.app.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/**
 * The long press of the message a control sits in. A tappable part of a bubble (photo, file, poll answer, quote, link)
 * takes the touch away from the bubble, so without this a long press on it would count as a tap on release; with it the
 * long press opens the message's menu, like anywhere else on the bubble. Null where there is no menu (composer, previews).
 */
val LocalMessageLongPress = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Like `clickable`, plus the long press of the message around it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.messageClickable(
    role: Role? = null, onClickLabel: String? = null, enabled: Boolean = true, onClick: () -> Unit,
): Modifier = combinedClickable(
    enabled = enabled, onClickLabel = onClickLabel, role = role, onLongClick = LocalMessageLongPress.current, onClick = onClick,
)
