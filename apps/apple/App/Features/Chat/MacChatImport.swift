import AppCore
import SwiftUI
import UniformTypeIdentifiers
#if os(macOS)
import AppKit
#endif

/// What a drop delivered to the composer: the files it could read, and how many items it could not.
struct DropBatch: Equatable {
    var urls: [URL] = []
    var failed = 0
    var isEmpty: Bool { urls.isEmpty && failed == 0 }
}

extension View {
    /// Mac: files and pictures dropped here are handed to `batch` (the composer attaches them like the Attach menu
    /// does). A highlight shows while a drag is over, unless `highlight` is false. Does nothing on iPhone and iPad.
    @ViewBuilder
    func chatDropTarget(enabled: Bool, highlight: Bool = true, batch: Binding<DropBatch>) -> some View {
        #if os(macOS)
        modifier(ChatDropTarget(enabled: enabled, highlight: highlight, batch: batch))
        #else
        self
        #endif
    }
}

#if os(macOS)
struct ChatDropTarget: ViewModifier {
    let enabled: Bool
    let highlight: Bool
    @Binding var batch: DropBatch
    @State private var targeted = false

    func body(content: Content) -> some View {
        content
            // The conversation also takes promised files (Photos, Mail); the message field itself takes only files and
            // pictures, so text dragged into it still lands as text.
            .onDrop(of: highlight ? [UTType.fileURL, UTType.image, UTType.item] : [UTType.fileURL, UTType.image],
                    isTargeted: $targeted) { providers in
                guard enabled else { return false }
                // Text and web links also conform to `public.item`: only real files, promised files and pictures are taken.
                let wanted = DropImport.acceptedIndices(providers.map { $0.registeredTypeIdentifiers })
                let usable = wanted.map { providers[$0] }
                guard !usable.isEmpty else { return false }
                let deliver: @MainActor (DropBatch) -> Void = { batch = $0 }
                MainActor.assumeIsolated { DropReader.read(usable, finish: deliver) }
                return true
            }
            .overlay {
                if targeted && enabled && highlight {
                    RoundedRectangle(cornerRadius: 12)
                        .strokeBorder(AppColor.accent, lineWidth: 3)
                        .background(AppColor.accent.opacity(0.08), in: RoundedRectangle(cornerRadius: 12))
                        .padding(4)
                        .allowsHitTesting(false)
                        .accessibilityElement()
                        .accessibilityLabel("Drop to send")
                        .accessibilityIdentifier("chat.drop.highlight")
                }
            }
    }
}

/// Turns the dragged items into file URLs: a file is used where it is, a picture that has no file (dragged from a web
/// page) is written to the staging folder first.
@MainActor
final class DropReader {
    private var found: [URL?]
    private var pending: Int
    private let finish: @MainActor (DropBatch) -> Void

    private init(count: Int, finish: @escaping @MainActor (DropBatch) -> Void) {
        found = Array(repeating: nil, count: count)
        pending = count
        self.finish = finish
    }

    static func read(_ providers: [NSItemProvider], finish: @escaping @MainActor (DropBatch) -> Void) {
        let reader = DropReader(count: providers.count, finish: finish)
        for (index, provider) in providers.enumerated() {
            if provider.hasItemConformingToTypeIdentifier(UTType.fileURL.identifier) {
                _ = provider.loadObject(ofClass: URL.self) { url, _ in
                    Task { @MainActor in reader.got(index, url) }
                }
            } else if provider.hasItemConformingToTypeIdentifier(UTType.image.identifier) {
                _ = provider.loadDataRepresentation(forTypeIdentifier: UTType.image.identifier) { data, _ in
                    let staged = data.flatMap { PasteboardImport.stage($0) }
                    Task { @MainActor in reader.got(index, staged) }
                }
            } else if provider.hasItemConformingToTypeIdentifier(UTType.item.identifier) {
                // A file promise (Photos, Mail): the system makes the file for the length of this callback, so it is
                // copied into the staging folder before the callback returns.
                _ = provider.loadFileRepresentation(forTypeIdentifier: UTType.item.identifier) { url, _ in
                    let staged = url.flatMap { PasteboardImport.stageCopy(of: $0) }
                    Task { @MainActor in reader.got(index, staged) }
                }
            } else {
                reader.got(index, nil)
            }
        }
    }

    private func got(_ index: Int, _ url: URL?) {
        found[index] = url
        pending -= 1
        if pending == 0 {
            let urls = found.compactMap { $0 }
            finish(DropBatch(urls: urls, failed: found.count - urls.count))
        }
    }
}

enum PasteboardImport {
    /// Picture bytes into a file in the staging folder, named by what the bytes are.
    nonisolated static func stage(_ data: Data) -> URL? {
        let ext = DropImport.imageExtension(header: Array(data.prefix(4)))
        let folder = MediaPreview.stagingFolder
        let url = folder.appendingPathComponent("pasted-\(UUID().uuidString.lowercased()).\(ext)")
        guard (try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)) != nil,
              (try? data.write(to: url)) != nil else { return nil }
        return url
    }

    /// A promised file, copied into its own folder in staging under its own name (the source goes away after the callback).
    nonisolated static func stageCopy(of source: URL) -> URL? {
        let dir = MediaPreview.stagingFolder.appendingPathComponent(UUID().uuidString.lowercased())
        let dest = dir.appendingPathComponent(source.lastPathComponent)
        do {
            try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            try FileManager.default.copyItem(at: source, to: dest)
            return dest
        } catch { return nil }
    }

    /// What Cmd-V should attach: copied files, or a picture that comes without text. Nil means "paste as text" (the
    /// system does it).
    @MainActor
    static func attachments(_ pasteboard: NSPasteboard = .general) -> [URL]? {
        let files = (pasteboard.readObjects(forClasses: [NSURL.self], options: [.urlReadingFileURLsOnly: true]) as? [URL]) ?? []
        let types = pasteboard.types ?? []
        let hasImage = types.contains(.png) || types.contains(.tiff)
        let hasText = types.contains(.string)
        switch DropImport.pasteChoice(hasFiles: !files.isEmpty, hasImage: hasImage, hasText: hasText) {
        case .files:
            return files
        case .image:
            var data = pasteboard.data(forType: .png)
            if data == nil, let tiff = pasteboard.data(forType: .tiff) {
                data = NSBitmapImageRep(data: tiff)?.representation(using: .png, properties: [:])
            }
            guard let data, let url = stage(data) else { return nil }
            return [url]
        case .text:
            return nil
        }
    }
}

/// Watches Cmd-V while the composer's field has the keyboard. Files or a picture on the pasteboard are handed over and
/// the key is consumed; for text, and for any other window, sheet or field, the key goes on untouched.
@MainActor
final class PasteWatcher {
    /// The window that was key when the composer's field gained the keyboard; nil while it has not.
    private weak var focusWindow: NSWindow?
    private var monitor: Any?

    /// The window the composer lives in (found by `OwnWindow`), not whichever window happens to be key.
    weak var ownWindow: NSWindow?

    func setFocused(_ focused: Bool) {
        focusWindow = focused ? ownWindow : nil
    }
    private var handler: (@MainActor ([URL]) -> Void)?

    func start(_ handler: @escaping @MainActor ([URL]) -> Void) {
        self.handler = handler
        guard monitor == nil else { return }
        monitor = NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] event in
            // Caps Lock and the like are ignored; only Command itself counts.
            let isPaste = event.modifierFlags.intersection([.command, .shift, .option, .control]) == .command
                && event.charactersIgnoringModifiers == "v"
            guard isPaste, let self else { return event }
            let window = event.window
            let consumed = MainActor.assumeIsolated { self.paste(in: window) }
            return consumed ? nil : event
        }
    }

    func stop() {
        if let monitor { NSEvent.removeMonitor(monitor) }
        monitor = nil
        handler = nil
        focusWindow = nil
    }

    private func paste(in window: NSWindow?) -> Bool {
        guard let owner = focusWindow else { return false }
        let allowed = PasteGate.allows(sameWindow: window === owner, windowIsKey: owner.isKeyWindow,
                                       hasSheet: owner.attachedSheet != nil,
                                       composerHasKeyboard: (owner.firstResponder as? NSTextView)?.isFieldEditor == true)
        guard allowed, let urls = PasteboardImport.attachments(), !urls.isEmpty else { return false }
        handler?(urls)
        return true
    }
}

/// Whether the composer has gone away (its chat closed).
@MainActor
final class ImportGuard {
    var closed = false
}

/// Reports the window its view is in.
struct OwnWindow: NSViewRepresentable {
    let onWindow: @MainActor (NSWindow?) -> Void

    final class WindowView: NSView {
        var onWindow: (@MainActor (NSWindow?) -> Void)?
        override func viewDidMoveToWindow() {
            super.viewDidMoveToWindow()
            onWindow?(window)
        }
    }

    func makeNSView(context: Context) -> WindowView {
        let view = WindowView()
        view.onWindow = onWindow
        return view
    }

    func updateNSView(_ view: WindowView, context: Context) {
        view.onWindow = onWindow
    }
}
#endif
