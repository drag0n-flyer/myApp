import SwiftUI

/// Photo, name and subtitle in the navigation bar (iPhone) or the window toolbar (Mac); opens chat info.
struct ChatHeaderView: View {
    let name: String
    let colorKey: String?
    /// "typing…", "online", "last seen 9:38", "5 members", or nil.
    var status: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 10) {
                Avatar(name: name, colorKey: colorKey, size: 34)
                VStack(alignment: .leading, spacing: 0) {
                    Text(name).font(.subheadline.weight(.semibold)).lineLimit(1)
                    if let status {
                        Text(status).font(.caption2).foregroundStyle(AppColor.textSecondary).lineLimit(1)
                    }
                }
            }
            .padding(.trailing, 4)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(name))
        .accessibilityValue(Text(status ?? ""))
        .accessibilityHint("Shows chat info")
        .accessibilityAddTraits(.isButton)
        .accessibilityIdentifier("chat.header")
    }
}
