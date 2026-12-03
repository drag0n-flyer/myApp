package org.example.app.ui.settings

import org.example.app.core.chats.Contact
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.example.app.ui.allLabels
import org.example.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2000dp")
class SettingsScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun groupsCoverEveryPageOnce() {
        assertEquals(SettingsPage.entries.toSet(), SettingsPage.groups.flatten().toSet())
        assertEquals(SettingsPage.entries.size, SettingsPage.groups.flatten().size)
    }

    @Test
    fun listsEveryPageAndOpensIt() {
        val opened = mutableListOf<SettingsPage>()
        rule.setContent {
            AppTheme { SettingsScreen(Contact("me", "Me", "me"), "home.example.org", linkedDevices = 2, onOpen = { opened += it }, onOpenProfile = {}) }
        }
        for (title in listOf("Server", "Linked devices", "Privacy", "Storage and data", "Notifications", "Chat folders", "Calls & Audio", "Appearance", "Help", "Open-source licenses")) {
            rule.onNodeWithText(title).assertIsDisplayed()
        }
        rule.onNodeWithText("Privacy").performClick()
        assertEquals(listOf(SettingsPage.Privacy), opened)
    }

    @Test
    fun groupsAndOrderMatchTheIPhone() {
        assertEquals(
            listOf(
                listOf(SettingsPage.Privacy, SettingsPage.LinkedDevices, SettingsPage.Server),
                listOf(SettingsPage.ChatFolders, SettingsPage.Appearance, SettingsPage.Notifications),
                listOf(SettingsPage.DataStorage, SettingsPage.CallsAudio),
                listOf(SettingsPage.Help, SettingsPage.Licenses),
            ),
            SettingsPage.groups,
        )
    }

    @Test
    fun profileCardShowsTheHintAndOpensTheProfile() {
        var profile = 0
        rule.setContent {
            AppTheme { SettingsScreen(Contact("me", "Me", "me"), "home.example.org", linkedDevices = 2, onOpen = {}, onOpenProfile = { profile++ }) }
        }
        rule.onNodeWithText("Tap to edit your profile").assertIsDisplayed()
        rule.onNodeWithText("@me").assertIsDisplayed()
        rule.onNodeWithText("Account").assertDoesNotExist()
        rule.onNodeWithText("Tap to edit your profile").performClick()
        assertEquals(1, profile)
    }

    @Test
    fun trailingValuesShowForDevicesServerAndData() {
        rule.setContent {
            AppTheme { SettingsScreen(Contact("me", "Me", "me"), "home.example.org", linkedDevices = 2, onOpen = {}, onOpenProfile = {}, dataLabel = "Data saver") }
        }
        rule.onNodeWithText("2").assertIsDisplayed()
        rule.onNodeWithText("home.example.org").assertIsDisplayed()
        rule.onNodeWithText("Data saver").assertIsDisplayed()
    }
}
