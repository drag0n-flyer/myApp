package org.example.app.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import org.example.app.ui.chatlist.UnreadBadge
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h700dp")
class MotionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun threeTimingsAndOneSpring() {
        assertEquals(120, (Motion.quick<Float>() as TweenSpec).durationMillis)
        assertEquals(200, (Motion.standard<Float>() as TweenSpec).durationMillis)
        assertEquals(120, (Motion.exit<Float>() as TweenSpec).durationMillis)
        val pop = Motion.pop<Float>() as SpringSpec
        assertEquals(0.7f, pop.dampingRatio)
        assertEquals(400f, pop.stiffness)
    }

    @Test
    fun exitsAreNotSlowerThanEntrances() {
        assertTrue(Motion.EXIT_MS <= Motion.STANDARD_MS)
    }

    @Test
    fun reducedMotionTurnsEveryMovementIntoACut() {
        assertIs<SnapSpec<Float>>(Motion.quick<Float>(reduce = true))
        assertIs<SnapSpec<Float>>(Motion.standard<Float>(reduce = true))
        assertIs<SnapSpec<Float>>(Motion.exit<Float>(reduce = true))
        assertIs<SnapSpec<Float>>(Motion.pop<Float>(reduce = true))
    }

    @Test
    fun theSystemSettingMeansZeroAnimatorScale() {
        assertTrue(reduceMotionFor(0f))
        assertFalse(reduceMotionFor(1f))
        assertFalse(reduceMotionFor(0.5f))
    }

    @Test
    fun withMotionReducedANewBadgeNumberReplacesTheOldOne() {
        var count by mutableIntStateOf(3)
        rule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) { Box { UnreadBadge(count, muted = false) } }
        }
        rule.onNodeWithContentDescription("3 unread").assertExists()
        rule.runOnUiThread { count = 12 }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("12 unread").assertExists()
        rule.onNodeWithContentDescription("3 unread").assertDoesNotExist()
    }
}
