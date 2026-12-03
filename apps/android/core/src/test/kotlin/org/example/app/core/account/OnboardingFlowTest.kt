package org.example.app.core.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OnboardingFlowTest {
    private val invite = InviteLink("home.example.org", "ABCDE-FGH23")

    private fun started(requiresInvite: Boolean = false) = OnboardingFlow(DevicePlatform.Android).also { it.getStarted(requiresInvite) }

    @Test fun androidCanCreateAnAccount() {
        assertTrue(OnboardingFlow(DevicePlatform.Android).canCreateAccount)
        assertTrue(OnboardingFlow(DevicePlatform.IPhone).canCreateAccount)
        assertFalse(OnboardingFlow(DevicePlatform.Mac).canCreateAccount)
    }

    @Test fun openServerGoesWelcomeNameEmailCodePasskeyDone() {
        val flow = started(requiresInvite = false)
        assertEquals(OnboardingStep.Name, flow.step)
        flow.nameEntered(); assertEquals(OnboardingStep.Email, flow.step)
        flow.accountSubmitted(); assertEquals(OnboardingStep.VerifyEmail, flow.step)
        flow.emailVerified(); assertEquals(OnboardingStep.CreatePasskey, flow.step)
        flow.passkeyCreated(); assertEquals(OnboardingStep.Done, flow.step)
    }

    @Test fun serverThatNeedsAnInviteAsksForOne() {
        val flow = started(requiresInvite = true)
        assertEquals(OnboardingStep.Invite, flow.step)
        flow.inviteAccepted()
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun inviteLinkOpenedBeforeGetStartedSkipsInvite() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.inviteLinkOpened(invite)
        assertEquals(OnboardingStep.Welcome, flow.step)
        flow.getStarted(requiresInvite = true)
        assertEquals(OnboardingStep.Name, flow.step)
        assertEquals(ServerChoice.Invite(invite), flow.server)
    }

    @Test fun inviteLinkPastedOnInviteGoesToName() {
        val flow = started(requiresInvite = true)
        flow.inviteLinkOpened(invite)
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun addressThatNeedsAnInviteStaysOnInviteThenGoesOn() {
        val flow = started(requiresInvite = true)
        flow.serverChosen("chat.example.net", requiresInvite = true)
        assertEquals(OnboardingStep.Invite, flow.step)
        assertEquals(ServerChoice.Address("chat.example.net"), flow.server)
        flow.inviteAccepted()
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun addressThatNeedsNoInviteGoesStraightToName() {
        val flow = started(requiresInvite = true)
        flow.serverChosen("chat.example.net", requiresInvite = false)
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun removingTheServerChipForgetsTheServer() {
        val flow = started(requiresInvite = true)
        flow.serverChosen("chat.example.net", requiresInvite = true)
        flow.serverCleared()
        assertNull(flow.server)
        assertEquals(OnboardingStep.Invite, flow.step)
    }

    @Test fun defaultServerWithoutInvitesNeverReachesTheInviteStep() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.getStarted(requiresInvite = false)
        flow.nameEntered(); flow.accountSubmitted(); flow.emailVerified(); flow.passkeyCreated()
        assertEquals(OnboardingStep.Done, flow.step)
        val steps = mutableListOf<OnboardingStep>()
        val again = OnboardingFlow(DevicePlatform.Android)
        again.getStarted(false); steps += again.step
        again.nameEntered(); steps += again.step
        again.accountSubmitted(); steps += again.step
        again.emailVerified(); steps += again.step
        assertFalse(steps.contains(OnboardingStep.Invite) || steps.contains(OnboardingStep.OtherServer))
    }

    @Test fun otherServerThatNeedsAnInviteStaysThenGoesOn() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.otherServer()
        assertEquals(OnboardingStep.OtherServer, flow.step)
        flow.serverChosen("chat.example.net", requiresInvite = true)
        assertEquals(OnboardingStep.OtherServer, flow.step)
        assertEquals(SignUpProgress(1, 5), flow.progress(true))
        flow.inviteAccepted()
        assertEquals(OnboardingStep.Name, flow.step)
        assertEquals(SignUpProgress(2, 5), flow.progress(true))
        flow.back()
        assertEquals(OnboardingStep.OtherServer, flow.step)
        flow.back()
        assertEquals(OnboardingStep.Welcome, flow.step)
    }

    @Test fun otherServerWithoutInviteGoesStraightToName() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.otherServer()
        flow.serverChosen("chat.example.net", requiresInvite = false)
        assertEquals(OnboardingStep.Name, flow.step)
        assertEquals(ServerChoice.Address("chat.example.net"), flow.server)
    }

    @Test fun otherServerOnlyFromWelcomeAndNotOnTheMac() {
        val flow = started()
        flow.otherServer()
        assertEquals(OnboardingStep.Name, flow.step)
        val mac = OnboardingFlow(DevicePlatform.Mac)
        mac.otherServer()
        assertEquals(OnboardingStep.Welcome, mac.step)
    }

    @Test fun passkeySkippedEndsTheSignUp() {
        val flow = started()
        flow.nameEntered(); flow.accountSubmitted(); flow.emailVerified()
        flow.passkeySkipped()
        assertEquals(OnboardingStep.Done, flow.step)
    }

    @Test fun usernameTakenAtSignUpReturnsToName() {
        val flow = started()
        flow.nameEntered()
        assertEquals(OnboardingStep.Email, flow.step)
        flow.usernameRejected()
        assertEquals(OnboardingStep.Name, flow.step)
        flow.back()
        assertEquals(OnboardingStep.Welcome, flow.step)
    }

    @Test fun usernameRejectedOutsideEmailDoesNothing() {
        val flow = started()
        flow.usernameRejected()
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun restartSignUpReturnsToEmailFromLaterSteps() {
        for (passkeyStep in listOf(false, true)) {
            val flow = started()
            flow.nameEntered(); flow.accountSubmitted()
            if (passkeyStep) flow.emailVerified()
            flow.restartSignUp()
            assertEquals(OnboardingStep.Email, flow.step)
            flow.back()
            assertEquals(OnboardingStep.Name, flow.step)
        }
    }

    @Test fun restartSignUpDoesNothingOutsideSignUp() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.restartSignUp()
        assertEquals(OnboardingStep.Welcome, flow.step)
    }

    @Test fun backFromEachStepGoesOneStep() {
        val flow = started(requiresInvite = true)
        flow.inviteAccepted(); flow.nameEntered(); flow.accountSubmitted(); flow.emailVerified()
        val seen = mutableListOf<OnboardingStep>()
        repeat(6) { flow.back(); seen += flow.step }
        // From Passkey, Back skips the used code and lands on Email.
        assertEquals(
            listOf(
                OnboardingStep.Email, OnboardingStep.Name, OnboardingStep.Invite,
                OnboardingStep.Welcome, OnboardingStep.Welcome, OnboardingStep.Welcome,
            ),
            seen,
        )
    }

    @Test fun backFromPasskeyGoesToEmailNotToTheUsedCode() {
        val flow = started()
        flow.nameEntered(); flow.accountSubmitted(); flow.emailVerified()
        assertEquals(OnboardingStep.CreatePasskey, flow.step)
        flow.back()
        assertEquals(OnboardingStep.Email, flow.step)
        flow.back()
        assertEquals(OnboardingStep.Name, flow.step)
    }

    @Test fun returningToWelcomeForgetsTheInviteLinkAndTheChosenServer() {
        val withLink = OnboardingFlow(DevicePlatform.Android)
        withLink.inviteLinkOpened(invite)
        withLink.getStarted(requiresInvite = false)
        assertEquals(ServerChoice.Invite(invite), withLink.server)
        withLink.back()
        assertEquals(OnboardingStep.Welcome, withLink.step)
        assertNull(withLink.server)
        // The next Get started asks the default server again: this one needs an invite.
        withLink.getStarted(requiresInvite = true)
        assertEquals(OnboardingStep.Invite, withLink.step)

        val other = OnboardingFlow(DevicePlatform.Android)
        other.otherServer()
        other.serverChosen("chat.example.net", requiresInvite = true)
        other.back()
        assertEquals(OnboardingStep.Welcome, other.step)
        assertNull(other.server)
        other.getStarted(requiresInvite = false)
        assertEquals(OnboardingStep.Name, other.step)
    }

    @Test fun backFromNameWhenInviteWasSkippedGoesToWelcome() {
        val flow = started(requiresInvite = false)
        flow.back()
        assertEquals(OnboardingStep.Welcome, flow.step)
    }

    @Test fun doneStaysDone() {
        val flow = started()
        flow.nameEntered(); flow.accountSubmitted(); flow.emailVerified(); flow.passkeyCreated()
        flow.back()
        assertEquals(OnboardingStep.Done, flow.step)
    }

    @Test fun macCannotGetStartedButCanLink() {
        val flow = OnboardingFlow(DevicePlatform.Mac)
        flow.getStarted()
        assertEquals(OnboardingStep.Welcome, flow.step)
        flow.alreadyHaveAccount()
        assertEquals(OnboardingStep.LinkDevice, flow.step)
        flow.noOldDevice()
        assertEquals(OnboardingStep.LinkDevice, flow.step)
    }

    @Test fun lostDeviceRecovers() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.alreadyHaveAccount()
        flow.noOldDevice()
        assertEquals(OnboardingStep.LostDevice, flow.step)
        flow.recovered()
        assertEquals(OnboardingStep.Done, flow.step)
    }

    @Test fun linkingEndsDoneAndBackReturnsToWelcome() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        flow.alreadyHaveAccount()
        flow.back()
        assertEquals(OnboardingStep.Welcome, flow.step)
        flow.alreadyHaveAccount()
        flow.linked()
        assertEquals(OnboardingStep.Done, flow.step)
    }

    @Test fun progressCountsTheStepsOnThisPath() {
        val open = started(requiresInvite = false)
        assertEquals(SignUpProgress(1, 4), open.progress(true))
        open.nameEntered(); assertEquals(SignUpProgress(2, 4), open.progress(true))
        open.accountSubmitted(); assertEquals(SignUpProgress(3, 4), open.progress(true))
        open.emailVerified(); assertEquals(SignUpProgress(4, 4), open.progress(true))

        val gated = started(requiresInvite = true)
        assertEquals(SignUpProgress(1, 5), gated.progress(true))
        gated.inviteAccepted(); assertEquals(SignUpProgress(2, 5), gated.progress(true))
        assertEquals(SignUpProgress(2, 4), gated.progress(false))
    }

    @Test fun progressIsNullOffTheSignUpSteps() {
        val flow = OnboardingFlow(DevicePlatform.Android)
        assertNull(flow.progress(true))
        flow.alreadyHaveAccount()
        assertNull(flow.progress(true))
    }

    @Test fun platformWireValues() {
        assertEquals("iphone", DevicePlatform.IPhone.wire)
        assertEquals("mac", DevicePlatform.Mac.wire)
        assertEquals("android", DevicePlatform.Android.wire)
        assertEquals(DevicePlatform.Android, DevicePlatform.fromWire("android"))
        assertEquals(null, DevicePlatform.fromWire("windows"))
    }
}
