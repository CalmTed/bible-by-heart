import Core
import UIKit

/// A short line of accent text that does something when tapped, such as "All 31 ›" beside a
/// heading. Its room around the text widens the place a finger can land; it sinks a little under
/// the finger like the other controls.
@MainActor
final class TextLink: PressControl {
    /// The room in points around the text, on every side but the end, where a finger can land too.
    static let room: Float = Metrics.spaceM

    private let label = UILabel()

    init(theme: Theme, clock: FrameClock, title: String, onPress: @escaping () -> Void) {
        super.init(clock: clock, description: title, onPress: onPress)
        theme.style(label, title, .captionStrong, color: theme.palette.accent)
        label.isAccessibilityElement = false
        label.translatesAutoresizingMaskIntoConstraints = false
        addSubview(label)
        let room = CGFloat(Self.room)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: topAnchor, constant: room),
            label.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -room),
            label.leadingAnchor.constraint(equalTo: leadingAnchor, constant: room),
            label.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }
}
