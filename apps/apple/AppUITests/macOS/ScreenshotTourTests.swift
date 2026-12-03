import XCTest

/// Walks the Mac window in sample mode and attaches `tour-<nn>-<screen>` pictures of the app window. Nothing here
/// asserts: a missing element only skips that stop.
@MainActor
final class MacScreenshotTourTests: XCTestCase {
    override func setUp() { continueAfterFailure = true }

    func testTour() {
        let tour = TourRecorder(self)
        let app = XCUIApplication.launched(extra: ["-sampleMemberGroup"])
        func shot(_ screen: String) { tour.attach(app.windows.firstMatch.screenshot(), as: screen) }

        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("chat-list") }
        if tourTap(app.element("chatlist.row.chat-riya")) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("chat-1to1") }
            shot("window-chat-open")
            if tourTap(app.element("chat.header")), app.element("chatinfo.media").waitForExistence(timeout: 8) { shot("chat-info") }
        }
        if tourTap(app.element("mac.sidebar.chats")), tourTap(app.element("chatlist.row.g:sample-members"), timeout: 4) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("chat-group") }
        }
        if tourTap(app.element("mac.sidebar.calls")) {
            let rows = app.descendants(matching: .any).matching(NSPredicate(format: "identifier BEGINSWITH 'calls.row.'"))
            _ = rows.firstMatch.waitForExistence(timeout: 8)
            shot("calls")
        }
        if tourTap(app.element("mac.sidebar.contacts")) {
            _ = app.element("contacts.invite").waitForExistence(timeout: 8)
            shot("contacts")
        }
        // Settings is its own window (⌘,): take the whole screen.
        app.typeKey(",", modifierFlags: .command)
        if app.windows.element(boundBy: 1).waitForExistence(timeout: 8) {
            tour.attach(XCUIScreen.main.screenshot(), as: "settings")
        }
        // Dark appearance: the list with a chat open.
        let dark = XCUIApplication.launched(extra: ["-sampleMemberGroup", "-appearance", "dark"])
        if tourTap(dark.element("chatlist.row.chat-riya")), dark.element("chat.composer.field").waitForExistence(timeout: 8) {
            tour.attach(dark.windows.firstMatch.screenshot(), as: "dark-chat")
        }
        _ = dark
        XCTFail("TEMPORARY: fail on purpose so CI keeps the xcresult with the tour pictures")
    }
}
