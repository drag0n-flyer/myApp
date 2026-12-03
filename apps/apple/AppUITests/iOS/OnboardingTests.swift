import XCTest

@MainActor
final class OnboardingTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    private func type(_ app: XCUIApplication, _ id: String, _ text: String) {
        let field = app.textFields[id]
        XCTAssertTrue(field.waitToExist())
        field.tap()
        field.typeText(text)
    }

    /// Welcome, Invite (the sample default server needs a code), Name.
    private func passInvite(_ app: XCUIApplication) {
        app.element("welcome.start").tap()
        type(app, "invite.field", "BETA-2026")
        app.element("invite.submit").tap()
    }

    private func typeNameAndWaitForUsername(_ app: XCUIApplication, _ name: String = "Your Name") {
        type(app, "account.name", name)
        XCTAssertTrue(app.element("name.chip").waitToExist())
        // The suggested username has been checked: Continue turns on.
        let next = app.element("name.continue")
        XCTAssertTrue(next.waitToExist())
        let enabled = NSPredicate(format: "isEnabled == true")
        expectation(for: enabled, evaluatedWith: next)
        waitForExpectations(timeout: 8)
    }

    private func typeEmailAndCode(_ app: XCUIApplication) {
        type(app, "account.email", "you@example.com")
        app.element("email.continue").tap()
        type(app, "verify.field", "123456")   // the sixth digit sends it: there is no button
    }

    func testDefaultServerSignUp() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        passInvite(app)
        typeNameAndWaitForUsername(app)
        app.element("name.continue").tap()
        typeEmailAndCode(app)
        XCTAssertTrue(app.element("passkey.create").waitToExist())
        app.element("passkey.create").tap()
        XCTAssertTrue(app.tab("Chats").waitToExist())
    }

    func testSignUpWithEmailCodeInstead() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        passInvite(app)
        typeNameAndWaitForUsername(app)
        app.element("name.continue").tap()
        typeEmailAndCode(app)
        XCTAssertTrue(app.element("passkey.emailInstead").waitToExist())
        app.element("passkey.emailInstead").tap()
        XCTAssertTrue(app.tab("Chats").waitToExist())
    }

    func testOpenServerNeverShowsTheInviteScreen() {
        let app = XCUIApplication.launched(skipOnboarding: false, extra: ["-openServer"])
        app.element("welcome.start").tap()
        XCTAssertTrue(app.textFields["account.name"].waitToExist())
        XCTAssertFalse(app.textFields["invite.field"].exists)
        XCTAssertFalse(app.staticTexts["Your invite"].exists)
    }

    func testOtherServerWithoutInviteGoesToName() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        app.element("welcome.otherserver").tap()
        type(app, "invite.field", "open.example.org")
        app.element("invite.submit").tap()
        XCTAssertTrue(app.textFields["account.name"].waitToExist())
    }

    func testOtherServerThatNeedsAnInviteAsksForTheCode() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        app.element("welcome.otherserver").tap()
        type(app, "invite.field", "chat.example.org")
        app.element("invite.submit").tap()
        XCTAssertTrue(app.element("invite.chip").waitToExist())
        XCTAssertTrue(app.textFields["invite.field"].exists)
        type(app, "invite.field", "BETA-2026")
        app.element("invite.submit").tap()
        XCTAssertTrue(app.textFields["account.name"].waitToExist())
    }

    func testUsernameTaken() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        passInvite(app)
        type(app, "account.name", "Riya")   // the suggestion "riya" is taken, so the app moves on to digits
        XCTAssertTrue(app.element("name.chip").waitToExist())
        app.element("name.chip").tap()
        let field = app.textFields["account.username"]
        XCTAssertTrue(field.waitToExist())
        field.tap()
        if let current = field.value as? String, !current.isEmpty {
            field.typeText(String(repeating: XCUIKeyboardKey.delete.rawValue, count: current.count))
        }
        field.typeText("riya")
        XCTAssertTrue(app.staticTexts["Taken"].waitToExist())
        XCTAssertFalse(app.element("name.continue").isEnabled)
    }

    func testWrongCodeShowsMessageAndStays() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        passInvite(app)
        typeNameAndWaitForUsername(app)
        app.element("name.continue").tap()
        type(app, "account.email", "you@example.com")
        app.element("email.continue").tap()
        type(app, "verify.field", "000000")
        XCTAssertTrue(app.staticTexts["Wrong code"].waitToExist())
        XCTAssertFalse(app.element("passkey.create").exists)
    }

    func testInviteLinkSkipsInviteScreen() {
        let app = XCUIApplication.launched(skipOnboarding: false, extra: ["-openURL", "https://chat.example.org/invite/BETA-2026"])
        app.element("welcome.start").tap()
        XCTAssertTrue(app.textFields["account.name"].waitToExist())
        XCTAssertFalse(app.textFields["invite.field"].exists)
    }

    func testBackButtonReturnsToPreviousStep() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        XCTAssertFalse(app.element("onboarding.back").exists)   // the welcome step has no bar
        app.element("welcome.start").tap()
        XCTAssertTrue(app.element("invite.field").waitToExist())
        app.buttons["onboarding.back"].tap()
        XCTAssertTrue(app.element("welcome.start").waitToExist())
    }

    func testSignInShowsTheLinkingCode() {
        let app = XCUIApplication.launched(skipOnboarding: false)
        app.element("welcome.haveaccount").tap()
        XCTAssertTrue(app.element("link.qr").waitToExist())
        app.element("link.nodevice").tap()
        XCTAssertTrue(app.element("lost.passkey").waitToExist())
        XCTAssertTrue(app.element("lost.emailcode").exists)
    }
}
