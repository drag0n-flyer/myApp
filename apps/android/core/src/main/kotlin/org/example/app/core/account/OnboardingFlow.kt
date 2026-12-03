package org.example.app.core.account

sealed interface ServerChoice {
    data object DefaultServer : ServerChoice
    data class Invite(val link: InviteLink) : ServerChoice
    data class Address(val host: String) : ServerChoice
}

enum class OnboardingStep {
    Welcome, Invite, Name, Email, VerifyEmail, CreatePasskey, Done, LinkDevice, LostDevice
}

/** Where a sign-up step sits on this person's path: [index] of [total], both counted from 1. */
data class SignUpProgress(val index: Int, val total: Int) {
    val fraction: Float get() = index.toFloat() / total
}

/**
 * Welcome and sign-up steps: Welcome, Invite (only when needed), Name, Email, VerifyEmail, CreatePasskey (only when passkeys
 * work), Done. iPhone and Android create accounts; the Mac only links.
 */
class OnboardingFlow(val platform: DevicePlatform) {
    var step: OnboardingStep = OnboardingStep.Welcome
        private set
    var server: ServerChoice? = null
        private set
    private val history = ArrayDeque<OnboardingStep>()

    val canCreateAccount: Boolean get() = platform != DevicePlatform.Mac

    /**
     * "Get started". The invite step is skipped when an invite link already named the server and code, or when the default
     * server needs no invite ([requiresInvite] false).
     */
    fun getStarted(requiresInvite: Boolean = false) {
        if (step != OnboardingStep.Welcome || !canCreateAccount) return
        go(if (server is ServerChoice.Invite || !requiresInvite) OnboardingStep.Name else OnboardingStep.Invite)
    }

    fun alreadyHaveAccount() {
        if (step == OnboardingStep.Welcome) go(OnboardingStep.LinkDevice)
    }

    fun noOldDevice() {
        if (step == OnboardingStep.LinkDevice && canCreateAccount) go(OnboardingStep.LostDevice)
    }

    /** The app was opened from an invite link (on Welcome: remembered, Invite is skipped), or one was pasted on Invite. */
    fun inviteLinkOpened(link: InviteLink) {
        when (step) {
            OnboardingStep.Welcome -> server = ServerChoice.Invite(link)
            OnboardingStep.Invite -> { server = ServerChoice.Invite(link); go(OnboardingStep.Name) }
            else -> {}
        }
    }

    /**
     * A server address typed on Invite. A server that needs no invite goes straight on; one that does keeps the step, now
     * for that server's code.
     */
    fun serverChosen(host: String, requiresInvite: Boolean) {
        if (step != OnboardingStep.Invite) return
        server = ServerChoice.Address(host)
        if (!requiresInvite) go(OnboardingStep.Name)
    }

    /** The server chip on Invite was removed: back to the default server. */
    fun serverCleared() {
        if (step == OnboardingStep.Invite) server = null
    }

    fun inviteAccepted() = advance(OnboardingStep.Invite, OnboardingStep.Name)
    fun nameEntered() = advance(OnboardingStep.Name, OnboardingStep.Email)
    fun accountSubmitted() = advance(OnboardingStep.Email, OnboardingStep.VerifyEmail)
    fun emailVerified() = advance(OnboardingStep.VerifyEmail, OnboardingStep.CreatePasskey)
    fun passkeyCreated() = advance(OnboardingStep.CreatePasskey, OnboardingStep.Done)
    /** "Use email codes instead", or a phone that cannot use passkeys: the sign-up ends without one. */
    fun passkeySkipped() = passkeyCreated()

    /** The sign-up call said the username is taken or invalid: back to Name (one step), ready to edit it. */
    fun usernameRejected() {
        if (step != OnboardingStep.Email) return
        while (step != OnboardingStep.Name) step = history.removeLastOrNull() ?: return
    }

    /** A sign-up that can no longer finish: back to Email, ready to be submitted again with the details kept. */
    fun restartSignUp() {
        if (step != OnboardingStep.VerifyEmail && step != OnboardingStep.CreatePasskey) return
        while (step != OnboardingStep.Email) step = history.removeLastOrNull() ?: return
    }

    fun linked() {
        if (step == OnboardingStep.LinkDevice || step == OnboardingStep.LostDevice) go(OnboardingStep.Done)
    }

    /** Signed back in without the old device. */
    fun recovered() {
        if (step == OnboardingStep.LostDevice) go(OnboardingStep.Done)
    }

    fun back() {
        if (step == OnboardingStep.Done) return
        history.removeLastOrNull()?.let { step = it }
    }

    /** The bar beside Back on a sign-up step, or null elsewhere. [passkeyAvailable] says whether the last step is on the path. */
    fun progress(passkeyAvailable: Boolean): SignUpProgress? {
        val withInvite = step == OnboardingStep.Invite || OnboardingStep.Invite in history
        val path = buildList {
            if (withInvite) add(OnboardingStep.Invite)
            add(OnboardingStep.Name); add(OnboardingStep.Email); add(OnboardingStep.VerifyEmail)
            if (passkeyAvailable) add(OnboardingStep.CreatePasskey)
        }
        val at = path.indexOf(step)
        return if (at < 0) null else SignUpProgress(at + 1, path.size)
    }

    private fun advance(from: OnboardingStep, to: OnboardingStep) {
        if (step == from) go(to)
    }

    private fun go(next: OnboardingStep) {
        history.addLast(step)
        step = next
    }
}
