import AppCore
import LocalAuthentication
import SwiftUI

/// The symbol for this device's biometrics: `faceid` or `touchid` on the iPhone, `touchid` on the Mac.
enum BiometryGlyph {
    static var symbolName: String {
        #if os(macOS)
        return "touchid"
        #else
        let context = LAContext()
        var failure: NSError?
        _ = context.canEvaluatePolicy(.deviceOwnerAuthenticationWithBiometrics, error: &failure)
        return context.biometryType == .touchID ? "touchid" : "faceid"
        #endif
    }
}

/// A 104 pt accent-container circle with a symbol in it: the passkey and sign-in screens.
struct OnboardingGlyph: View {
    let symbol: String

    var body: some View {
        Image(systemName: symbol)
            .font(.system(size: 48, weight: .regular))
            .foregroundStyle(AppColor.accent)
            .frame(width: 104, height: 104)
            .background(AppColor.accentContainer, in: Circle())
            .accessibilityHidden(true)
    }
}

/// "No password": Continue opens the system passkey sheet. When passkeys can't be used the flow never gets here.
struct PasskeyView: View {
    let model: AppModel
    @State private var error: AccountError?
    @State private var busy = false

    private var line: LocalizedStringKey {
        #if os(macOS)
        "Sign in with Touch ID."
        #else
        "Sign in with your fingerprint or face."
        #endif
    }

    var body: some View {
        OnboardingStepLayout(title: "No password", centered: true,
                             header: AnyView(OnboardingGlyph(symbol: BiometryGlyph.symbolName))) {
            VStack(spacing: 12) {
                Text(line)
                    .font(.title3)
                    .foregroundStyle(AppColor.textSecondary)
                    .multilineTextAlignment(.center)
                AccountErrorText(error: error)
            }
            .frame(maxWidth: .infinity)
        } primary: {
            primaryButton
        } secondary: {
            secondaryButton
        }
    }

    // On `.cancelled` the person stays on this screen.
    @ViewBuilder private var primaryButton: some View {
        if error == .signupExpired {
            OnboardingPrimaryButton(title: "Start again", identifier: "onboarding.startAgain") {
                model.onboarding.startSignUpAgain()
            }
        } else {
            OnboardingPrimaryButton(title: "Continue", busy: busy, identifier: "passkey.create") {
                finish(withPasskey: true)
            }
        }
    }

    /// Finishes sign-up without a passkey; later sign-in uses an email code.
    @ViewBuilder private var secondaryButton: some View {
        if error != .signupExpired {
            OnboardingTextButton(title: "Use email codes instead", enabled: !busy, identifier: "passkey.emailInstead") {
                finish(withPasskey: false)
            }
        }
    }

    private func finish(withPasskey: Bool) {
        guard !busy else { return }
        busy = true
        Task {
            defer { busy = false }
            do throws(AccountError) {
                if withPasskey {
                    try await model.account.finishSignUp()
                } else {
                    try await model.account.finishSignUpWithEmailCode()
                }
                error = nil
                await model.didSignIn()
                model.onboarding.passkeyCreated()
            } catch { self.error = error }
        }
    }
}
