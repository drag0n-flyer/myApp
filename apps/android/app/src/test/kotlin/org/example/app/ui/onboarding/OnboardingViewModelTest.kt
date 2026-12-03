package org.example.app.ui.onboarding

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import org.example.app.core.account.AccountError
import org.example.app.core.account.AccountService
import org.example.app.core.account.LinkApproval
import org.example.app.core.account.Latinizer
import org.example.app.core.account.LinkCode
import org.example.app.core.account.LinkRequest
import org.example.app.core.account.LinkedResult
import org.example.app.core.account.OnboardingStep
import org.example.app.core.account.SampleAccountService
import org.example.app.core.account.UsernameCheck
import org.junit.After
import org.junit.Before

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private fun vm(service: AccountService = SampleAccountService(), latinizer: Latinizer = Latinizer.None) =
        OnboardingViewModel(service, latinizer = latinizer, debounceMs = 0)

    /** The sample default server needs an invite: Get started lands on Invite, the code on Name. */
    private fun OnboardingViewModel.toName() { getStarted(); submitInvite(SampleAccountService.SAMPLE_INVITE_CODE) }

    private fun OnboardingViewModel.fillSignUp(name: String = "Asha", username: String = "asha", email: String = "asha@example.com") {
        nameChanged(name); usernameChanged(username); submitName(); emailChanged(email); submitEmail()
    }

    /** A server that needs no invite. */
    private class Open(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        val connected = mutableListOf<String>()
        override suspend fun connect(host: String) = inner.connect(host).also { connected += host }.copy(requiresInvite = false)
    }

    /** No network: every server lookup fails. */
    private class Offline(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        override suspend fun connect(host: String): org.example.app.core.settings.ServerPolicy = throw AccountError.Network
    }
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun signUpWalksEveryStepAndSignsIn() {
        val service = SampleAccountService()
        val vm = vm(service)
        vm.getStarted()
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
        vm.submitInvite(SampleAccountService.SAMPLE_INVITE_CODE)
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        vm.nameChanged("Asha")
        assertEquals("asha", vm.state.value.draft.username)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
        vm.submitName()
        assertEquals(OnboardingStep.Email, vm.state.value.step)
        vm.emailChanged("asha@example.com")
        vm.submitEmail()
        assertEquals(OnboardingStep.VerifyEmail, vm.state.value.step)
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        assertEquals(OnboardingStep.CreatePasskey, vm.state.value.step)
        vm.createPasskey()
        assertEquals(OnboardingStep.Done, vm.state.value.step)
        assertTrue(service.isSignedIn)
    }

    @Test
    fun serverWithoutInvitesGoesStraightFromGetStartedToName() {
        val vm = vm(Open())
        vm.getStarted()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        assertEquals(null, vm.state.value.inviteServer)
    }

    @Test
    fun offlineAtGetStartedStaysOnWelcomeWithTheError() {
        val vm = vm(Offline())
        vm.getStarted()
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        assertEquals(AccountError.Network, vm.state.value.error)
        assertTrue(!vm.state.value.busy)
    }

    @Test
    fun otherServerThatNeedsAnInviteShowsItsChipThenTakesACode() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer()
        assertEquals(OnboardingStep.OtherServer, vm.state.value.step)
        assertTrue(vm.submitOtherServer("Chat.Example.Net"))
        assertEquals(listOf("chat.example.net"), service.connected)
        assertEquals(OnboardingStep.OtherServer, vm.state.value.step)
        assertEquals("chat.example.net", vm.state.value.inviteServer)
        vm.submitOtherServer(SampleAccountService.SAMPLE_INVITE_CODE)
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun otherServerWithoutInvitesGoesToName() {
        val service = Open()
        val vm = vm(service)
        vm.otherServer()
        vm.submitOtherServer("chat.example.net")
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        assertEquals(null, vm.state.value.inviteServer)
    }

    @Test
    fun aBareWordOnOtherServerIsAnAddressNotACode() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer()
        vm.submitOtherServer("myserver")
        assertEquals(listOf("myserver"), service.connected)
    }

    @Test
    fun removingTheServerChipGoesBackToTheDefaultServer() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer(); vm.submitOtherServer("chat.example.net")
        vm.clearInviteServer()
        assertEquals(null, vm.state.value.inviteServer)
        assertEquals(service.inner.defaultServer.host, service.connected.last())
    }

    @Test
    fun wrongInviteCodeStaysOnTheStepWithAnError() {
        val vm = vm()
        vm.getStarted()
        vm.submitInvite("ZZZZZ-ZZZZ2")
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
        assertEquals(AccountError.InviteInvalid, vm.state.value.error)
    }

    @Test
    fun somethingLinkLikeThatIsNotAnInviteLinkIsFlagged() {
        val vm = vm()
        vm.getStarted()
        vm.submitInvite("https://example.org/other/ABCDE-FGH23")
        assertTrue(vm.state.value.notInviteLink)
        vm.clearError()
        assertTrue(!vm.state.value.notInviteLink)
    }

    @Test
    fun wrongEmailCodeKeepsTheStep() {
        val vm = vm()
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail("000000")
        assertEquals(OnboardingStep.VerifyEmail, vm.state.value.step)
        assertEquals(AccountError.CodeInvalid, vm.state.value.error)
    }

    @Test
    fun invitePastedAsAppLinkSkipsTheInviteStep() {
        val vm = vm()
        assertTrue(vm.submitInvite("https://home.example.org/invite/ABCDE-FGH23"))
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        vm.getStarted()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun invitePastedOnTheInviteStepGoesToName() {
        val vm = vm()
        vm.getStarted()
        assertTrue(vm.submitInvite("https://home.example.org/invite/ABCDE-FGH23"))
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun usernameIsSuggestedFromTheNameAndFollowsIt() {
        val vm = vm(latinizer = Latinizer { it.replace("é", "e") })
        vm.toName()
        vm.nameChanged("Zoé Rao")
        assertEquals("zoerao", vm.state.value.draft.username)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
        vm.nameChanged("Zoé")
        assertEquals("zoe", vm.state.value.draft.username)
    }

    @Test
    fun aTakenSuggestionGetsTwoDigitsAndIsCheckedAgain() {
        val vm = vm()
        vm.toName()
        vm.nameChanged("Riya") // "riya" is taken in the sample
        val u = vm.state.value.draft.username
        assertTrue(Regex("riya[0-9]{2}").matches(u), u)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
    }

    @Test
    fun noSuggestionLeavesTheUsernameEmptyAndContinueOff() {
        val vm = vm()
        vm.toName()
        vm.nameChanged("12")
        assertEquals("", vm.state.value.draft.username)
        vm.submitName()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun typingTheUsernameStopsTheNameFromRewritingIt() {
        val vm = vm()
        vm.toName()
        vm.nameChanged("Asha")
        vm.usernameChanged("Asha_R")
        assertEquals("asha_r", vm.state.value.draft.username)
        vm.nameChanged("Asha Rao")
        assertEquals("asha_r", vm.state.value.draft.username)
    }

    @Test
    fun invalidUsernameIsFlaggedAtOnceWithoutAskingTheServer() {
        val vm = vm()
        vm.toName()
        vm.usernameChanged("a!")
        assertEquals(UsernameCheck.Invalid, vm.state.value.usernameCheck)
        vm.nameChanged("Asha")
        vm.submitName()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun usernameTakenAtSignUpReturnsToNameWithTheErrorAndTheUsernameOpen() {
        val inner = SampleAccountService()
        val racing = object : AccountService by inner {
            override suspend fun startSignUp(displayName: String, username: String, email: String) { throw AccountError.UsernameTaken }
        }
        val vm = vm(racing)
        vm.toName(); vm.fillSignUp()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        assertEquals(AccountError.UsernameTaken, vm.state.value.error)
        assertTrue(vm.state.value.draft.usernameEdited)
        assertEquals(UsernameCheck.Taken, vm.state.value.usernameCheck)
        assertEquals("asha", vm.state.value.draft.username)
        assertTrue(vm.state.value.backward)
    }

    @Test
    fun signUpSendsTheTypedName() {
        val service = SampleAccountService()
        val vm = vm(service)
        vm.toName(); vm.fillSignUp(name = "  Asha Rao ")
        assertEquals("Asha Rao", service.displayName)
    }

    @Test
    fun emailCodeInsteadFinishesWithoutAPasskey() {
        val service = SampleAccountService()
        val vm = vm(service)
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        vm.useEmailCodeInstead()
        assertTrue(service.isSignedIn)
        assertEquals(false, service.passkeyRegistered)
        assertEquals(OnboardingStep.Done, vm.state.value.step)
    }

    @Test
    fun theBarCountsTheStepsAndBackSlidesTheOtherWay() {
        val vm = vm()
        assertNull(vm.state.value.progress)
        vm.getStarted()
        assertEquals(1, vm.state.value.progress?.index)
        assertEquals(5, vm.state.value.progress?.total)
        assertTrue(!vm.state.value.backward)
        vm.back()
        assertTrue(vm.state.value.backward)
        assertNull(vm.state.value.progress)
    }

    @Test
    fun badServerAddressesNeverReachTheService() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer()
        for (bad in listOf("http://home.example.org", "user@home.example.org", "home.example.org/x", "a b", "x".repeat(300))) {
            vm.submitOtherServer(bad)
            assertEquals(OnboardingStep.OtherServer, vm.state.value.step, bad)
            assertTrue(vm.state.value.error != null || vm.state.value.notInviteLink, bad)
        }
        assertTrue(service.connected.isEmpty())
        vm.submitOtherServer(" HTTPS://Home.Example.org:8443 ")
        assertEquals(listOf("home.example.org:8443"), service.connected)
    }

    @Test
    fun loopbackHttpKeepsItsSchemeWhenConnecting() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer()
        vm.submitOtherServer("http://localhost:8080")
        assertEquals(listOf("http://localhost:8080"), service.connected)
    }

    @Test
    fun inviteLinkKeepsItsPortAndHostIsChecked() {
        val service = Recording()
        val vm = vm(service)
        assertTrue(vm.submitInvite("https://home.example.org:8443/invite/ABCDE-FGH23"))
        assertEquals(listOf("home.example.org:8443"), service.connected)
        assertTrue(!vm.submitInvite("https://home.example.org/invite/ABCDE-FGH23" + "x".repeat(2100)))
    }

    @Test
    fun lostDeviceBackUndoesTheCodeThenTheEmailFieldThenLeaves() {
        val vm = vm()
        vm.alreadyHaveAccount(); vm.noOldDevice()
        vm.useEmailCode()
        vm.sendRecoveryCode("a@example.com")
        assertTrue(vm.state.value.recoveryCodeSent)
        vm.back()
        assertEquals(OnboardingStep.LostDevice, vm.state.value.step)
        assertTrue(!vm.state.value.recoveryCodeSent && vm.state.value.emailEntry)
        vm.back()
        assertEquals(OnboardingStep.LostDevice, vm.state.value.step)
        assertTrue(!vm.state.value.emailEntry)
        vm.back()
        assertEquals(OnboardingStep.LinkDevice, vm.state.value.step)
    }

    @Test
    fun signupExpiredReturnsToEmailWithFieldsKept() {
        val vm = vm(Expiring())
        vm.toName(); vm.fillSignUp(name = "Asha Rao")
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        vm.createPasskey()
        assertEquals(AccountError.SignupExpired, vm.state.value.error)
        assertEquals(OnboardingStep.CreatePasskey, vm.state.value.step)
        vm.startAgain()
        assertEquals(OnboardingStep.Email, vm.state.value.step)
        assertNull(vm.state.value.error)
        assertEquals(Triple("Asha Rao", "asha", "asha@example.com"), vm.state.value.draft.let { Triple(it.name, it.username, it.email) })
    }

    @Test
    fun withoutPasskeySupportVerifyEmailFinishesAndEndsTheSignUp() {
        val service = NoPasskeys()
        val vm = vm(service)
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        assertEquals(OnboardingStep.Done, vm.state.value.step)
        assertTrue(service.isSignedIn)
        assertEquals(false, service.inner.passkeyRegistered)
    }

    @Test
    fun withPasskeySupportVerifyEmailStillShowsThePasskeyStep() {
        val vm = vm()
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        assertEquals(OnboardingStep.CreatePasskey, vm.state.value.step)
    }

    @Test
    fun aSuggestionNeverOverwritesWhatThePersonTypedWhileItWasBeingChecked() {
        val inner = SampleAccountService()
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val slow = object : AccountService by inner {
            override suspend fun checkUsername(name: String): UsernameCheck {
                if (name == "asha") { gate.await(); return UsernameCheck.Taken }
                return inner.checkUsername(name)
            }
        }
        val vm = vm(slow)
        vm.toName()
        vm.nameChanged("Asha")          // suggestion "asha" is being checked
        vm.usernameChanged("asha_r")    // the person types their own
        gate.complete(Unit)             // the suggestion's answer arrives late (taken, which would trigger a retry)
        assertEquals("asha_r", vm.state.value.draft.username)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
    }

    @Test
    fun aLateAnswerForAnEarlierUsernameEditIsIgnored() {
        val inner = SampleAccountService()
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        val slow = object : AccountService by inner {
            // Not cancellable: the stale answer really arrives, after the newer edit.
            override suspend fun checkUsername(name: String): UsernameCheck {
                when (name) {
                    "ashar" -> kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { first.await() }.let { return UsernameCheck.Available }
                    "asharr" -> kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { second.await() }.let { return UsernameCheck.Taken }
                }
                return inner.checkUsername(name)
            }
        }
        val vm = vm(slow)
        vm.toName()
        vm.nameChanged("Asha")
        vm.usernameChanged("ashar")
        vm.usernameChanged("asharr")
        first.complete(Unit)   // the answer for "ashar" arrives while "asharr" is still being checked
        assertEquals("asharr", vm.state.value.draft.username)
        assertEquals(null, vm.state.value.usernameCheck)
        vm.submitName()
        assertEquals(OnboardingStep.Name, vm.state.value.step)   // Continue stays disabled
        second.complete(Unit)
        assertEquals(UsernameCheck.Taken, vm.state.value.usernameCheck)
    }

    @Test
    fun continueIsDisabledRightAfterANameEditWhileTheCheckIsPending() {
        val inner = SampleAccountService()
        val gate = CompletableDeferred<Unit>()
        val slow = object : AccountService by inner {
            override suspend fun checkUsername(name: String): UsernameCheck { gate.await(); return UsernameCheck.Available }
        }
        val vm = vm(slow)
        vm.toName()
        vm.nameChanged("Asha")
        assertEquals(null, vm.state.value.usernameCheck)
        vm.submitName()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        gate.complete(Unit)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
        vm.submitName()
        assertEquals(OnboardingStep.Email, vm.state.value.step)
    }

    /** Tracks which server the phone is connected to, as a real service does. */
    private class Hosts(val needsInvite: Boolean = true, val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        val connected = mutableListOf<String>()
        private var current: org.example.app.core.settings.ServerPolicy? = null
        var gate: CompletableDeferred<Unit>? = null
        /** While true the default server cannot be reached. */
        var offline = false
        /** Holds every connect to the default server until released. */
        var slowDefault: CompletableDeferred<Unit>? = null
        override val currentServer get() = current
        override suspend fun connect(host: String): org.example.app.core.settings.ServerPolicy {
            connected += host
            if (offline && host == inner.defaultServer.host) throw AccountError.Network
            if (host == inner.defaultServer.host) slowDefault?.await()
            val bare = host.removePrefix("http://")
            val policy = if (bare == inner.defaultServer.host) inner.defaultServer else inner.defaultServer.copy(host = bare, requiresInvite = needsInvite)
            current = policy
            return policy
        }
        override suspend fun checkUsername(name: String): UsernameCheck {
            if (current?.host != inner.defaultServer.host) gate?.await()
            return inner.checkUsername(name)
        }
        override suspend fun redeemInvite(code: String) = true
    }

    @Test
    fun backToWelcomeForgetsWhatWasTypedAndTheServer() {
        val service = Hosts(needsInvite = false)
        val vm = vm(service)
        vm.otherServer(); vm.submitOtherServer("chat.example.net")
        vm.nameChanged("Asha"); vm.emailChanged("a@example.com")
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        vm.back(); vm.back()
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        assertEquals(org.example.app.ui.onboarding.SignUpDraft(), vm.state.value.draft)
        assertEquals(null, vm.state.value.usernameCheck)
        // Get started connects to the default server itself.
        vm.getStarted()
        assertEquals(service.inner.defaultServer.host, service.currentServer?.host)
    }

    @Test
    fun aSlowDefaultConnectNeverUndoesALaterOtherServer() {
        val service = Hosts(needsInvite = false)
        val release = CompletableDeferred<Unit>()
        service.slowDefault = release
        val vm = vm(service)
        vm.otherServer(); vm.submitOtherServer("first.example.net")
        vm.back(); vm.back()                       // Welcome: nothing is left running in the background
        vm.otherServer(); vm.submitOtherServer("second.example.net")
        release.complete(Unit)                     // a slow default connect, if one were pending, would finish now
        assertEquals("second.example.net", service.currentServer?.host)
        assertEquals(OnboardingStep.Name, vm.state.value.step)
    }

    @Test
    fun iHaveAnAccountAfterAnAbandonedOtherServerLinksOnTheDefaultServer() {
        val service = Hosts(needsInvite = false)
        val vm = vm(service)
        vm.otherServer(); vm.submitOtherServer("chat.example.net")
        service.offline = true
        vm.back(); vm.back()
        // Back at Welcome nothing reconnects: the phone is still on the other server.
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        assertEquals("chat.example.net", service.currentServer?.host)
        service.offline = false
        vm.alreadyHaveAccount()
        assertEquals(service.inner.defaultServer.host, service.currentServer?.host)
        assertEquals(OnboardingStep.LinkDevice, vm.state.value.step)
        assertTrue(!vm.state.value.customServer)
    }

    @Test
    fun anAvailableAnswerFromOneServerNeverEnablesContinueOnAnother() {
        val service = Hosts(needsInvite = false)
        val vm = vm(service)
        vm.toName()                          // default server
        vm.nameChanged("Asha")
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
        vm.back()                            // Invite
        service.gate = CompletableDeferred()
        vm.submitInvite("chat.example.net")  // another server, its check waits
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        assertEquals(null, vm.state.value.usernameCheck)
        vm.submitName()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        service.gate!!.complete(Unit)
        assertEquals(UsernameCheck.Available, vm.state.value.usernameCheck)
    }

    @Test
    fun backToInviteShowsTheChipOfTheServerThePhoneIsConnectedTo() {
        val service = Hosts()
        val vm = vm(service)
        vm.getStarted()
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
        vm.submitInvite("https://chat.example.net/invite/ABCDE-FGH23")
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        vm.back()
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
        assertEquals("chat.example.net", vm.state.value.inviteServer)
        // Removing the chip goes back to the default server.
        vm.clearInviteServer()
        assertEquals(null, vm.state.value.inviteServer)
        assertEquals(service.inner.defaultServer.host, service.currentServer?.host)
    }

    @Test
    fun backToInviteOnTheDefaultServerShowsNoChip() {
        val vm = vm(Hosts())
        vm.toName()
        vm.back()
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
        assertEquals(null, vm.state.value.inviteServer)
    }

    @Test
    fun theCodeIsSentOnlyOnceWhenTwoEventsComeInOneFrame() {
        val inner = SampleAccountService()
        var sent = 0
        val gate = CompletableDeferred<Unit>()
        val slow = object : AccountService by inner {
            override suspend fun verifyEmail(code: String) { sent++; gate.await(); inner.verifyEmail(code) }
        }
        val vm = vm(slow)
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        assertEquals(1, sent)
        gate.complete(Unit)
    }

    @Test
    fun twoWrongCodesInARowAreTwoFailures() {
        val vm = vm()
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail("000000")
        val first = vm.state.value.failures
        vm.verifyEmail("000000")
        assertEquals(first + 1, vm.state.value.failures)
        assertEquals(AccountError.CodeInvalid, vm.state.value.error)
    }

    @Test
    fun returningToWelcomeGivesBackTheDefaultServersOwnPolicy() {
        val service = Recording()
        val vm = vm(service)
        vm.otherServer(); vm.submitOtherServer("chat.example.net")
        assertEquals("chat.example.net", vm.state.value.inviteServer)
        vm.back()
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        assertEquals(null, vm.state.value.inviteServer)
        vm.getStarted()
        assertEquals(service.inner.defaultServer.host, service.connected.last())
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
    }

    @Test
    fun anAbandonedInviteLinkIsForgottenOnBackToWelcome() {
        val vm = vm()   // the default server needs an invite
        vm.submitInvite("https://home.example.org/invite/ABCDE-FGH23")
        vm.getStarted()
        assertEquals(OnboardingStep.Name, vm.state.value.step)
        vm.back()
        assertEquals(OnboardingStep.Welcome, vm.state.value.step)
        vm.getStarted()
        assertEquals(OnboardingStep.Invite, vm.state.value.step)
    }

    @Test
    fun backFromThePasskeyStepGoesToEmailWithTheAddressKept() {
        val vm = vm()
        vm.toName(); vm.fillSignUp()
        vm.verifyEmail(SampleAccountService.SAMPLE_EMAIL_CODE)
        assertEquals(OnboardingStep.CreatePasskey, vm.state.value.step)
        vm.back()
        assertEquals(OnboardingStep.Email, vm.state.value.step)
        assertEquals("asha@example.com", vm.state.value.draft.email)
    }

    @Test
    fun linkingFinishesWhenTheOtherDeviceApproves() {
        val service = SampleAccountService()
        val vm = vm(service)
        vm.alreadyHaveAccount()
        vm.startLinking()
        assertEquals(OnboardingStep.Done, vm.state.value.step)
        assertTrue(service.isSignedIn)
        assertEquals(SampleAccountService.SAMPLE_LINK_TEXT, vm.state.value.linkCode?.qrText)
    }

    /** A sample service that records what the view model asked of it. */
    private class Recording(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        val connected = mutableListOf<String>()
        var codes = 0
        val approval = CompletableDeferred<Unit>()
        override suspend fun connect(host: String) = inner.connect(host).also { connected += host }
        override suspend fun makeLinkCode(): LinkCode { codes++; return LinkCode("https://home.example.org/link/c$codes#k", Instant.now().plusSeconds(300)) }
        override suspend fun waitForLinkApproval(): LinkedResult { approval.await(); return inner.waitForLinkApproval() }
    }

    @Test
    fun changeLinkServerIsValidatedToo() {
        val service = Recording()
        val vm = vm(service)
        vm.alreadyHaveAccount()
        vm.changeLinkServer("http://evil.example.net")
        assertEquals(AccountError.InvalidServerAddress, vm.state.value.error)
        assertTrue(service.connected.isEmpty())
    }

    @Test
    fun linkCodeSurvivesRecreationAndIsNotRemade() {
        val saved = SavedStateHandle()
        val service = Recording()
        val vm = OnboardingViewModel(service, saved = saved)
        vm.alreadyHaveAccount()
        vm.ensureLinking()
        vm.ensureLinking()
        assertEquals(1, service.codes)
        val shown = vm.state.value.linkCode
        assertNotNull(shown)
        // A recreated view model restores the same code and waits on it instead of making another.
        val again = OnboardingViewModel(service, saved = saved)
        assertEquals(shown.qrText, again.state.value.linkCode?.qrText)
        assertEquals(shown.expiresAt.epochSecond, again.state.value.linkCode?.expiresAt?.epochSecond)
        again.alreadyHaveAccount()
        again.ensureLinking()
        assertEquals(1, service.codes)
        // "Show new code" still makes a new one.
        again.startLinking()
        assertEquals(2, service.codes)
    }

    private fun approvalVm(service: AccountService = SampleAccountService(), now: () -> Long = { 0L }) = LinkApprovalViewModel(service, now)

    /** Approving side: the service owns the biometric check, so the view model just calls it. */
    private class Approving(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        var fail: AccountError? = null
        var snapshotSent = true
        var calls = 0
        override suspend fun approveLink(request: LinkRequest): LinkApproval {
            calls++
            fail?.let { throw it }
            inner.approveLink(request)
            return LinkApproval(snapshotSent)
        }
    }

    private fun scannedVm(service: Approving): LinkApprovalViewModel {
        val vm = approvalVm(service)
        vm.scanned("https://home.example.org/link/x#y")
        assertNotNull(vm.state.value.request)
        return vm
    }

    @Test
    fun approvingCallsTheServiceOnceWithNoPromptOfItsOwn() {
        val service = Approving()
        val vm = scannedVm(service)
        vm.approve()
        assertEquals(1, service.calls)
        assertTrue(vm.state.value.approved)
        assertTrue(!vm.state.value.busy)
        assertTrue(!vm.state.value.snapshotNotSent)
    }

    @Test
    fun aCancelledCheckInTheServiceShowsNoError() {
        val service = Approving().also { it.fail = AccountError.Cancelled }
        val vm = scannedVm(service)
        vm.approve()
        assertNull(vm.state.value.error)
        assertTrue(!vm.state.value.approved && !vm.state.value.busy)
    }

    @Test
    fun noBiometricsShowsTheUnavailableMessage() {
        val service = Approving().also { it.fail = AccountError.BiometricsUnavailable }
        val vm = scannedVm(service)
        vm.approve()
        assertEquals(AccountError.BiometricsUnavailable, vm.state.value.error)
        assertTrue(!vm.state.value.approved && !vm.state.value.busy)
    }

    @Test
    fun theApproverIsToldWhenTheSnapshotWasTooLargeToSend() {
        val service = Approving().also { it.snapshotSent = false }
        val vm = scannedVm(service)
        vm.approve()
        assertTrue(vm.state.value.approved)
        assertTrue(vm.state.value.snapshotNotSent)
    }

    @Test
    fun theNewDeviceIsToldWhenContactsWereNotCopied() {
        val service = object : AccountService by SampleAccountService() {
            override suspend fun waitForLinkApproval() = LinkedResult(contactsCopied = false)
        }
        val vm = vm(service)
        vm.alreadyHaveAccount()
        vm.startLinking()
        assertTrue(vm.state.value.contactsNotCopied)
    }

    @Test
    fun contactsCopiedShowsNoNotice() {
        val vm = vm()
        vm.alreadyHaveAccount()
        vm.startLinking()
        assertTrue(!vm.state.value.contactsNotCopied)
    }

    @Test
    fun scanningACodeForAnotherServerIsRefused() {
        val vm = approvalVm()
        vm.scanned("https://other.example.net/link/x#y")
        assertEquals(AccountError.WrongServer, vm.state.value.error)
    }

    @Test
    fun aRejectedCodeCanBeFollowedByTheRightOne() {
        var now = 0L
        val vm = approvalVm(now = { now })
        vm.scanned("https://other.example.net/link/x#y")
        assertEquals(1, vm.state.value.rejections)
        // The same wrong picture in the next frames is ignored for two seconds.
        vm.scanned("https://other.example.net/link/x#y")
        assertEquals(1, vm.state.value.rejections)
        vm.scanned("https://home.example.org/link/x#y")
        assertNotNull(vm.state.value.request)
        assertNull(vm.state.value.error)
        now += 1
    }

    @Test
    fun theSameWrongCodeIsReadAgainAfterTwoSeconds() {
        var now = 0L
        val vm = approvalVm(now = { now })
        vm.scanned("https://other.example.net/link/x#y")
        now = 2_500
        vm.scanned("https://other.example.net/link/x#y")
        assertEquals(2, vm.state.value.rejections)
    }

    @Test
    fun overlongScanIsRejectedBeforeParsing() {
        val vm = approvalVm()
        vm.scanned("https://home.example.org/link/" + "x".repeat(2100))
        assertEquals(AccountError.LinkExpired, vm.state.value.error)
        assertNull(vm.state.value.request)
    }

    private class NoPasskeys(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        override val supportsPasskeys: Boolean get() = false
    }

    private class Expiring(val inner: SampleAccountService = SampleAccountService()) : AccountService by inner {
        override suspend fun finishSignUp() { throw AccountError.SignupExpired }
    }

}
