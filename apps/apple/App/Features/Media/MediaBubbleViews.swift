import AppCore
import SwiftUI

/// Photo or file inside a bubble, for every state of `MediaBubbleState`.
struct MediaBubbleView: View {
    @ScaledMetric(relativeTo: .body) private var scaledMediaWidth: CGFloat = 220
    /// Never wider than a bubble can be, even at the largest text size.
    private var mediaWidth: CGFloat { min(scaledMediaWidth, 250) }
    @ScaledMetric(relativeTo: .body) private var scaledMediaHeight: CGFloat = 160
    private var mediaHeight: CGFloat { min(scaledMediaHeight, 182) }
    let isPhoto: Bool
    /// A video (sent as a file): shows its first frame, a play glyph and the length.
    var isVideo = false
    /// How much of an outgoing attachment is uploaded; nil when nothing is uploading.
    var uploadProgress: Double?
    var cancelUpload: () -> Void = {}
    /// The cleaned name for a file; nil for a photo.
    let name: String?
    let bytes: Int64
    let state: MediaBubbleState
    let messageID: String
    var canDownload = true
    let download: () -> Void
    let open: (URL) -> Void

    /// Photos and videos are pictures; files are a row.
    private var isVisual: Bool { isPhoto || isVideo }

    private var label: String {
        if isVideo { return String(localized: "Video · \(DataFormat.size(bytes: bytes))") }
        return isPhoto ? String(localized: "Photo · \(DataFormat.size(bytes: bytes))") : "\(name ?? MediaFileName.fallback) · \(DataFormat.size(bytes: bytes))"
    }

    var body: some View {
        states
            .overlay(alignment: isVisual ? .center : .trailing) {
                if let uploadProgress {
                    UploadRing(fraction: uploadProgress, messageID: messageID, cancel: cancelUpload)
                }
            }
    }

    @ViewBuilder
    private var states: some View {
        switch state {
        case .ready(let url):
            Button { open(url) } label: {
                if isVideo {
                    VideoThumbnail(url: url)
                } else if isPhoto {
                    PhotoThumbnail(url: url)
                } else {
                    fileRow(symbol: "doc.fill", detail: DataFormat.size(bytes: bytes))
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(isVideo ? String(localized: "Play video") : label))
            .accessibilityHint(Text("Opens it"))
            .mediaZoomSource(id: messageID)
            .accessibilityIdentifier("chat.media.open.\(messageID)")
        case .notDownloaded where !canDownload && !isVisual:
            fileRow(symbol: "doc.fill", detail: DataFormat.size(bytes: bytes))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(label))
                .accessibilityIdentifier("chat.media.placeholder.\(messageID)")
        case .notDownloaded where !canDownload:
            // Nothing to fetch (sample data): a plain placeholder with the size, not a button.
            Rectangle()
                .fill(Color.secondary.opacity(0.25))
                .frame(width: mediaWidth, height: isVisual ? mediaHeight : 80)
                .overlay {
                    VStack(spacing: 6) {
                        Image(systemName: isVideo ? "video" : isPhoto ? "photo" : "doc.fill").font(.title)
                        Text(label).font(.caption.weight(.semibold))
                    }
                    .foregroundStyle(.secondary)
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(label))
                .accessibilityIdentifier("chat.media.placeholder.\(messageID)")
        case .notDownloaded where !isVisual:
            Button(action: download) { fileRow(symbol: "arrow.down", detail: DataFormat.size(bytes: bytes), filled: true) }
                .buttonStyle(.plain)
                .accessibilityLabel(Text("Download"))
                .accessibilityValue(Text(label))
                .accessibilityIdentifier("chat.media.download.\(messageID)")
        case .notDownloaded:
            placeholder {
                Image(systemName: "arrow.down")
                    .font(.headline)
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(.black.opacity(0.35)))
                Text(label).font(.caption.weight(.semibold))
            }
            .accessibilityLabel(Text("Download"))
            .accessibilityValue(Text(label))
            .accessibilityIdentifier("chat.media.download.\(messageID)")
        case .downloading(let fraction):
            VStack(spacing: 6) {
                ProgressView(value: fraction).frame(width: 120)
                Text(label).font(.caption.weight(.semibold))
            }
            .frame(width: mediaWidth, height: isVisual ? mediaHeight : nil)
            .background(isVisual ? Color.secondary.opacity(0.2) : Color.clear)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(label))
            .accessibilityValue(Text(fraction, format: .percent.precision(.fractionLength(0))))
            .accessibilityIdentifier("chat.media.progress.\(messageID)")
        case .failed where !isVisual:
            Button(action: download) { fileRow(symbol: "exclamationmark.arrow.triangle.2.circlepath", detail: String(localized: "Couldn't download"), filled: true) }
                .buttonStyle(.plain)
                .accessibilityLabel(Text("Couldn't download"))
                .accessibilityHint(Text("Downloads it again"))
                .accessibilityIdentifier("chat.media.retry.\(messageID)")
        case .failed:
            placeholder {
                Image(systemName: "exclamationmark.arrow.triangle.2.circlepath")
                    .font(.headline)
                    .frame(width: 38, height: 38)
                    .background(Circle().fill(.black.opacity(0.35)))
                Text("Couldn't download").font(.caption.weight(.semibold))
                Text("Try again").font(.caption).underline()
            }
            .accessibilityLabel(Text("Couldn't download"))
            .accessibilityHint(Text("Downloads it again"))
            .accessibilityIdentifier("chat.media.retry.\(messageID)")
        }
    }

    /// A file: a round icon, the name and the size or state under it.
    private func fileRow(symbol: String, detail: String, filled: Bool = false) -> some View {
        HStack(spacing: 10) {
            Image(systemName: symbol)
                .font(.title3)
                .foregroundStyle(filled ? Color.white : AppColor.accent)
                .frame(width: 44, height: 44)
                .background(Circle().fill(filled ? AppColor.accent : AppColor.accentContainer))
            VStack(alignment: .leading, spacing: 1) {
                Text(name ?? MediaFileName.fallback).font(.body).lineLimit(2).multilineTextAlignment(.leading)
                Text(detail).font(.caption).foregroundStyle(AppColor.textSecondary)
            }
            Spacer(minLength: 0)
        }
        .frame(minWidth: 200, maxWidth: mediaWidth + 40, alignment: .leading)
        .contentShape(Rectangle())
    }

    /// A blurred grey block with centred content that starts the download when tapped.
    private func placeholder<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        Button(action: download) {
            Rectangle()
                .fill(LinearGradient(colors: [.gray.opacity(0.5), .gray.opacity(0.3)], startPoint: .top, endPoint: .bottom))
                .frame(width: mediaWidth, height: isVisual ? mediaHeight : 80)
                .overlay {
                    VStack(spacing: 6) { content() }
                        .foregroundStyle(.white)
                        .padding(6)
                }
        }
        .buttonStyle(.plain)
    }
}

/// The progress ring of an outgoing attachment, with the Cancel control in its middle.
struct UploadRing: View {
    let fraction: Double
    let messageID: String
    let cancel: () -> Void

    var body: some View {
        Button(action: cancel) {
            ZStack {
                Circle().fill(.black.opacity(0.45))
                Circle().stroke(.white.opacity(0.3), lineWidth: 3).padding(5)
                Circle()
                    .trim(from: 0, to: max(VoiceSelection.clamp(fraction), 0.03))
                    .stroke(.white, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .padding(5)
                Image(systemName: "xmark").font(.caption.weight(.bold)).foregroundStyle(.white)
            }
            .frame(width: 44, height: 44)
            .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .padding(4)
        .accessibilityLabel(Text("Cancel upload"))
        .accessibilityValue(Text(VoiceSelection.clamp(fraction), format: .percent.precision(.fractionLength(0))))
        .accessibilityIdentifier("chat.upload.cancel.\(messageID)")
    }
}

/// A voice message: play or pause, progress and elapsed time while it plays, and the download states.
struct VoiceMessageView: View {
    let messageID: String
    let duration: Double
    let isMine: Bool
    let state: MediaBubbleState
    let player: VoicePlayer?
    var canDownload = true
    let download: () -> Void

    private var isCurrent: Bool { player?.playingMessageID == messageID }
    private var progress: Double { isCurrent ? (player?.progress ?? 0) : 0 }
    private var clockLabel: String {
        isCurrent ? VoiceSelection.elapsedText(progress: progress, duration: duration) : Message.clockText(duration)
    }
    private var failedToPlay: Bool { player?.failedMessageIDs.contains(messageID) == true }

    var body: some View {
        HStack(spacing: 10) {
            button
            if failedToPlay || state == .failed {
                Text("Couldn't download").font(.caption)
            } else {
                VStack(alignment: .leading, spacing: 4) {
                    VoiceWaveform(seed: messageID, progress: progress)
                    Text(clockLabel)
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(AppColor.textSecondary)
                        .contentTransition(.numericText())
                        .motion(Motion.quick, value: clockLabel)
                        .accessibilityHidden(true)
                }
                // Always there (not only while playing): 1×, 1.5×, 2×, kept for the next note.
                if let player {
                    Button { player.cycleRate() } label: {
                        Text(verbatim: player.rateText)
                            .font(.caption.weight(.semibold).monospacedDigit())
                            .padding(.horizontal, 7)
                            .padding(.vertical, 3)
                            .background(Capsule().fill(AppColor.accentContainer))
                            .foregroundStyle(AppColor.onAccentContainer)
                            .frame(minWidth: 44, minHeight: 44)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(Text("Playback speed"))
                    .accessibilityValue(Text(verbatim: player.rateText))
                    .accessibilityHint(Text("Changes how fast voice messages play"))
                    .accessibilityIdentifier("chat.voice.speed.\(messageID)")
                }
            }
        }
        .frame(minWidth: 210, alignment: .leading)
    }

    @ViewBuilder
    private var button: some View {
        switch state {
        case .ready(let url):
            Button {
                player?.toggle(messageID: messageID, url: url, isMine: isMine)
            } label: {
                circle(systemName: player?.isPlaying(messageID) == true ? "pause.fill" : "play.fill")
            }
            .buttonStyle(.plain)
            .accessibilityLabel(player?.isPlaying(messageID) == true ? Text("Pause") : Text("Play voice message"))
            .accessibilityValue(Text(Message.clockText(duration)))
            .modifier(CallHint(active: player?.callActive == true))
            .accessibilityIdentifier("chat.voice.play.\(messageID)")
        case .notDownloaded where !canDownload:
            circle(systemName: "play.fill")
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text("Play voice message"))
                .accessibilityValue(Text(Message.clockText(duration)))
        case .notDownloaded, .failed:
            Button(action: download) { circle(systemName: state == .failed ? "arrow.clockwise" : "arrow.down", fill: AppColor.textSecondary) }
                .buttonStyle(.plain)
                .accessibilityLabel(state == .failed ? Text("Try again") : Text("Download"))
                .accessibilityValue(Text(Message.clockText(duration)))
                .accessibilityIdentifier("chat.voice.download.\(messageID)")
        case .downloading(let fraction):
            ProgressView(value: fraction)
                .progressViewStyle(.circular)
                .frame(width: 38, height: 38)
                .accessibilityLabel(Text("Voice message, \(Message.clockText(duration))"))
                .accessibilityValue(Text(fraction, format: .percent.precision(.fractionLength(0))))
        }
    }

    private func circle(systemName: String, fill: Color = AppColor.accent) -> some View {
        Image(systemName: systemName)
            .font(.body)
            .contentTransition(.symbolEffect(.replace))
            .motion(Motion.quick, value: systemName)
            .frame(width: 38, height: 38)
            .background(Circle().fill(fill))
            .foregroundStyle(.white)
    }
}

/// The bars of a voice message: the played part in the accent colour, the rest faint. There is no waveform in
/// the file, so the heights come from the message id with the same rule as Android (same message, same bars).
private struct VoiceWaveform: View {
    let seed: String
    let progress: Double

    private static let count = 36

    /// Bar heights from 0.2 to 1.0: Java's String hash, then the same linear generator as Android.
    static func shape(seed: String) -> [CGFloat] {
        var hash: UInt32 = 0
        for unit in seed.utf16 { hash = hash &* 31 &+ UInt32(unit) }
        var h = UInt64(hash)
        var out: [CGFloat] = []
        for _ in 0..<count {
            h = (h &* 1103515245 &+ 12345) & 0x7FFFFFFF
            let f = Double((h >> 8) % 100) / 100
            out.append(CGFloat(0.2 + 0.8 * f))
        }
        return out
    }

    private var played: Int {
        let clamped = min(max(progress, 0), 1)
        return Int((clamped * Double(Self.count) + 0.5).rounded(.down))
    }

    var body: some View {
        let heights = Self.shape(seed: seed)
        let playedCount = played
        HStack(spacing: 2) {
            ForEach(0..<Self.count, id: \.self) { index in
                Capsule()
                    .fill(index < playedCount ? AppColor.accent : AppColor.textSecondary.opacity(0.4))
                    .frame(minWidth: 1, maxWidth: 3)
                    .frame(height: 22 * heights[index])
            }
        }
        .frame(height: 22)
        .motion(Motion.quick, value: playedCount)
        .accessibilityHidden(true)
    }
}

/// While a call is on the play button is dimmed and says why; otherwise it carries no hint at all.
private struct CallHint: ViewModifier {
    let active: Bool

    func body(content: Content) -> some View {
        if active {
            content.opacity(0.5).accessibilityHint(Text("You can play this after the call."))
        } else {
            content
        }
    }
}
