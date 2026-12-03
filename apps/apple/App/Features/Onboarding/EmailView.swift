import AppCore
import SwiftUI

/// "Your email": Continue makes the sign-up call with the name, username and email.
struct EmailView: View {
    let model: AppModel
    @Bindable var draft: SignUpDraft
    @State private var error: AccountError?
    @State private var busy = false

    private var canContinue: Bool {
        let email = draft.email.trimmingCharacters(in: .whitespaces)
        return email.contains("@") && email.contains(".") && !busy
    }

    var body: some View {
        OnboardingStepLayout(title: "Your email") {
            VStack(alignment: .leading, spacing: 10) {
                OnboardingTextField("Email", text: $draft.email, kind: .email, identifier: "account.email",
                                    onSubmit: { if canContinue { submit() } })
                OnboardingHelpLine(text: "Only to get back into your account.")
                AccountErrorText(error: error)
            }
        } primary: {
            OnboardingPrimaryButton(title: "Continue", busy: busy, enabled: canContinue, identifier: "email.continue") {
                submit()
            }
        }
    }

    private func submit() {
        guard canContinue else { return }
        busy = true
        let email = draft.email.trimmingCharacters(in: .whitespaces)
        Task {
            defer { busy = false }
            do throws(AccountError) {
                try await model.account.startSignUp(displayName: draft.name, username: draft.username, email: email)
                error = nil
                model.onboarding.accountSubmitted()
            } catch {
                handle(error)
            }
        }
    }

    /// A username that is taken (or no longer valid) goes back to the name, with the username field open and the
    /// reason under it. Everything else shows under the field.
    private func handle(_ failure: AccountError) {
        switch failure {
        case .usernameTaken:
            draft.refusedUsername = draft.username
            draft.usernameEdited = true
            draft.editingUsername = true
            error = nil
            model.onboarding.usernameTaken()
        case .invalidUsername:
            draft.usernameEdited = true
            draft.editingUsername = true
            error = nil
            model.onboarding.usernameTaken()
        default:
            error = failure
        }
    }
}
