import UIKit

/// A short, rising buzz that says "well done": three taps, each stronger than the one before.
@MainActor
enum HappyVibration {
    /// The gap between two taps in milliseconds, and each tap's strength out of 1.
    private static let gapMs = 70
    private static let tapStrengths: [CGFloat] = [0.5, 0.75, 1]

    /// Plays it; a phone that cannot tap stays still.
    static func play() {
        let taps = UIImpactFeedbackGenerator(style: .rigid)
        taps.prepare()
        for (i, strength) in tapStrengths.enumerated() {
            if i == 0 {
                taps.impactOccurred(intensity: strength)
            } else {
                Later.run(afterMs: Int64(i * gapMs)) { taps.impactOccurred(intensity: strength) }
            }
        }
    }
}
