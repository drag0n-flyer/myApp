import XCTest

/// Numbers and attaches the pictures of a screenshot tour (`tour-<nn>-<screen>`). The tours are for pictures, not
/// assertions: a stop whose element is missing is skipped and the tour goes on.
@MainActor
final class TourRecorder {
    private let test: XCTestCase
    private(set) var count: Int

    /// `first` keeps the numbers of several tests in one run apart (a test starts at its own hundred).
    init(_ test: XCTestCase, first: Int = 0) {
        self.test = test
        count = first
    }

    /// True only on a round that harvests pictures: CI keeps the result bundle of a failed run, so the tour then ends with
    /// one deliberate failure (`finish`). The commit that stays on main sets this to false.
    static let keepPictures = false

    /// Call at the end of a tour.
    func finish() {
        if Self.keepPictures { XCTFail("Deliberate failure so CI keeps the tour pictures; remove before the last commit.") }
    }

    func attach(_ screenshot: XCUIScreenshot, as screen: String) {
        count += 1
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = String(format: "tour-%02d-%@", count, screen)
        attachment.lifetime = .keepAlways
        test.add(attachment)
    }
}

/// Taps (iPhone) or clicks (Mac) the element once it exists; false, with a log line, when it does not show up.
@MainActor
@discardableResult
func tourTap(_ element: XCUIElement, timeout: TimeInterval = 8) -> Bool {
    guard element.waitForExistence(timeout: timeout) else { print("Tour: skipped, missing \(element)"); return false }
    #if os(macOS)
    element.click()
    #else
    element.tap()
    #endif
    return true
}
