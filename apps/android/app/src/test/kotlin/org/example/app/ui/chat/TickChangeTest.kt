package org.example.app.ui.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.example.app.core.chats.DeliveryStatus
import org.example.app.ui.theme.AppTheme
import org.example.app.ui.theme.LocalReduceMotion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The tick under a message follows the delivery state, with or without motion, and ends on the newest state. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h700dp")
class TickChangeTest {
    @get:Rule val rule = createComposeRule()

    private fun parts(status: DeliveryStatus) = MetaParts(null, false, "10:42", status, status.name.lowercase(), "timer")

    private fun walk(reduce: Boolean) {
        var status by mutableStateOf(DeliveryStatus.Sending)
        rule.setContent {
            AppTheme { CompositionLocalProvider(LocalReduceMotion provides reduce) { BubbleMeta(parts(status)) } }
        }
        rule.onNodeWithContentDescription("sending").assertExists()
        for (next in listOf(DeliveryStatus.Sent, DeliveryStatus.Delivered, DeliveryStatus.Read)) {
            rule.runOnUiThread { status = next }
            rule.waitForIdle()
            rule.onNodeWithContentDescription(next.name.lowercase()).assertExists()
        }
        rule.onNodeWithContentDescription("sending").assertDoesNotExist()
        rule.onNodeWithContentDescription("delivered").assertDoesNotExist()
    }

    @Test fun ticksChangeWithMotion() = walk(reduce = false)

    @Test fun ticksChangeWithMotionReduced() = walk(reduce = true)
}
