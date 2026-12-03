package org.example.app.ui.chat.emoji

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.example.app.ui.theme.AppTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp")
class EmojiPanelTabsTest {
    @Test fun everyCategoryTabIsDisplayedOnA360dpPhoneWithRecent() = runComposeUiTest {
        setContent {
            AppTheme { EmojiPanel(recent = listOf("😀"), onEmoji = {}, onBackspace = {}, catalog = EmojiData.byCategory, modifier = Modifier.fillMaxWidth().height(300.dp)) }
        }
        for (name in listOf("Recent", "Smileys", "People", "Animals", "Food", "Activities", "Travel", "Objects", "Symbols", "Flags", "Delete")) {
            onNodeWithContentDescription(name).assertIsDisplayed()
        }
    }
}
