import Foundation

/// What a Mac drop on a conversation, or a paste into the composer, turns into. The app reads the files and hands
/// them to the same paths as the Attach menu: photos and videos open the preview, other files are sent as files.
public enum DropImport {
    public enum Kind: Equatable, Sendable { case photo, video, file }

    public struct Item: Equatable, Sendable {
        public var kind: Kind
        public var bytes: Int64
        public init(kind: Kind, bytes: Int64) {
            self.kind = kind
            self.bytes = bytes
        }
    }

    /// Indices into the dropped items: `media` go to the preview, `files` are sent as files. A video over the limit
    /// is left out and flagged; nothing past `SendPlan.maxItems` of either list is taken.
    public struct Outcome: Equatable, Sendable {
        public var media: [Int]
        public var files: [Int]
        public var videoTooBig: Bool
        public init(media: [Int], files: [Int], videoTooBig: Bool) {
            self.media = media
            self.files = files
            self.videoTooBig = videoTooBig
        }
    }

    private static let photoExtensions: Set<String> = ["jpg", "jpeg", "png", "gif", "heic", "heif", "webp", "tif", "tiff", "bmp"]
    private static let videoExtensions: Set<String> = ["mov", "mp4", "m4v"]

    public static func kind(forExtension ext: String) -> Kind {
        let lower = ext.lowercased()
        if photoExtensions.contains(lower) { return .photo }
        if videoExtensions.contains(lower) { return .video }
        return .file
    }

    public static func plan(_ items: [Item], limitBytes: Int64) -> Outcome {
        var out = Outcome(media: [], files: [], videoTooBig: false)
        for (index, item) in items.enumerated() {
            switch item.kind {
            case .photo, .video:
                if item.kind == .video, item.bytes > limitBytes { out.videoTooBig = true; continue }
                if out.media.count < SendPlan.maxItems { out.media.append(index) }
            case .file:
                if out.files.count < SendPlan.maxItems { out.files.append(index) }
            }
        }
        return out
    }

    /// The file extension for picture bytes that arrive without a name (a dragged or pasted picture).
    public static func imageExtension(header: [UInt8]) -> String {
        if header.starts(with: [0x89, 0x50, 0x4E, 0x47]) { return "png" }
        if header.starts(with: [0xFF, 0xD8, 0xFF]) { return "jpg" }
        if header.starts(with: [0x47, 0x49, 0x46]) { return "gif" }
        if header.starts(with: [0x49, 0x49, 0x2A, 0x00]) || header.starts(with: [0x4D, 0x4D, 0x00, 0x2A]) { return "tiff" }
        return "png"
    }

    public enum PasteChoice: Equatable, Sendable { case files, image, text }

    /// Cmd-V in the composer: copied files win, then a picture that comes with no text. Anything else pastes as text,
    /// so a cell copied from a spreadsheet (a picture and text together) stays text.
    public static func pasteChoice(hasFiles: Bool, hasImage: Bool, hasText: Bool) -> PasteChoice {
        if hasFiles { return .files }
        if hasImage, !hasText { return .image }
        return .text
    }
}
