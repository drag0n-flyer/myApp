import XCTest

@MainActor
final class MacMenuItemsTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    /// File > New Group is always usable and opens the group sheet; Mark as Unread and Delete Chat need an open chat.
    func testMacNewGroupAndChatMenuItems() {
        let app = XCUIApplication.launched()
        XCTAssertTrue(app.element("mac.sidebar.chats").waitToExist())
        XCTAssertFalse(app.menuBars.menuItems["Mark as Unread"].isEnabled)
        XCTAssertFalse(app.menuBars.menuItems["Delete Chat"].isEnabled)
        let newGroup = app.menuBars.menuItems["New Group"]
        XCTAssertTrue(newGroup.waitToExist())
        XCTAssertTrue(newGroup.isEnabled)

        app.element("chatlist.row.chat-riya").click()
        XCTAssertTrue(app.element("chat.composer.field").waitToExist())
        XCTAssertTrue(app.menuBars.menuItems["Mark as Unread"].isEnabled)
        XCTAssertTrue(app.menuBars.menuItems["Delete Chat"].isEnabled)

        newGroup.click()
        XCTAssertTrue(app.sheets.buttons["Cancel"].waitToExist())
    }
}
