package org.example.app

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The emoji panel in the composer on sample data, on a real (emulated) device. */
@RunWith(AndroidJUnit4::class)
class EmojiPanelTest {
    @get:Rule val rule = createEmptyComposeRule()
    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun launch() {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SAMPLE_DATA, true)
        scenario = ActivityScenario.launch(intent)
        rule.onNodeWithText("Riya").performClick()
    }

    @After
    fun close() = scenario.close()

    @Test
    fun anEmojiFromThePanelLandsInTheFieldAndIsSent() {
        rule.onNodeWithContentDescription("Emoji").performClick()
        rule.onNodeWithContentDescription("Keyboard").assertIsDisplayed()
        rule.waitUntil(5_000) { rule.onAllNodes(hasContentDescription("Smileys")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Smileys").assertIsDisplayed()
        rule.onNodeWithText("😂").performClick()
        rule.onNode(hasSetTextAction()).assertTextContains("😂")
        rule.onNodeWithContentDescription("Send").performClick()
        // Sent: the field is empty again, and the emoji shows twice (the sent message and the panel's own cell).
        rule.waitUntil(5_000) {
            rule.onAllNodes(hasSetTextAction() and hasText("😂")).fetchSemanticsNodes().isEmpty() &&
                rule.onAllNodes(hasText("😂")).fetchSemanticsNodes().size >= 2
        }
        rule.onNodeWithContentDescription("Recent").assertIsDisplayed()
    }
}
