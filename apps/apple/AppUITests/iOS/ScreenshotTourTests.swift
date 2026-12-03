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
        app = XCUIApplication.launched(extra: ["-appearance", "dark"])
        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("dark-chat-list") }
        if tourTap(app.element("chatlist.row.chat-riya")) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("dark-chat") }
        }
        app = XCUIApplication.launched(extra: ["-appearance", "dark"])
        if tourTap(app.tab("Settings")) { _ = app.element("settings.data").waitForExistence(timeout: 8); shot("dark-settings") }
        XCUIDevice.shared.appearance = .light

        // The welcome screen (no skipOnboarding).
        app = XCUIApplication.launched(skipOnboarding: false)
        if app.element("welcome.haveaccount").waitForExistence(timeout: 10) { shot("welcome") }
        tour.finish()
    }

    /// Drags across a row to open its swipe actions part of the way (a full swipe would run the first action).
    private func drag(_ row: XCUIElement, from: CGFloat, to: CGFloat) {
        let start = row.coordinate(withNormalizedOffset: CGVector(dx: from, dy: 0.5))
        let end = row.coordinate(withNormalizedOffset: CGVector(dx: to, dy: 0.5))
        start.press(forDuration: 0.1, thenDragTo: end)
    }

    /// Chat list with pinned and muted chats, the swipe actions, a group chat with a poll, group info.
    func testTourListActionsAndGroups() {
        let tour = TourRecorder(self, first: 30)
        func shot(_ screen: String) { tour.attach(XCUIScreen.main.screenshot(), as: screen) }
        XCUIDevice.shared.appearance = .light
        var app = XCUIApplication.launched(extra: ["-sampleMemberGroup"])
        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("list-pinned-muted") }
        // Swipe right: Mark as unread and Pin. Swipe left: Delete, Archive and Mute.
        var kiran = app.element("chatlist.row.chat-kiran")
        if kiran.scrollToExist(in: app) {
            drag(kiran, from: 0.1, to: 0.55)
            shot("swipe-right-mark-unread")
        }
        app.launch()
        kiran = app.element("chatlist.row.chat-kiran")
        if kiran.scrollToExist(in: app) {
            drag(kiran, from: 0.92, to: 0.3)
            shot("swipe-left-delete-archive-mute")
        }
        // A group chat: sender names, a poll, a file, a picture, edited and deleted messages, a system line.
        app = XCUIApplication.launched(extra: ["-sampleMemberGroup"])
        if tourTap(app.element("chatlist.row.g:sample-family")) {
            if app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("group-chat-latest") }
            app.swipeDown()
            shot("group-chat-older")
            app.swipeDown()
            shot("group-chat-oldest")
            if tourTap(app.element("chat.header")), app.element("groupinfo.name").waitForExistence(timeout: 8) {
                shot("group-info")
                app.swipeUp()
                shot("group-info-lower")
            }
        }
        tour.finish()
    }

    /// The voice note with its speed toggle, before and after a tap.
    func testTourVoiceSpeed() {
        let tour = TourRecorder(self, first: 50)
        func shot(_ screen: String) { tour.attach(XCUIScreen.main.screenshot(), as: screen) }
        XCUIDevice.shared.appearance = .light
        let app = XCUIApplication.launched()
        if tourTap(app.element("chatlist.row.chat-riya")), app.element("chat.composer.field").waitForExistence(timeout: 8) {
            let speed = app.descendants(matching: .any).matching(NSPredicate(format: "identifier BEGINSWITH 'chat.voice.speed.'")).firstMatch
            for _ in 0..<3 where !speed.exists { app.swipeDown() }
            shot("voice-speed-1x")
            if speed.exists {
                speed.tap()
                shot("voice-speed-1_5x")
            }
        }
        tour.finish()
    }

    /// Right-to-left layout of the list and a chat.
    func testTourArabic() {
        let tour = TourRecorder(self, first: 60)
        func shot(_ screen: String) { tour.attach(XCUIScreen.main.screenshot(), as: screen) }
        XCUIDevice.shared.appearance = .light
        let app = XCUIApplication.launched(extra: ["-AppleTextDirection", "YES", "-NSForceRightToLeftWritingDirection", "YES"])
        if app.element("chatlist.row.chat-riya").waitForExistence(timeout: 10) { shot("rtl-chat-list") }
        if tourTap(app.element("chatlist.row.chat-riya")), app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("rtl-chat") }
        if tourTap(app.element("chat.header")), app.element("chatinfo.media").waitForExistence(timeout: 8) { shot("rtl-chat-info") }
        tour.finish()
    }

    /// The largest accessibility text size: list, settings and a chat.
    func testTourLargeText() {
        let tour = TourRecorder(self, first: 70)
        func shot(_ screen: String) { tour.attach(XCUIScreen.main.screenshot(), as: screen) }
        XCUIDevice.shared.appearance = .light
        let app = XCUIApplication.launched(extra: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXL"])
        if app.element("chatlist.chip.all").waitForExistence(timeout: 10) { shot("large-text-chat-list") }
        let riya = app.element("chatlist.row.chat-riya")
        if riya.scrollToExist(in: app), tourTap(riya), app.element("chat.composer.field").waitForExistence(timeout: 8) { shot("large-text-chat") }
        let settings = XCUIApplication.launched(extra: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXL"])
        if tourTap(settings.tab("Settings")) {
            _ = settings.element("settings.data").waitForExistence(timeout: 8)
            shot("large-text-settings")
        }
        tour.finish()
    }

    /// The empty chat list.
    func testTourEmptyList() {
        let tour = TourRecorder(self, first: 80)
        XCUIDevice.shared.appearance = .light
        let app = XCUIApplication.launched(extra: ["-sampleEmptyChats"])
        if app.element("chatlist.empty").waitForExistence(timeout: 10) { tour.attach(XCUIScreen.main.screenshot(), as: "empty-chat-list") }
        tour.finish()
    }

    /// The notice shown when the server has suspended the account.
    func testTourSuspended() {
        let tour = TourRecorder(self, first: 90)
        XCUIDevice.shared.appearance = .light
        let app = XCUIApplication.launched(extra: ["-sampleSuspended"])
        if app.element("chatlist.suspended").waitForExistence(timeout: 10) { tour.attach(XCUIScreen.main.screenshot(), as: "suspended-chat-list") }
        tour.finish()
    }
}
