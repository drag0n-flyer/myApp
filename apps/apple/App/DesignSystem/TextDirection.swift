import SwiftUI

/// The reading direction a piece of text asks for, taken from its first letter. A line of English inside a right-to-left
/// screen (or Arabic inside a left-to-right one) is then laid out as one run, so the time, the sender's name and the
/// punctuation stay where the reader expects them.
enum TextDirection {
    static func of(_ text: String) -> LayoutDirection? {
        for scalar in text.unicodeScalars where scalar.properties.isAlphabetic {
            let v = scalar.value
            let rtl = (0x0590...0x08FF).contains(v) || (0xFB1D...0xFDFF).contains(v) || (0xFE70...0xFEFF).contains(v)
            return rtl ? .rightToLeft : .leftToRight
        }
        return nil
    }
}

extension View {
    /// Lays the view out in the direction of `text`'s first letter; unchanged when it has no letters.
    @ViewBuilder func readingDirection(of text: String) -> some View {
        if let direction = TextDirection.of(text) {
            environment(\.layoutDirection, direction)
        } else {
            self
        }
    }
}
