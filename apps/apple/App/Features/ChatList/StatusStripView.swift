import AppCore
import SwiftUI

/// A banner under the title, shown only when the app is not connected: "Connecting…" or "No connection" as a thin
/// strip, or a full-width notice when the server says this account is suspended.
/// Nothing shows while connected (no server address).
struct StatusStripView: View {
    let status: ConnectionStatus

    var body: some View {
        if status == .suspended {
            suspendedNotice
        } else if status != .connected {
            HStack(spacing: 8) {
                if status == .connecting {
                    ProgressView().controlSize(.small)
                } else {
                    Image(systemName: "wifi.slash")
                }
                title.lineLimit(1)
                Spacer(minLength: 0)
            }
            .font(.footnote.weight(.medium))
            .foregroundStyle(AppColor.textSecondary)
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 10).fill(AppColor.surfaceRaised))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(title)
            .accessibilityIdentifier("chatlist.strip")
        }
    }

    /// Body-size text with a warning symbol on a tinted background; it wraps, so it fits the Mac list column too.
    private var suspendedNotice: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "exclamationmark.triangle.fill")
                .foregroundStyle(AppColor.danger)
                .accessibilityHidden(true)
            title
                .font(.body)
                .foregroundStyle(.primary)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 10)
                .fill(AppColor.surfaceRaised)
                .overlay(RoundedRectangle(cornerRadius: 10).fill(AppColor.danger.opacity(0.12))))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityAddTraits(.isStaticText)
        .accessibilityIdentifier("chatlist.suspended")
    }

    private var title: Text {
        switch status {
        case .connected: Text(verbatim: "")
        case .connecting: Text("Connecting…")
        case .offline: Text("No connection")
        case .suspended: Text("This account is suspended on this server. Contact the person who runs it.")
        }
    }
}
