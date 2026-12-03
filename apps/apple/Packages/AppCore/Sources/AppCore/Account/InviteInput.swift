import Foundation

/// What the invite field's text is (onboarding v2, "Invite" screen). Pure, so every shape is unit-tested.
public enum InviteInput: Equatable, Sendable {
    case empty
    /// A valid invite link: server and code.
    case link(InviteLink)
    /// Looked like a link (has `://` or `/invite/`) but is not a valid invite link.
    case invalidLink
    /// A server address (`chat.example.org`, `host:8443`, `localhost`).
    case server(String)
    /// An invite code for the default server.
    case code(String)

    public static func parse(_ text: String) -> InviteInput {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return .empty }
        if trimmed.contains("://") || trimmed.contains("/invite/") {
            // A pasted link without its scheme ("chat.example.org/invite/CODE") is read as https.
            let full = trimmed.contains("://") ? trimmed : "https://" + trimmed
            if let url = URL(string: full), let link = InviteLink.parse(url) { return .link(link) }
            return .invalidLink
        }
        if trimmed.contains(".") || trimmed.contains(":") || trimmed.lowercased() == "localhost" {
            return .server(trimmed)
        }
        return .code(trimmed)
    }
}
