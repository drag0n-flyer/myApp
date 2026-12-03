package org.example.app.core.account

/** What was typed, pasted or scanned into the one field on the Invite step. */
sealed interface InviteInput {
    /** Nothing but spaces. */
    data object Empty : InviteInput
    /** An invite link: its server and code. */
    data class Link(val link: InviteLink) : InviteInput
    /** Looked like a link but is not a valid invite link: "That isn't an invite link." */
    data object NotAnInviteLink : InviteInput
    /** A server address. */
    data class Server(val address: ServerAddress) : InviteInput
    /** Looked like an address but breaks the address rules. */
    data object BadAddress : InviteInput
    /** An invite code for the default server, upper-cased; the server decides whether it is good. */
    data class Code(val code: String) : InviteInput

    companion object {
        /** Contains `://` or `/invite/`: a link. Contains `.` or `:`, or is `localhost`: an address. Anything else: a code. */
        fun parse(text: String): InviteInput {
            val t = text.trim()
            if (t.isEmpty()) return Empty
            if (t.contains("://") || t.contains("/invite/")) {
                // A link pasted without its scheme ("host/invite/CODE") is read as https.
                val link = InviteLink.parse(if (t.contains("://")) t else "https://$t")
                return if (link != null && link.host != null) Link(link) else NotAnInviteLink
            }
            if (t.contains('.') || t.contains(':') || t.equals("localhost", ignoreCase = true)) {
                return ServerAddress.parse(t)?.let { Server(it) } ?: BadAddress
            }
            return Code(t.uppercase())
        }
    }
}
