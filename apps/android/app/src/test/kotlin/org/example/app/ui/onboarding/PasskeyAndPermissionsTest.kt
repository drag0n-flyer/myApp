package org.example.app.ui.onboarding

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import kotlin.test.assertEquals
import org.example.app.ui.qr.CameraGate
import org.example.app.ui.qr.CameraPermissionGate
import kotlin.test.assertTrue
import org.example.app.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The camera is asked for when a code is first scanned, reason first. Onboarding itself asks for nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2000dp")
class PasskeyAndPermissionsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun cameraReasonComesBeforeTheCameraPrompt() {
        var asked = 0
        rule.setContent { AppTheme { CameraPermissionGate(CameraGate.Ask, onRequest = { asked++ }, onOpenSettings = {}) { androidx.compose.material3.Text("preview") } } }
        rule.onNodeWithText("So you can scan a QR code. Nothing is recorded.").assertExists()
        rule.onNodeWithText("preview").assertDoesNotExist()
        rule.onNodeWithText("Allow camera").performClick()
        assertEquals(1, asked)
    }

    @Test
    fun grantedCameraShowsThePreview() {
        rule.setContent { AppTheme { CameraPermissionGate(CameraGate.Granted, onRequest = {}, onOpenSettings = {}) { androidx.compose.material3.Text("preview") } } }
        rule.onNodeWithText("preview").assertExists()
    }

    @Test
    fun permanentlyDeniedCameraOffersSettingsNotADeadButton() {
        var asked = 0; var settings = 0
        rule.setContent {
            AppTheme { CameraPermissionGate(CameraGate.OpenSettings, onRequest = { asked++ }, onOpenSettings = { settings++ }) { androidx.compose.material3.Text("preview") } }
        }
        rule.onNodeWithText("Camera access is off. Turn it on in Settings to scan.").assertExists()
        rule.onNodeWithText("Allow camera").assertDoesNotExist()
        rule.onNodeWithText("Open Settings").performClick()
        assertEquals(1, settings); assertEquals(0, asked)
    }
}
