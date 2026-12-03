import AppCore
import SwiftUI

/// "Enter the code": six cells, the sixth digit sends it. A wrong code shakes the row and clears it.
struct VerifyEmailView: View {
    let model: AppModel
    let draft: SignUpDraft
    @State private var code = ""
    @State private var error: AccountError?
    @State private var busy = false
    /// The code was accepted: a retry after a later failure only repeats the finish, never the code.
    @State private var verified = false
    @State private var shakes = 0

    var body: some View {
        OnboardingStepLayout(title: "Enter the code") {
            VStack(alignment: .leading, spacing: 12) {
                CodeEntryView(code: $code, shakes: shakes, identifier: "verify.field", onComplete: { verify() })
                statusLine
            }
        } primary: {
            if error == .signupExpired {
                OnboardingPrimaryButton(title: "Start again", identifier: "onboarding.startAgain") {
                    model.onboarding.startSignUpAgain()
                }
            }
        }
    }

    @ViewBuilder private var statusLine: some View {
        if busy {
            ProgressView()
                .controlSize(.small)
                .padding(.horizontal, 4)
                .accessibilityIdentifier("verify.busy")
        } else if error == .codeInvalid {
            Label("Wrong code", systemImage: "exclamationmark.triangle.fill")
                .font(.footnote)
                .foregroundStyle(AppColor.danger)
                .padding(.horizontal, 4)
                .accessibilityIdentifier("onboarding.error")
        } else if error != nil {
            AccountErrorText(error: error)
                .padding(.horizontal, 4)
        } else {
            OnboardingHelpLine(text: "Sent to \(draft.email).", linkTitle: "Change", linkIdentifier: "verify.change") {
                model.onboarding.changeEmail()
            }
        }
    }

    /// Without passkeys for this server the sign-up finishes here with the email code, and the
    /// passkey step is skipped.
    private func verify() {
        guard !busy else { return }
        busy = true
        let entered = code
        Task {
            defer { busy = false }
            do throws(AccountError) {
                if !verified {
                    try await model.account.verifyEmail(code: entered)
                    verified = true
                }
                let passkeys = model.account.supportsPasskeys
                if !passkeys {
                    try await model.account.finishSignUpWithEmailCode()
                    await model.didSignIn()
                }
                error = nil
                model.onboarding.emailVerified(passkeysSupported: passkeys)
            } catch {
                self.error = error
                code = ""
                if error == .codeInvalid { shakes += 1 }
            }
        }
    }
}
