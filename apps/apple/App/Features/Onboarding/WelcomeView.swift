import SwiftUI

struct WelcomeView: View {
    let model: AppModel

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 14) {
                    hero
                        .padding(.top, heroTopPadding)
                        .accessibilityHidden(true)
                    Text("Welcome to \(AppBrand.name)")
                        .font(.largeTitle.weight(.bold))
                        .multilineTextAlignment(.center)
                    Text("Clear calls and private chats, even on a weak network.")
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                    VStack(alignment: .leading, spacing: 14) {
                        point("antenna.radiowaves.left.and.right", "Uses very little data", "Calls keep working on bad networks.")
                        point("lock", "Private by default", "Your personal chats stay between you and the people you talk to.")
                        point("house", "Your own server", "Join a server you trust, or run one yourself.")
                    }
                    .padding(.top, 16)
                }
                .padding(.horizontal, 24)
                .frame(maxWidth: onboardingColumnWidth)
                .frame(maxWidth: .infinity)
            }
            actions
                .padding(.horizontal, 20)
                .padding(.bottom, 12)
                .frame(maxWidth: onboardingColumnWidth)
        }
        .frame(maxWidth: .infinity)
        #if os(macOS)
        .navigationTitle(AppBrand.name)
        #endif
    }

    #if os(macOS)
    private let heroTopPadding: CGFloat = 20
    private let heroSize: CGFloat = 96
    #else
    private let heroTopPadding: CGFloat = 48
    private let heroSize: CGFloat = 120
    #endif

    /// Built from SF Symbols and brand colours: a soft disc with a chat bubble, a lock and a call badge.
    private var hero: some View {
        ZStack {
            Circle().fill(AppColor.accentContainer)
            Image(systemName: "bubble.left.and.bubble.right.fill")
                .font(.system(size: heroSize * 0.42, weight: .semibold))
                .foregroundStyle(AppColor.accent)
            Image(systemName: "lock.fill")
                .font(.system(size: heroSize * 0.16, weight: .bold))
                .foregroundStyle(.white)
                .padding(heroSize * 0.07)
                .background(Circle().fill(AppColor.accent))
                .offset(x: heroSize * 0.34, y: -heroSize * 0.32)
            Image(systemName: "phone.fill")
                .font(.system(size: heroSize * 0.14, weight: .bold))
                .foregroundStyle(AppColor.onAccentContainer)
                .padding(heroSize * 0.07)
                .background(Circle().fill(AppColor.surfaceRaised))
                .offset(x: -heroSize * 0.34, y: heroSize * 0.32)
        }
        .frame(width: heroSize, height: heroSize)
    }

    @ViewBuilder private var actions: some View {
        if model.onboarding.canCreateAccount {
            #if os(macOS)
            HStack(spacing: 12) {
                Button("I already have an account") { model.onboarding.alreadyHaveAccount() }
                    .controlSize(.large)
                    .accessibilityIdentifier("welcome.haveaccount")
                Button("Get started") { model.onboarding.getStarted() }
                    .buttonStyle(.borderedProminent)
                    .tint(AppColor.accent)
                    .controlSize(.large)
                    .keyboardShortcut(.defaultAction)
                    .accessibilityIdentifier("welcome.start")
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
            #else
            VStack(spacing: 8) {
                Button("Get started") { model.onboarding.getStarted() }
                    .buttonStyle(.borderedProminent)
                    .buttonBorderShape(.roundedRectangle(radius: 14))
                    .tint(AppColor.accent)
                    .controlSize(.large)
                    .flexibleButtonWidth()
                    .accessibilityIdentifier("welcome.start")
                Button("I already have an account") { model.onboarding.alreadyHaveAccount() }
                    .controlSize(.large)
                    .accessibilityIdentifier("welcome.haveaccount")
            }
            #endif
        } else {
            VStack(spacing: 8) {
                Button("Link to your iPhone") { model.onboarding.alreadyHaveAccount() }
                    .buttonStyle(.borderedProminent)
                    .tint(AppColor.accent)
                    .controlSize(.large)
                    .accessibilityIdentifier("welcome.haveaccount")
                Text("Create your account in \(AppBrand.name) on your iPhone first.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func point(_ symbol: String, _ title: LocalizedStringKey, _ text: LocalizedStringKey) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: symbol)
                .font(.body.weight(.semibold))
                .foregroundStyle(AppColor.onAccentContainer)
                .frame(width: 36, height: 36)
                .background(RoundedRectangle(cornerRadius: 9).fill(AppColor.accentContainer))
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.headline)
                Text(text).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        .accessibilityElement(children: .combine)
    }
}
