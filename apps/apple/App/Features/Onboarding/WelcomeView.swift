import AppCore
import SwiftUI

/// Welcome: the live chat, the app name and one line, "Get started" and "I have an account".
/// On the phone the chat is the top 60% of the screen; in the two-pane layout the chat is the container's
/// leading pane and this view is only the trailing column.
struct WelcomeView: View {
    let model: AppModel
    let draft: SignUpDraft
    @Environment(\.onboardingWide) private var wide
    @State private var busy = false
    @State private var error: AccountError?

    var body: some View {
        if wide { widePane } else { phoneScreen }
    }

    // MARK: Phone

    /// The chat takes 58% of the screen height and gives way first when the bottom block needs room (large text).
    /// The chat has the higher priority but a capped height; the bottom block keeps its own height, and the two
    /// spacers share what is left, which centres the block under the chat.
    private var phoneScreen: some View {
        GeometryReader { proxy in
            let heroHeight: CGFloat = proxy.size.height * 0.58
            VStack(spacing: 0) {
                WelcomeChatView(roundedBottom: true)
                    .frame(maxHeight: heroHeight)
                    .layoutPriority(1)
                Spacer(minLength: 12)
                bottomBlock
                Spacer(minLength: 12)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .background(.background)
    }

    /// Name, line and buttons at their own height.
    private var bottomBlock: some View {
        VStack(spacing: 0) {
            identity
            actions
                .padding(.top, 28)
        }
        .padding(.horizontal, 22)
        .frame(maxWidth: .infinity)
        .fixedSize(horizontal: false, vertical: true)
    }

    private var identity: some View {
        VStack(spacing: 6) {
            Text(verbatim: AppBrand.name)
                .font(.largeTitle.weight(.bold))
                .accessibilityAddTraits(.isHeader)
            Text("Private chats. Clear calls.")
                .font(.title3)
                .foregroundStyle(AppColor.textSecondary)
                .multilineTextAlignment(.center)
        }
    }

    private var actions: some View {
        VStack(spacing: 4) {
            AccountErrorText(error: error)
            OnboardingPrimaryButton(title: "Get started", busy: busy, identifier: "welcome.start") { getStarted() }
            HStack(spacing: 8) {
                OnboardingTextButton(title: "I have an account", enabled: !busy, identifier: "welcome.haveaccount") {
                    model.onboarding.alreadyHaveAccount()
                }
                OnboardingTextButton(title: "Other server", enabled: !busy, identifier: "welcome.otherserver") {
                    model.onboarding.chooseOtherServer()
                }
            }
        }
    }

    // MARK: Wide

    private var widePane: some View {
        VStack(spacing: 22) {
            identity
            AccountErrorText(error: error)
            VStack(spacing: 10) {
                OnboardingPrimaryButton(title: "Get started", busy: busy, identifier: "welcome.start") { getStarted() }
                    .controlSize(.large)
                Button("I have an account") { model.onboarding.alreadyHaveAccount() }
                    .controlSize(.large)
                    .disabled(busy)
                    .accessibilityIdentifier("welcome.haveaccount")
                Button("Other server") { model.onboarding.chooseOtherServer() }
                    .controlSize(.large)
                    .disabled(busy)
                    .accessibilityIdentifier("welcome.otherserver")
            }
            .frame(width: 240)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: Actions

    /// Opened from an invite link: check it, then go straight to the name. Otherwise ask the default server
    /// whether it needs an invite.
    private func getStarted() {
        guard !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            if let invite = model.pendingInvite {
                model.pendingInvite = nil
                await join(invite)
                return
            }
            do throws(AccountError) {
                let policy = try await model.account.connect(host: model.account.defaultServer.host)
                error = nil
                model.onboarding.getStarted(requiresInvite: policy.requiresInvite)
            } catch { self.error = error }
        }
    }

    private func join(_ invite: InviteLink) async {
        do throws(AccountError) {
            _ = try await model.account.connect(host: invite.host)
            _ = try await model.account.redeemInvite(code: invite.code)
            error = nil
            model.onboarding.acceptInvite(.invite(invite))
        } catch {
            // The link did not work: show the invite screen with it filled in, and the reason under it.
            draft.inviteText = "https://\(invite.host)/invite/\(invite.code)"
            self.error = error
            model.onboarding.getStarted(requiresInvite: true)
        }
    }
}
