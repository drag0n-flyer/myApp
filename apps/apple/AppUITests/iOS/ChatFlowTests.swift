import XCTest

@MainActor
final class ChatFlowTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    func testFoldersFilterAndStrip() {
        let app = XCUIApplication.launched(network: "mobile")
        // Sample mode always reports a connection, so no banner (and no server address) shows.
        XCTAssertTrue(app.element("chatlist.chip.all").waitToExist())
        XCTAssertFalse(app.element("chatlist.strip").exists)
        XCTAssertEqual(app.element("chatlist.requests").label, "Message requests · 1")

        app.element("chatlist.chip.unread").tap()
        let rows = app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'chatlist.row.'"))
        // Riya, the muted chat with Dev and the muted Family group have unread messages in the sample.
        XCTAssertEqual(rows.count, 3)
        XCTAssertTrue(app.element("chatlist.row.chat-riya").exists)
    }

    func testSendMessage() {
        let app = XCUIApplication.launched()
        app.element("chatlist.row.chat-riya").tap()
        let field = app.textFields["chat.composer.field"].exists ? app.textFields["chat.composer.field"] : app.textViews["chat.composer.field"]
        XCTAssertTrue(field.waitToExist())
        field.tap()
        field.typeText("Hello")
        app.element("chat.composer.send").tap()
        XCTAssertTrue(app.staticTexts["Hello"].waitToExist())
        XCTAssertFalse(app.element("chat.composer.send").exists, "Send turns back into the mic when the field is empty")
    }

    /// Sample photos are a drawn picture that is already on the device, so on any network the bubble shows it (labelled
    /// with the size) and never offers a Download button. When a photo is fetched by itself is decided by the
    /// auto-download rules, which the package tests cover.
    func testSamplePhotoShowsItsSizeAndNoDownloadButtonOnMobile() {
        let mobile = XCUIApplication.launched(network: "mobile")
        let row = mobile.element("chatlist.row.chat-meera")
        XCTAssertTrue(row.scrollToExist(in: mobile))
        row.tap()
        XCTAssertTrue(mobile.element("chat.header").waitToExist())
        let photo = mobile.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Photo · 240 KB")).firstMatch
        XCTAssertTrue(photo.waitToExist())
        XCTAssertFalse(mobile.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'chat.media.download.'")).firstMatch.exists)
    }

    func testEncryptionOnlyInInfo() {
        let app = XCUIApplication.launched()
        app.element("chatlist.chip.all").tap()
        app.element("chatlist.row.chat-sam").tap()
        XCTAssertTrue(app.element("chat.header").waitToExist())
        let encryptedText = app.staticTexts.matching(NSPredicate(format: "label CONTAINS[c] 'encrypted'"))
        XCTAssertEqual(encryptedText.count, 0)
        app.element("chat.header").tap()
        let info = app.element("chatinfo.encryption")
        XCTAssertTrue(info.waitToExist())
        XCTAssertEqual(info.label, "Not end-to-end encrypted: the server admin can read this chat")
    }

    func testVerifyShowsSafetyNumber() {
        let app = XCUIApplication.launched()
        app.element("chatlist.chip.all").tap()
        app.element("chatlist.row.chat-sam").tap()
        XCTAssertTrue(app.element("chat.header").waitToExist())
        app.element("chat.header").tap()
        XCTAssertTrue(app.element("chatinfo.encryption").waitToExist())
        app.buttons["Verify"].tap()
        let groups = app.staticTexts.matching(NSPredicate(format: "identifier BEGINSWITH 'verify.group.'"))
        XCTAssertTrue(app.element("verify.group.0").waitToExist())
        XCTAssertEqual(groups.count, 12)

        let toggle = app.switches["verify.toggle"]
        XCTAssertTrue(toggle.waitToExist())
        XCTAssertEqual(toggle.value as? String, "0")
        // The switch sits at the trailing edge of its row.
        toggle.coordinate(withNormalizedOffset: CGVector(dx: 0.9, dy: 0.5)).tap()
        XCTAssertEqual(app.switches["verify.toggle"].value as? String, "1")

        app.buttons["Done"].tap()
        XCTAssertTrue(app.element("chatinfo.verified").waitToExist())
        app.buttons["Verify"].tap()
        XCTAssertTrue(app.switches["verify.toggle"].waitToExist())
        XCTAssertEqual(app.switches["verify.toggle"].value as? String, "1")
    }

    func testAcceptRequest() {
        let app = XCUIApplication.launched()
        app.element("chatlist.requests").tap()
        app.element("requests.row.chat-stranger1").tap()
        app.element("requests.accept").tap()
        XCTAssertTrue(app.element("chat.composer.field").waitToExist())
        app.navigationBars.buttons.element(boundBy: 0).tap()
        app.navigationBars.buttons.element(boundBy: 0).tap()
        XCTAssertTrue(app.element("chatlist.row.chat-stranger1").waitToExist())
        XCTAssertFalse(app.element("chatlist.requests").exists)
    }

    func testAddContactByUsername() {
        let app = XCUIApplication.launched()
        app.tab("Contacts").tap()
        app.element("contacts.add").tap()
        let field = app.textFields["addcontact.field"]
        XCTAssertTrue(field.waitToExist())
        field.tap()
        field.typeText("neha")
        app.element("addcontact.submit").tap()
        XCTAssertTrue(app.element("contacts.row.neha").scrollToExist(in: app))
    }

    /// The Family sample group opens with an "Unread messages" marker; scrolling up through its poll, file and picture
    /// rows must leave the app answering.
    func testScrollingUpInAGroupWithUnreadMarkerKeepsTheAppResponsive() {
        let app = XCUIApplication.launched(extra: ["-sampleMemberGroup"])
        XCTAssertTrue(app.element("chatlist.row.g:sample-family").waitForExistence(timeout: 10))
        app.element("chatlist.row.g:sample-family").tap()
        XCTAssertTrue(app.element("chat.composer.field").waitForExistence(timeout: 8))
        app.swipeDown()
        app.swipeDown()
        let header = app.element("chat.header")
        XCTAssertTrue(header.waitForExistence(timeout: 10), "The app stopped answering after scrolling up")
        header.tap()
        XCTAssertTrue(app.element("groupinfo.name").waitForExistence(timeout: 10))
    }
}
