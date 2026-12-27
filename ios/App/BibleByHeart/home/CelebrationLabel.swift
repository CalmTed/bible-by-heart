import Core
import UIKit

/// A milestone's label on home: the cup and a bold line, tapped to celebrate. `onPress` runs on a
/// tap; the label sinks under the finger and keeps where it was touched (`touchPoint`).
@MainActor
final class CelebrationLabel: PressControl {
    private let label: Label

    init(theme: Theme, clock: FrameClock, onPress: @escaping () -> Void) {
        label = Label(theme: theme, style: .milestone)
        super.init(clock: clock, onPress: onPress)
        let cup = ArtworkView(TrophyCup.of(theme.palette.trophy), theme: theme, height: Self.iconHeight)
        let row = UIStackView(arrangedSubviews: [cup, label])
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = CGFloat(Metrics.spaceS)
        row.isUserInteractionEnabled = false
        row.translatesAutoresizingMaskIntoConstraints = false
        addSubview(row)
        NSLayoutConstraint.activate([
            row.topAnchor.constraint(equalTo: topAnchor),
            row.bottomAnchor.constraint(equalTo: bottomAnchor),
            row.centerXAnchor.constraint(equalTo: centerXAnchor),
            row.leadingAnchor.constraint(greaterThanOrEqualTo: leadingAnchor),
            row.trailingAnchor.constraint(lessThanOrEqualTo: trailingAnchor),
            cup.heightAnchor.constraint(equalToConstant: CGFloat(Self.iconHeight)),
        ])
    }

    required init?(coder: NSCoder) { nil }

    /// The line naming the milestone.
    var text: String {
        get { label.text ?? "" }
        set {
            label.show(newValue)
            accessibilityLabel = newValue
        }
    }

    private static let iconHeight: Float = 28
}
