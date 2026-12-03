package org.example.app.ui.chat

import androidx.compose.animation.core.TweenSpec
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.example.app.core.calls.CallPhase
import org.example.app.core.chats.ChatRow
import org.example.app.ui.call.statusKey
import org.example.app.ui.chatlist.PreviewKind
import org.example.app.ui.chatlist.badgeRollsUp
import org.example.app.ui.chatlist.buttonVisibleAfter
import org.example.app.ui.media.viewerPose
import org.junit.Test

class AliveLogicTest {
    @Test
    fun aMessageRisesOnlyWhenItIsNewAndTheNewestAndOnlyOnce() {
        val t = ArrivalTracker()
        // Before the chat has any message nothing moves.
        assertFalse(t.arrives("m1", "m1"))
        t.open("m5")
        // The messages the chat opened with never move, and neither does an older page.
        assertFalse(t.arrives("m5", "m5"))
        assertFalse(t.arrives("m2", "m5"))
        // A new newest message does, once.
        assertTrue(t.arrives("m6", "m6"))
        assertFalse(t.arrives("m6", "m6"))
        // After a newer one arrives, scrolling back to m6 does not move it.
        assertTrue(t.arrives("m7", "m7"))
        assertFalse(t.arrives("m6", "m7"))
    }

    @Test
    fun theOpeningStateIsFixedByTheFirstNewestMessage() {
        val t = ArrivalTracker()
        t.open(null)
        t.open("a")
        t.open("b")
        assertFalse(t.arrives("a", "a"))
        assertTrue(t.arrives("b", "b"))
    }

    @Test
    fun theBadgeNumberRollsUpWhenItGrowsAndDownWhenItShrinks() {
        assertTrue(badgeRollsUp(3, 4))
        assertFalse(badgeRollsUp(4, 3))
        assertFalse(badgeRollsUp(2, 2))
    }

    @Test
    fun theComposeButtonHidesOnScrollDownAndReturnsOnScrollUp() {
        // Negative: the list content moves up, the finger scrolls down.
        assertFalse(buttonVisibleAfter(true, -30f))
        assertTrue(buttonVisibleAfter(false, 30f))
        // A small movement changes nothing, either way.
        assertTrue(buttonVisibleAfter(true, -2f))
        assertFalse(buttonVisibleAfter(false, 2f))
        assertFalse(buttonVisibleAfter(false, -50f))
        assertTrue(buttonVisibleAfter(true, 50f))
    }

    @Test
    fun theSecondLineOfARowIsTypingThenDraftThenTheLastMessage() {
        val base = org.example.app.ui.chatlist.ChatRowModel("c", "n", null, null, 0)
        assertEquals(PreviewKind.Last, org.example.app.ui.chatlist.previewKind(base))
        assertEquals(PreviewKind.Draft, org.example.app.ui.chatlist.previewKind(base.copy(draft = "hi")))
        assertEquals(PreviewKind.Typing, org.example.app.ui.chatlist.previewKind(base.copy(draft = "hi", typing = true)))
    }

    @Test
    fun theTypingDotsRiseOneAfterAnotherAndAllComeBackDown() {
        // At the start of the cycle the first dot is rising and the others are still.
        assertTrue(org.example.app.ui.chat.dotLift(0.15f, 0) > 0.99f)
        assertEquals(0f, org.example.app.ui.chat.dotLift(0.15f, 2), 0.001f)
        // Later the second dot is at its top while the first is down again.
        assertTrue(org.example.app.ui.chat.dotLift(0.18f + 0.15f, 1) > 0.99f)
        assertEquals(0f, org.example.app.ui.chat.dotLift(0.9f, 0), 0.001f)
        for (i in 0..2) assertEquals(0f, org.example.app.ui.chat.dotLift(0.99f, i), 0.001f)
    }

    @Test
    fun theTimerIsOneStatusGroupSoTheSecondsDoNotCrossFade() {
        assertEquals(statusKey(CallPhase.Active), statusKey(CallPhase.Reconnecting))
        assertNotEquals(statusKey(CallPhase.Ringing), statusKey(CallPhase.Active))
        assertNotEquals(statusKey(CallPhase.Connecting), statusKey(CallPhase.Ringing))
    }

    @Test
    fun theViewerGrowsFromTheTappedPictureAndEndsFullScreen() {
        val bubble = androidx.compose.ui.geometry.Rect(100f, 400f, 300f, 600f)
        val closed = viewerPose(0f, bubble, 1000f, 2000f)
        assertEquals(0.2f, closed.scale, 0.001f)
        assertEquals(200f - 500f, closed.dx, 0.001f)
        assertEquals(500f - 1000f, closed.dy, 0.001f)
        val open = viewerPose(1f, bubble, 1000f, 2000f)
        assertEquals(1f, open.scale, 0.001f)
        assertEquals(0f, open.dx, 0.001f)
        assertEquals(0f, open.dy, 0.001f)
        // With no known origin it only fades and grows a little.
        assertEquals(0.92f, viewerPose(0f, null, 1000f, 2000f).scale, 0.001f)
    }

    @Test
    fun theFloatingDateIsTheDayOfTheRowAtTheTop() {
        val zone = ZoneId.of("UTC")
        val day = LocalDate.of(2026, 12, 3)
        assertEquals(day, dayOfRow(ChatRow.DateRow(day), zone))
        assertNull(dayOfRow(ChatRow.UnreadMarker, zone))
        assertEquals(day, dayOf(day.atStartOfDay(zone).plusHours(5).toInstant(), zone))
    }

    @Test
    fun theFlashFadesSlowlyAndComesInQuickly() {
        val inSpec = org.example.app.ui.theme.Motion.flashFade<Float>(true)
        assertTrue(inSpec is TweenSpec<*>)
        assertEquals(120, (inSpec as TweenSpec<*>).durationMillis)
        assertEquals(600, (org.example.app.ui.theme.Motion.flashFade<Float>(false) as TweenSpec<*>).durationMillis)
    }
}
