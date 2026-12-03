import CoreGraphics
import Foundation
import ImageIO
import UniformTypeIdentifiers

/// The one picture sample mode shows in every photo message: a drawn landscape (sky, sun, hills), written once to the
/// temporary folder as a JPEG. Sample data only; a signed-in account never calls it.
enum SamplePicture {
    static func fileURL() -> URL? {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("sample-picture.jpg")
        if let size = try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize, size > 0 { return url }
        guard let image = draw(), let destination = CGImageDestinationCreateWithURL(url as CFURL, UTType.jpeg.identifier as CFString, 1, nil) else { return nil }
        CGImageDestinationAddImage(destination, image, [kCGImageDestinationLossyCompressionQuality: 0.85] as CFDictionary)
        return CGImageDestinationFinalize(destination) ? url : nil
    }

    private static func draw() -> CGImage? {
        let width = 960, height = 720
        let space = CGColorSpaceCreateDeviceRGB()
        guard let context = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0, space: space,
                                      bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else { return nil }
        let w = CGFloat(width), h = CGFloat(height)
        // Sky: warm orange at the horizon to deep blue at the top (the context's origin is bottom-left).
        let sky = [CGColor(red: 0.98, green: 0.72, blue: 0.45, alpha: 1), CGColor(red: 0.95, green: 0.50, blue: 0.40, alpha: 1),
                   CGColor(red: 0.30, green: 0.35, blue: 0.62, alpha: 1)] as CFArray
        if let gradient = CGGradient(colorsSpace: space, colors: sky, locations: [0, 0.45, 1]) {
            context.drawLinearGradient(gradient, start: CGPoint(x: 0, y: h * 0.35), end: CGPoint(x: 0, y: h),
                                       options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
        }
        // Sun with a soft halo.
        for (radius, alpha) in [(150.0, 0.18), (105.0, 0.30), (70.0, 1.0)] as [(CGFloat, CGFloat)] {
            context.setFillColor(CGColor(red: 1, green: 0.93, blue: 0.70, alpha: alpha))
            context.fillEllipse(in: CGRect(x: w * 0.68 - radius, y: h * 0.52 - radius, width: radius * 2, height: radius * 2))
        }
        // Three layers of hills, lighter to darker.
        let hills: [(CGFloat, CGFloat, CGColor)] = [
            (0.34, 0.07, CGColor(red: 0.45, green: 0.38, blue: 0.55, alpha: 1)),
            (0.25, 0.09, CGColor(red: 0.22, green: 0.36, blue: 0.40, alpha: 1)),
            (0.14, 0.06, CGColor(red: 0.08, green: 0.24, blue: 0.22, alpha: 1)),
        ]
        for (index, hill) in hills.enumerated() {
            let path = CGMutablePath()
            path.move(to: CGPoint(x: 0, y: 0))
            var x: CGFloat = 0
            while x <= w {
                let wave = sin(x / w * (3.0 + CGFloat(index)) * CGFloat.pi + CGFloat(index) * 1.3)
                path.addLine(to: CGPoint(x: x, y: h * hill.0 + wave * h * hill.1))
                x += 8
            }
            path.addLine(to: CGPoint(x: w, y: 0))
            path.closeSubpath()
            context.addPath(path)
            context.setFillColor(hill.2)
            context.fillPath()
        }
        return context.makeImage()
    }
}
