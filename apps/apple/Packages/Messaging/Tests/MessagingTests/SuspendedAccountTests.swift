import AppCore
import Foundation
import ServerKit
import Testing
@testable import Messaging

/// A suspended answer is "not now", never "no": no code that treats a 4xx as final may see it as one.
@Suite("SuspendedAccount") struct SuspendedAccountTests {
    @Test func suspendedIsNotADefiniteRejectionOrGone() {
        let status = ServerError.suspended.status
        #expect(ConversationManager.isDefiniteRejection(status) == false)   // a pending group commit is kept
        #expect(ConversationManager.isGone(status) == false)                // a pending group create is not abandoned
    }

    @Test func suspendedIsNotA4xx() {
        let status = ServerError.suspended.status
        // The checks in `ConversationManager.commit`, `InboxProcessor` (welcome lookup, retry-later) use this range.
        #expect((400..<500).contains(status) == false)
    }

    @Test func groupChangeAndCreateFailuresReadSuspendedAsSuspended() {
        #expect(GroupCreateFailure(error: ServerError.suspended) == .suspended)
        #expect(GroupChangeFailure(error: ServerError.suspended) == .suspended)
        // Other status-0 errors stay "offline".
        #expect(GroupChangeFailure(error: ServerError(status: 0, code: "network")) == .offline)
    }

    @Test func suspendedGroupChangeShowsTheSuspendedSentence() {
        #expect(GroupChangeOutcome.failed(.suspended).message
            == "This account is suspended on this server. Contact the person who runs it.")
    }
}
