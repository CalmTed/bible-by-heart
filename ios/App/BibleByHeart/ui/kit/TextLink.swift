import Core
import UIKit

/// A short line of accent text that does something when tapped, such as "All 31 ›" beside a
/// heading. Its room around the text widens the place a finger can land; it sinks a little under
/// the finger like the other controls. A `quiet` one is a plain line in the second text's color,
/// starting at its own edge.
@MainActor
final class TextLink: PressControl {
    /// The room in points around the text, on every side but the end, where a finger can land too.
    static let room: Float = Metrics.spaceM

    private let label = UILabel()

    init(theme: Theme, clock: FrameClock, title: String, quiet: Bool = false, onPress: @escaping () -> Void) {
        super.init(clock: clock, description: title, onPress: onPress)
        theme.style(label, title, quiet ? .caption : .captionStrong, color: quiet ? theme.palette.textSecond : theme.palette.accent)
        label.isAccessibilityElement = false
        if quiet {
            // Beside something else it gives way: its words shrink instead of being cut.
            label.adjustsFontSizeToFitWidth = true
            label.minimumScaleFactor = 0.5
            label.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        }
        label.translatesAutoresizingMaskIntoConstraints = false
        addSubview(label)
        let room = CGFloat(Self.room)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: topAnchor, constant: room),
            label.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -room),
            label.leadingAnchor.constraint(equalTo: leadingAnchor, constant: quiet ? 0 : room),
            label.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }
}
