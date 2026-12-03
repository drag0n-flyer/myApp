import Testing
@testable import AppCore

@Test func extensionsDecidePhotoVideoOrFile() {
    #expect(DropImport.kind(forExtension: "JPG") == .photo)
    #expect(DropImport.kind(forExtension: "heic") == .photo)
    #expect(DropImport.kind(forExtension: "png") == .photo)
    #expect(DropImport.kind(forExtension: "mov") == .video)
    #expect(DropImport.kind(forExtension: "MP4") == .video)
    #expect(DropImport.kind(forExtension: "pdf") == .file)
    #expect(DropImport.kind(forExtension: "") == .file)
}

@Test func mixedDropSplitsIntoMediaAndFilesInOrder() {
    let items = [DropImport.Item(kind: .photo, bytes: 10), .init(kind: .file, bytes: 20),
                 .init(kind: .video, bytes: 30), .init(kind: .file, bytes: 40)]
    let plan = DropImport.plan(items, limitBytes: 100)
    #expect(plan == DropImport.Outcome(media: [0, 2], files: [1, 3], oversize: nil))
}

@Test func anyItemOverTheLimitRefusesTheWholeDropBeforeCopying() {
    let video = DropImport.plan([.init(kind: .video, bytes: 101), .init(kind: .photo, bytes: 5)], limitBytes: 100)
    #expect(video == DropImport.Outcome(media: [], files: [], oversize: .video))
    let file = DropImport.plan([.init(kind: .photo, bytes: 5), .init(kind: .file, bytes: 101)], limitBytes: 100)
    #expect(file == DropImport.Outcome(media: [], files: [], oversize: .file))
    let photo = DropImport.plan([.init(kind: .photo, bytes: 101)], limitBytes: 100)
    #expect(photo.oversize == .photo)
    let atLimit = DropImport.plan([.init(kind: .video, bytes: 100)], limitBytes: 100)
    #expect(atLimit.media == [0] && atLimit.oversize == nil)
}

@Test func nothingBeyondTheItemLimitIsAccepted() {
    let many = Array(repeating: DropImport.Item(kind: .photo, bytes: 1), count: SendPlan.maxItems + 3)
    #expect(DropImport.plan(many, limitBytes: 100).media.count == SendPlan.maxItems)
    let files = Array(repeating: DropImport.Item(kind: .file, bytes: 1), count: SendPlan.maxItems + 3)
    #expect(DropImport.plan(files, limitBytes: 100).files.count == SendPlan.maxItems)
    #expect(DropImport.plan([], limitBytes: 100) == DropImport.Outcome(media: [], files: [], oversize: nil))
}

@Test func imageBytesGiveTheirExtension() {
    #expect(DropImport.imageExtension(header: [0x89, 0x50, 0x4E, 0x47, 0x0D]) == "png")
    #expect(DropImport.imageExtension(header: [0xFF, 0xD8, 0xFF, 0xE0]) == "jpg")
    #expect(DropImport.imageExtension(header: [0x47, 0x49, 0x46, 0x38]) == "gif")
    #expect(DropImport.imageExtension(header: [0x49, 0x49, 0x2A, 0x00]) == "tiff")
    #expect(DropImport.imageExtension(header: [0x4D, 0x4D, 0x00, 0x2A]) == "tiff")
    #expect(DropImport.imageExtension(header: []) == "png")
}

@Test func pasteTakesFilesThenPicturesAndLeavesTextAlone() {
    #expect(DropImport.pasteChoice(hasFiles: true, hasImage: true, hasText: true) == .files)
    #expect(DropImport.pasteChoice(hasFiles: false, hasImage: true, hasText: false) == .image)
    #expect(DropImport.pasteChoice(hasFiles: false, hasImage: true, hasText: true) == .text)
    #expect(DropImport.pasteChoice(hasFiles: false, hasImage: false, hasText: true) == .text)
    #expect(DropImport.pasteChoice(hasFiles: false, hasImage: false, hasText: false) == .text)
}

@Test func aChatCommandIsActedOnOnlyByTheKeyWindowShowingThatChat() {
    let request = ChatCommandRequest(serial: 1, chatID: "a")
    #expect(request.isFor(selectedChatID: "a", isKeyWindow: true))
    #expect(!request.isFor(selectedChatID: "a", isKeyWindow: false))
    #expect(!request.isFor(selectedChatID: "b", isKeyWindow: true))
    #expect(!request.isFor(selectedChatID: nil, isKeyWindow: true))
}

@Test func pasteNeedsTheSameKeyWindowNoSheetAndTheComposerField() {
    #expect(PasteGate.allows(sameWindow: true, windowIsKey: true, hasSheet: false, composerHasKeyboard: true))
    #expect(!PasteGate.allows(sameWindow: false, windowIsKey: true, hasSheet: false, composerHasKeyboard: true))
    #expect(!PasteGate.allows(sameWindow: true, windowIsKey: false, hasSheet: false, composerHasKeyboard: true))
    #expect(!PasteGate.allows(sameWindow: true, windowIsKey: true, hasSheet: true, composerHasKeyboard: true))
    #expect(!PasteGate.allows(sameWindow: true, windowIsKey: true, hasSheet: false, composerHasKeyboard: false))
}

@Test func onlyRealFilesAndPicturesAreAcceptedFromADrag() {
    #expect(DropImport.accepts(typeIdentifiers: ["public.file-url", "public.url", "public.utf8-plain-text"]))
    #expect(DropImport.accepts(typeIdentifiers: ["public.jpeg"]))
    #expect(DropImport.accepts(typeIdentifiers: ["com.apple.pasteboard.promised-file-url"]))
    #expect(DropImport.accepts(typeIdentifiers: ["com.apple.NSFilePromiseItemMetaData", "public.item"]))
    #expect(!DropImport.accepts(typeIdentifiers: ["public.utf8-plain-text", "public.plain-text", "public.item"]))
    #expect(!DropImport.accepts(typeIdentifiers: ["public.url", "public.utf8-plain-text", "public.item"]))
    #expect(!DropImport.accepts(typeIdentifiers: []))
}

@Test func aMixedDropKeepsOnlyTheFilesAndPictures() {
    let drag = [["public.file-url"], ["public.utf8-plain-text"], ["public.png"], ["public.url"],
                ["com.apple.pasteboard.promised-file-url"]]
    #expect(DropImport.acceptedIndices(drag) == [0, 2, 4])
    #expect(DropImport.acceptedIndices([["public.utf8-plain-text"], ["public.url"]]).isEmpty)
}
