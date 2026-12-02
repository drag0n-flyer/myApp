import AppCore
import SwiftUI

/// A thin banner under the title, shown only when the app is not connected: "Connecting…" or "No connection".
/// Nothing shows while connected (no server address).
struct StatusStripView: View {
    let status: ConnectionStatus

    var body: some View {
        if status != .connected {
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

    private var title: Text {
        switch status {
        case .connected: Text(verbatim: "")
        case .connecting: Text("Connecting…")
        case .offline: Text("No connection")
        }
    }
}
