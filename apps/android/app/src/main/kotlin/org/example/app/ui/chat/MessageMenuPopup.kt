package org.example.app.ui.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import org.example.app.ui.theme.Motion
import org.example.app.ui.theme.rememberReduceMotion
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/** Where the two parts of a message's menu go, as window y coordinates. */
internal data class MenuPlacement(val barY: Int, val listY: Int)

/**
 * The reaction bar sits directly above the pressed bubble and the action list directly below it. With no room below, the
 * list goes above the bar. When the bubble is taller than the room, the list overlaps its lower part but never its first
 * line ([firstLine] tall). [listTop] and [listBottom] bound the part of the window the message list fills. A bar of height 0
 * means the message has no reactions to offer.
 */
internal fun placeMenu(anchor: IntRect, listTop: Int, listBottom: Int, barH: Int, listH: Int, firstLine: Int, gap: Int): MenuPlacement {
    val barY = if (barH == 0) anchor.top else maxOf(anchor.top - barH - gap, listTop)
    val belowY = minOf(anchor.bottom, listBottom) + gap
    if (belowY + listH <= listBottom) return MenuPlacement(barY, belowY)
    val aboveY = (if (barH == 0) anchor.top else barY) - listH - gap
    if (aboveY >= listTop) return MenuPlacement(barY, aboveY)
    val overlapY = maxOf(listBottom - listH, anchor.top + firstLine)
    return MenuPlacement(barY, overlapY)
}

/** The x of a menu part: lined up with the bubble's end edge (mine) or start edge, kept on screen. */
internal fun menuX(anchor: IntRect, width: Int, windowWidth: Int, alignEnd: Boolean, ltr: Boolean, margin: Int): Int {
    val raw = if (alignEnd == ltr) anchor.right - width else anchor.left
    return raw.coerceIn(margin, maxOf(margin, windowWidth - width - margin))
}

/**
 * A message's menu: [bar] (the reactions, may be null) directly above the bubble and [list] (the actions) directly below it,
 * both in one full-window popup so the bubble itself stays visible and untouched. A tap anywhere else closes it.
 * Call it from inside the bubble: the bubble's bounds are the anchor.
 */
@Composable
internal fun MessageMenuPopup(
    region: IntRect?,
    alignEnd: Boolean,
    onDismiss: () -> Unit,
    bar: (@Composable () -> Unit)?,
    list: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.roundToPx() }
    val gap = with(density) { 4.dp.roundToPx() }
    val firstLine = with(density) { 40.dp.roundToPx() }
    val configuration = LocalConfiguration.current
    val reduce = rememberReduceMotion()
    // The bubble this was called from (the parent box fills it), in screen coordinates, and where the app window sits on
    // the screen; the popup itself waits for it. The popup window has its own origin (inside the system bars), so everything
    // is turned into that origin before it is placed.
    var anchor by remember { mutableStateOf<IntRect?>(null) }
    var windowShift by remember { mutableStateOf(IntOffset.Zero) }
    var popupOrigin by remember { mutableStateOf(IntOffset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { c ->
        val screen = c.positionOnScreen()
        val inWindow = c.positionInWindow()
        windowShift = IntOffset((screen.x - inWindow.x).toInt(), (screen.y - inWindow.y).toInt())
        anchor = IntRect(screen.x.toInt(), screen.y.toInt(), screen.x.toInt() + c.size.width, screen.y.toInt() + c.size.height)
    })
    val onScreen = anchor ?: return
    val bubble = onScreen.translate(-popupOrigin)
    val regionHere = region?.translate(windowShift - popupOrigin)
    val grow = remember { Animatable(if (reduce) 1f else 0.6f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, Motion.pop(reduce)) }
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    Popup(
        popupPositionProvider = remember { object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
        } },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Layout(
            modifier = Modifier.fillMaxSize()
                .onGloballyPositioned { c -> c.positionOnScreen().let { popupOrigin = IntOffset(it.x.toInt(), it.y.toInt()) } }
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
            content = {
                if (bar != null) Box(Modifier.layoutId("bar")) { MenuSurface(grow, alignEnd, 1f) { bar() } }
                Box(Modifier.layoutId("list")) { MenuSurface(grow, alignEnd, 0f) {
                    Column(
                        Modifier
                            .widthIn(min = 200.dp, max = (configuration.screenWidthDp - 16).dp)
                            .heightIn(max = (configuration.screenHeightDp - 16).dp)
                            .verticalScroll(rememberScrollState()),
                    ) { list() }
                } }
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val barP = measurables.firstOrNull { it.layoutId == "bar" }?.measure(loose)
            val listP = measurables.first { it.layoutId == "list" }.measure(loose)
            val top = maxOf(regionHere?.top ?: 0, margin)
            val bottom = maxOf(top, minOf(regionHere?.bottom ?: constraints.maxHeight, constraints.maxHeight - margin))
            val at = placeMenu(bubble, top, bottom, barP?.height ?: 0, listP.height, firstLine, gap)
            layout(constraints.maxWidth, constraints.maxHeight) {
                barP?.place(menuX(bubble, barP.width, constraints.maxWidth, alignEnd, ltr, margin), at.barY)
                listP.place(menuX(bubble, listP.width, constraints.maxWidth, alignEnd, ltr, margin), at.listY)
            }
        }
    }
}

/** A raised surface that grows out of the bubble's edge: [originY] 1 grows from its bottom (the bar), 0 from its top (the list). */
@Composable
private fun MenuSurface(grow: Animatable<Float, *>, alignEnd: Boolean, originY: Float, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.graphicsLayer {
            scaleX = grow.value
            scaleY = grow.value
            alpha = ((grow.value - 0.6f) / 0.4f).coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, originY)
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
    ) { content() }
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
