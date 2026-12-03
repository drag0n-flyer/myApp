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

    /// Indices into the dropped items: `media` go to the preview, `files` are sent as files. If any item is over the
    /// size limit the whole drop is refused before anything is copied: `oversize` names the first such item's kind and
    /// both lists are empty. Nothing past `SendPlan.maxItems` of either list is taken.
    public struct Outcome: Equatable, Sendable {
        public var media: [Int]
        public var files: [Int]
        public var oversize: Kind?
        public init(media: [Int], files: [Int], oversize: Kind?) {
            self.media = media
            self.files = files
            self.oversize = oversize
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
        if let big = items.first(where: { $0.bytes > limitBytes }) {
            return Outcome(media: [], files: [], oversize: big.kind)
        }
        var out = Outcome(media: [], files: [], oversize: nil)
        for (index, item) in items.enumerated() {
            switch item.kind {
            case .photo, .video:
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

    private static let fileTypes: Set<String> = ["public.file-url"]
    private static let promiseTypes: Set<String> = [
        "com.apple.pasteboard.promised-file-url",
        "com.apple.pasteboard.promised-file-content-type",
        "com.apple.NSFilePromiseItemMetaData",
    ]
    private static let imageTypes: Set<String> = [
        "public.image", "public.png", "public.jpeg", "public.tiff", "public.heic", "public.heif", "com.compuserve.gif",
        "org.webmproject.webp",
    ]

    /// Whether a dragged item is a real file or picture: a file URL, a promised file (Photos, Mail) or picture data.
    /// Plain text and web links also conform to `public.item`, so they are never taken as files.
    public static func accepts(typeIdentifiers: [String]) -> Bool {
        typeIdentifiers.contains { fileTypes.contains($0) || promiseTypes.contains($0) || imageTypes.contains($0) }
    }

    /// The positions of the dragged items that are taken; the rest are left alone.
    public static func acceptedIndices(_ typeIdentifiersPerItem: [[String]]) -> [Int] {
        typeIdentifiersPerItem.indices.filter { accepts(typeIdentifiers: typeIdentifiersPerItem[$0]) }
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

/// A menu command aimed at one chat (Delete Chat, Mark as Unread). Every window sees the request; only the key window
/// whose open chat is the one the command checked may act.
public struct ChatCommandRequest: Equatable, Sendable {
    public let serial: Int
    public let chatID: String

    public init(serial: Int, chatID: String) {
        self.serial = serial
        self.chatID = chatID
    }

    public func isFor(selectedChatID: String?, isKeyWindow: Bool) -> Bool {
        isKeyWindow && selectedChatID == chatID
    }
}

/// Whether Cmd-V may attach files: only in the window that owns the composer, while it is the key window with no
/// sheet over it and the keyboard in the composer's own field.
public enum PasteGate {
    public static func allows(sameWindow: Bool, windowIsKey: Bool, hasSheet: Bool, composerHasKeyboard: Bool) -> Bool {
        sameWindow && windowIsKey && !hasSheet && composerHasKeyboard
    }
}
