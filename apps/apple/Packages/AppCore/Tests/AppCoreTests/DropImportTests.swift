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
    #expect(plan == DropImport.Outcome(media: [0, 2], files: [1, 3], videoTooBig: false))
}

@Test func videoOverTheLimitIsSkippedAndFlagged() {
    let items = [DropImport.Item(kind: .video, bytes: 101), .init(kind: .photo, bytes: 5), .init(kind: .video, bytes: 100)]
    let plan = DropImport.plan(items, limitBytes: 100)
    #expect(plan.media == [1, 2])
    #expect(plan.videoTooBig)
}

@Test func nothingBeyondTheItemLimitIsAccepted() {
    let many = Array(repeating: DropImport.Item(kind: .photo, bytes: 1), count: SendPlan.maxItems + 3)
    #expect(DropImport.plan(many, limitBytes: 100).media.count == SendPlan.maxItems)
    let files = Array(repeating: DropImport.Item(kind: .file, bytes: 1), count: SendPlan.maxItems + 3)
    #expect(DropImport.plan(files, limitBytes: 100).files.count == SendPlan.maxItems)
    #expect(DropImport.plan([], limitBytes: 100) == DropImport.Outcome(media: [], files: [], videoTooBig: false))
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
