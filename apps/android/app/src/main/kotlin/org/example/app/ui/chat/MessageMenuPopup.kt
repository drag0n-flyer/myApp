package org.example.app.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Where a message's menu goes. It sits below the message when it fits there, else above, so it never covers the message
 * it belongs to; only when neither side has room does it take the larger side, kept fully on screen. [region] is the
 * part of the window the message list occupies (the menu stays inside it when it can, so the top bar and the composer
 * stay free); only the part of the message that is inside the region counts, which handles a message that is taller than
 * the screen or half scrolled out. [alignEnd] lines the menu up with the bubble's end edge (my messages).
 */
internal class MessageMenuPositioner(
    private val region: IntRect?,
    private val alignEnd: Boolean,
    private val margin: Int,
) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset =
        IntOffset(x(anchorBounds, windowSize, layoutDirection, popupContentSize), y(anchorBounds, windowSize, popupContentSize))

    private fun x(anchor: IntRect, window: IntSize, direction: LayoutDirection, popup: IntSize): Int {
        val ltr = direction == LayoutDirection.Ltr
        val raw = if (alignEnd == ltr) anchor.right - popup.width else anchor.left
        return raw.coerceIn(margin, maxOf(margin, window.width - popup.width - margin))
    }

    private fun y(anchor: IntRect, window: IntSize, popup: IntSize): Int {
        val listTop = maxOf(region?.top ?: 0, margin)
        val listBottom = maxOf(listTop, minOf(region?.bottom ?: window.height, window.height - margin))
        // The part of the message that can be seen.
        val top = anchor.top.coerceIn(listTop, listBottom)
        val bottom = anchor.bottom.coerceIn(listTop, listBottom)
        if (bottom + popup.height <= listBottom) return bottom
        if (top - popup.height >= listTop) return top - popup.height
        // Not inside the list on either side: use the whole window.
        val winTop = margin
        val winBottom = window.height - margin
        val below = winBottom - bottom
        val above = top - winTop
        val y = when {
            below >= popup.height -> bottom
            above >= popup.height -> top - popup.height
            below >= above -> bottom
            else -> top - popup.height
        }
        return y.coerceIn(winTop, maxOf(winTop, winBottom - popup.height))
    }
}

/** A message's menu in a popup placed by [MessageMenuPositioner]. [content] sits in a column that scrolls when the screen is short. */
@Composable
internal fun MessageMenuPopup(
    region: IntRect?,
    alignEnd: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val margin = with(LocalDensity.current) { 8.dp.roundToPx() }
    val positioner = remember(region, alignEnd, margin) { MessageMenuPositioner(region, alignEnd, margin) }
    val configuration = LocalConfiguration.current
    val reduce = rememberReduceMotion()
    // The menu grows out of the message it belongs to (a spring), starting from the bubble's edge.
    val grow = remember { Animatable(if (reduce) 1f else 0.6f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, Motion.pop(reduce)) }
    Popup(popupPositionProvider = positioner, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Surface(
            modifier = Modifier.graphicsLayer {
                scaleX = grow.value
                scaleY = grow.value
                alpha = ((grow.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0.5f)
            },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 8.dp,
        ) {
            Column(
                Modifier
                    .widthIn(min = 200.dp, max = (configuration.screenWidthDp - 16).dp)
                    .heightIn(max = (configuration.screenHeightDp - 16).dp)
                    .verticalScroll(rememberScrollState()),
            ) { content() }
        }
    }
}

/** One compact action row of the menu (44dp). */
@Composable
internal fun MenuRow(onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
