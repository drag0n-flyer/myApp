import XCTest

/// Walks the main screens in sample mode and attaches `tour-<nn>-<screen>` pictures for the lead to look at. Nothing
/// here asserts: a missing element only skips that stop. Each section starts from a fresh launch.
@MainActor
final class ScreenshotTourTests: XCTestCase {
    override func setUp() { continueAfterFailure = true }

    func testTour() {
        let tour = TourRecorder(self)
        func shot(_ screen: String) { tour.attach(XCUIScreen.main.screenshot(), as: screen) }

        // Chat list, a 1:1 chat, chat info.
        XCUIDevice.shared.appearance = .light
        var app = XCUIApplication.launched()
        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("chat-list") }
        if tourTap(app.element("chatlist.row.chat-riya")) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("chat-1to1") }
            // Scroll up to the voice note and the photo, then the composer with text and the attach menu.
            for _ in 0..<2 { app.swipeDown() }
            shot("chat-media")
            let field = app.textFields["chat.composer.field"].exists ? app.textFields["chat.composer.field"] : app.textViews["chat.composer.field"]
            if field.exists {
                field.tap()
                field.typeText("Running a few minutes late")
                shot("chat-composer-text")
                app.buttons["Attach"].firstMatch.tap()
                shot("chat-attach-menu")
            }
            app.launch()
            if tourTap(app.element("chatlist.row.chat-riya")), tourTap(app.element("chat.header")), app.element("chatinfo.media").waitForExistence(timeout: 8) { shot("chat-info") }
        }

        // A group chat.
        app = XCUIApplication.launched(extra: ["-sampleMemberGroup"])
        let group = app.element("chatlist.row.g:sample-members")
        if group.scrollToExist(in: app), tourTap(group) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("chat-group") }
        }

        // Calls, contacts, settings root, one settings page.
        app = XCUIApplication.launched()
        if tourTap(app.tab("Calls")) {
            let rows = app.descendants(matching: .any).matching(NSPredicate(format: "identifier BEGINSWITH 'calls.row.'"))
            _ = rows.firstMatch.waitForExistence(timeout: 8)
            shot("calls")
        }
        if tourTap(app.tab("Contacts")) {
            _ = app.element("contacts.invite").waitForExistence(timeout: 8)
            shot("contacts")
        }
        if tourTap(app.tab("Settings")) {
            _ = app.element("settings.data").waitForExistence(timeout: 8)
            shot("settings")
            if tourTap(app.element("settings.data")), app.element("data.mobilelimit").waitForExistence(timeout: 8) { shot("settings-page") }
        }

        // Dark mode: list, a chat, settings.
        XCUIDevice.shared.appearance = .dark
        app = XCUIApplication.launched(extra: ["-AppleInterfaceStyle", "Dark"])
        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("dark-chat-list") }
        if tourTap(app.element("chatlist.row.chat-riya")) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("dark-chat") }
        }
        app = XCUIApplication.launched(extra: ["-AppleInterfaceStyle", "Dark"])
        if tourTap(app.tab("Settings")) { _ = app.element("settings.data").waitForExistence(timeout: 8); shot("dark-settings") }
        XCUIDevice.shared.appearance = .light

        // The welcome screen (no skipOnboarding).
        app = XCUIApplication.launched(skipOnboarding: false)
        if app.element("welcome.haveaccount").waitForExistence(timeout: 10) { shot("welcome") }
        XCTFail("TEMPORARY: fail on purpose so CI keeps the xcresult with the tour pictures")
    }
}
