import UIKit

/// One short tick of the phone's motor, for a touch that starts something.
@MainActor
enum TapTick {
    private static let strength: CGFloat = 0.6

    /// Plays it; a phone that cannot tap stays still.
    static func play() {
        UIImpactFeedbackGenerator(style: .light).impactOccurred(intensity: strength)
    }
}
