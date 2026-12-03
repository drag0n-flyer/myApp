import AppCore
import SwiftUI
import UniformTypeIdentifiers
#if os(macOS)
import AppKit
#endif

extension View {
    /// Mac: files and pictures dropped on the conversation are handed to `urls` (the composer attaches them like the
    /// Attach menu does). A highlight shows while a drag is over. Does nothing on iPhone and iPad.
    @ViewBuilder
    func chatDropTarget(enabled: Bool, urls: Binding<[URL]>) -> some View {
        #if os(macOS)
        modifier(ChatDropTarget(enabled: enabled, urls: urls))
        #else
        self
        #endif
    }
}

#if os(macOS)
struct ChatDropTarget: ViewModifier {
    let enabled: Bool
    @Binding var urls: [URL]
    @State private var targeted = false

    func body(content: Content) -> some View {
        content
            .onDrop(of: [UTType.fileURL, UTType.image], isTargeted: $targeted) { providers in
                guard enabled else { return false }
                let deliver: @MainActor ([URL]) -> Void = { urls = $0 }
                MainActor.assumeIsolated { DropReader.read(providers, finish: deliver) }
                return true
            }
            .overlay {
                if targeted && enabled {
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
    private let finish: @MainActor ([URL]) -> Void

    private init(count: Int, finish: @escaping @MainActor ([URL]) -> Void) {
        found = Array(repeating: nil, count: count)
        pending = count
        self.finish = finish
    }

    static func read(_ providers: [NSItemProvider], finish: @escaping @MainActor ([URL]) -> Void) {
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
            } else {
                reader.got(index, nil)
            }
        }
    }

    private func got(_ index: Int, _ url: URL?) {
        found[index] = url
        pending -= 1
        if pending == 0 { finish(found.compactMap { $0 }) }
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
/// the key is consumed; for text the key goes on to the field as usual.
@MainActor
final class PasteWatcher {
    var composerFocused = false
    private var monitor: Any?
    private var handler: (@MainActor ([URL]) -> Void)?

    func start(_ handler: @escaping @MainActor ([URL]) -> Void) {
        self.handler = handler
        guard monitor == nil else { return }
        monitor = NSEvent.addLocalMonitorForEvents(matching: .keyDown) { [weak self] event in
            let isPaste = event.modifierFlags.intersection(.deviceIndependentFlagsMask) == .command
                && event.charactersIgnoringModifiers == "v"
            guard isPaste, let self else { return event }
            let consumed = MainActor.assumeIsolated { self.paste() }
            return consumed ? nil : event
        }
    }

    func stop() {
        if let monitor { NSEvent.removeMonitor(monitor) }
        monitor = nil
        handler = nil
    }

    private func paste() -> Bool {
        guard composerFocused, let urls = PasteboardImport.attachments(), !urls.isEmpty else { return false }
        handler?(urls)
        return true
    }
}
#endif
