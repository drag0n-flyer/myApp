import Foundation

/// The username the Name step suggests from the display name (onboarding v2).
public enum UsernameSuggestion {
    public static let minLength = 3
    public static let maxLength = 32

    /// Transliterates to Latin, lowercases, keeps `a-z 0-9 _`, drops anything before the first letter, cuts
    /// to 32. `nil` when fewer than 3 characters are left (nothing sensible to suggest).
    /// Linux note: the system transliterator (`Any-Latin`) is only used on Apple platforms; elsewhere only
    /// accents are folded, so Cyrillic, Bengali and the like give no suggestion on Linux.
    public static func from(_ name: String) -> String? {
        let latin = transliterate(name).lowercased()
        var out = ""
        for scalar in latin.unicodeScalars {
            let v = scalar.value
            let isLetter = v >= 97 && v <= 122
            let isDigit = v >= 48 && v <= 57
            if isLetter || ((isDigit || v == 95) && !out.isEmpty) { out.unicodeScalars.append(scalar) }
        }
        if out.count > maxLength { out = String(out.prefix(maxLength)) }
        return out.count >= minLength ? out : nil
    }

    /// The same name with two digits on the end, for when the plain one is taken.
    public static func withDigits(_ base: String, _ digits: Int) -> String {
        let n = ((digits % 100) + 100) % 100
        let suffix = n < 10 ? "0\(n)" : "\(n)"
        return String(base.prefix(maxLength - 2)) + suffix
    }

    private static func transliterate(_ s: String) -> String {
        #if canImport(Darwin)
        let latin = s.applyingTransform(.toLatin, reverse: false) ?? s
        return latin.applyingTransform(.stripDiacritics, reverse: false) ?? latin
        #else
        return s.folding(options: .diacriticInsensitive, locale: nil)
        #endif
    }
}
