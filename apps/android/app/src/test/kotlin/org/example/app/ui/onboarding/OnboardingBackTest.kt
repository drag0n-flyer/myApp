package org.example.app.ui.onboarding

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.example.app.core.account.OnboardingStep
import org.example.app.core.account.SampleAccountService
import org.example.app.ui.theme.AppTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** System back (and predictive back) does exactly what the Back arrow does, on every onboarding screen. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h2000dp")
class OnboardingBackTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }
    @After fun tearDown() = Dispatchers.resetMain()

    private fun systemBack() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    @Test
    fun systemBackWalksTheSignUpOneStepAtATime() {
        val vm = OnboardingViewModel(SampleAccountService(), saved = SavedStateHandle(), debounceMs = 0)
        rule.setContent { AppTheme { OnboardingHost(vm, onFinished = {}) } }
        vm.getStarted(); vm.submitInvite(SampleAccountService.SAMPLE_INVITE_CODE)
        vm.nameChanged("Asha"); vm.submitName(); vm.emailChanged("asha@example.com"); vm.submitEmail()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        rule.waitForIdle()
        val seen = mutableListOf<OnboardingStep>()
        repeat(4) { systemBack(); seen += vm.state.value.step }
        assertEquals(listOf(OnboardingStep.Email, OnboardingStep.Name, OnboardingStep.Invite, OnboardingStep.Welcome), seen)
    }

    @Test
    fun systemBackInTheSecondSignInUndoesTheCodeThenTheEmailThenLeaves() {
        val inner = SampleAccountService()
        // Linking waits for the other phone, so the link screen stays up.
        val waiting = object : org.example.app.core.account.AccountService by inner {
            override suspend fun waitForLinkApproval(): org.example.app.core.account.LinkedResult = kotlinx.coroutines.awaitCancellation()
        }
        val vm = OnboardingViewModel(waiting, saved = SavedStateHandle(), debounceMs = 0)
        rule.setContent { AppTheme { OnboardingHost(vm, onFinished = {}) } }
        vm.alreadyHaveAccount(); vm.noOldDevice(); vm.useEmailCode(); vm.sendRecoveryCode("a@example.com")
        rule.waitForIdle()
        assertTrue(vm.state.value.recoveryCodeSent)
        systemBack()
        assertTrue(!vm.state.value.recoveryCodeSent && vm.state.value.emailEntry)
        systemBack()
        assertTrue(!vm.state.value.emailEntry)
        assertEquals(OnboardingStep.LostDevice, vm.state.value.step)
        systemBack()
        assertEquals(OnboardingStep.LinkDevice, vm.state.value.step)
    }
}
