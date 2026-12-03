import XCTest

/// Photo bubbles on sample data. The sample photo is a drawn picture already on the device: the bubble opens it and
/// there is never a Download button.
@MainActor
final class ChatMediaTests: XCTestCase {
    override func setUp() { continueAfterFailure = false }

    func testSamplePhotoBubbleShowsThePictureAndTappingItDoesNotCrash() {
        let app = XCUIApplication.launched()
        app.element("chatlist.row.chat-riya").tap()
        XCTAssertTrue(app.element("chat.header").waitToExist())

        let photo = app.descendants(matching: .any)
            .matching(NSPredicate(format: "identifier BEGINSWITH 'chat.media.open.'")).firstMatch
        var swipes = 0
        while !photo.exists, swipes < 6 {
            app.swipeDown()
            swipes += 1
        }
        XCTAssertTrue(photo.waitToExist(), "A sample photo shows its picture")
        XCTAssertTrue(photo.label.hasPrefix("Photo"))
        XCTAssertFalse(app.buttons.matching(NSPredicate(format: "identifier BEGINSWITH 'chat.media.download.'")).firstMatch.exists,
                       "Nothing to download with sample data")
        photo.tap()
        // The app stays up (the picture opens in the viewer).
        XCTAssertEqual(app.state, .runningForeground)
    }
}
