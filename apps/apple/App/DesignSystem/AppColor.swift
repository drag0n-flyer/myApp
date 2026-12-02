import SwiftUI

/// Shared colour tokens from the messenger UI brief. Each is a colour set in
/// Assets.xcassets with light and dark values.
enum AppColor {
    /// Primary buttons, links, unread badge, selected tab, send button. The `AccentColor` set (also the global accent).
    static let accent = Color.accentColor
    /// Selected chip, selected nav indicator, selected row on Mac.
    static let accentContainer = Color("AccentContainer")
    /// Text and icons on `accentContainer`.
    static let onAccentContainer = Color("OnAccentContainer")
    /// Bars, search field, grouped rows, cards.
    static let surfaceRaised = Color("SurfaceRaised")
    /// Chat screen background (flat colour).
    static let chatWallpaper = Color("ChatWallpaper")
    /// Incoming message bubble.
    static let bubbleIn = Color("BubbleIn")
    /// Outgoing message bubble.
    static let bubbleOut = Color("BubbleOut")
    /// Previews, times, subtitles.
    static let textSecondary = Color("TextSecondary")
    /// Hairlines only.
    static let divider = Color("Divider")
    /// Read ticks.
    static let tickRead = Color("TickRead")
    /// Missed call, delete, errors.
    static let danger = Color("Danger")
}
