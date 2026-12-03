package org.example.app.ui.settings

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertEquals
import org.example.app.core.settings.UserSettings
import org.example.app.ui.theme.AppTheme
import org.example.app.ui.theme.Appearance
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2000dp")
class AppearanceHelpScreensTest {
    @get:Rule val rule = createComposeRule()
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("appearance-test", Context.MODE_PRIVATE)

    @Test
    fun themeChoiceMapsToDark() {
        assertEquals(listOf(true, false), listOf(Appearance.System.isDark(true), Appearance.System.isDark(false)))
        assertEquals(listOf(false, false), listOf(Appearance.Light.isDark(true), Appearance.Light.isDark(false)))
        assertEquals(listOf(true, true), listOf(Appearance.Dark.isDark(true), Appearance.Dark.isDark(false)))
        assertEquals(Appearance.System, Appearance.fromName(null))
        assertEquals(Appearance.System, Appearance.fromName("Sepia"))
    }

    @Test
    fun appearanceIsStoredAndSurvivesRestartAndReset() {
        prefs.edit().clear().commit()
        val store = SettingsStore(prefs)
        assertEquals(Appearance.System, store.appearance.value)
        store.setAppearance(Appearance.Dark)
        assertEquals(Appearance.Dark, store.appearance.value)
        assertEquals(Appearance.Dark, SettingsStore(prefs).appearance.value)
        assertEquals(Appearance.Dark, SettingsStore.storedAppearance(prefs))
        store.reset(UserSettings())
        assertEquals(Appearance.Dark, store.appearance.value)
    }

    @Test
    fun appearancePageChoosesAtOnce() {
        val store = SettingsStore()
        rule.setContent { AppTheme { AppearanceScreen(store, onBack = {}) } }
        rule.onNodeWithText("System").assertIsSelected()
        rule.onNodeWithText("Light").assertIsDisplayed()
        rule.onNodeWithText("Dark").performClick()
        rule.waitForIdle()
        assertEquals(Appearance.Dark, store.appearance.value)
        rule.onNodeWithText("Dark").assertIsSelected()
    }

    @Test
    fun helpPageShowsTheAnswersVersionAndServer() {
        rule.setContent { AppTheme { HelpScreen("1.2.3", "home.example.org", onBack = {}) } }
        for (text in listOf("Calls use too much data?", "Lost your phone?", "1.2.3", "home.example.org")) rule.onNodeWithText(text).assertIsDisplayed()
    }
}
