package org.example.app.ui.chatlist

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

/**
 * Whether a button stays after the list moved by [delta] pixels (negative: the content moves up, the finger scrolls down the
 * list). Scrolling down hides it, scrolling up brings it back, and a movement under [threshold] changes nothing.
 */
internal fun buttonVisibleAfter(visible: Boolean, delta: Float, threshold: Float = 6f): Boolean = when {
    delta < -threshold -> false
    delta > threshold -> true
    else -> visible
}

/** The visibility of a button that hides while the list scrolls down, and the connection to put on the list. */
internal class HideOnScroll {
    val visible = mutableStateOf(true)
    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            visible.value = buttonVisibleAfter(visible.value, consumed.y)
            return Offset.Zero
        }
    }
}

@Composable
internal fun rememberHideOnScroll(): HideOnScroll = remember { HideOnScroll() }
