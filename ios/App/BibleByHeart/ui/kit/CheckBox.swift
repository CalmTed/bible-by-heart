import Core
import UIKit

/// A box to tick with its `title` beside it: an outlined square when off, filled with the accent
/// gradient and a check when on. A tap anywhere on it turns it over and tells `onChange`.
@MainActor
final class CheckBox: PressControl {
    private let box: CAGradientLayer
    private let inside: CALayer
    private let mark: ArtworkView
    private let label: Label
    private let onChange: (Bool) -> Void

    var isOn: Bool {
        didSet { paint() }
    }

    init(theme: Theme, clock: FrameClock, title: String, on: Bool, onChange: @escaping (Bool) -> Void) {
        let outline = theme.gradientOutline(radius: Metrics.cornerInput / 2)
        box = outline.ring
        inside = outline.inside
        let p = theme.palette
        // The check is cut out of the fill; on Easter's deep red a dark background would not show.
        mark = ArtworkView(CheckIcon.of(p.onAccent == p.text ? p.background : p.onAccent), theme: theme, height: Self.size)
        label = Label(theme: theme, style: .body, text: title)
        isOn = on
        self.onChange = onChange
        var turn: () -> Void = {}
        super.init(clock: clock, description: title) { turn() }
        turn = { [weak self] in
            guard let self else { return }
            isOn.toggle()
            self.onChange(isOn)
        }
        layer.addSublayer(box)
        mark.isUserInteractionEnabled = false
        label.isUserInteractionEnabled = false
        label.isAccessibilityElement = false
        for view in [mark, label] as [UIView] {
            view.translatesAutoresizingMaskIntoConstraints = false
            addSubview(view)
        }
        let size = CGFloat(Self.size)
        NSLayoutConstraint.activate([
            mark.leadingAnchor.constraint(equalTo: leadingAnchor),
            mark.centerYAnchor.constraint(equalTo: centerYAnchor),
            mark.widthAnchor.constraint(equalToConstant: size),
            mark.heightAnchor.constraint(equalToConstant: size),
            label.leadingAnchor.constraint(equalTo: mark.trailingAnchor, constant: CGFloat(Metrics.spaceM)),
            label.trailingAnchor.constraint(equalTo: trailingAnchor),
            label.topAnchor.constraint(equalTo: topAnchor, constant: CGFloat(Metrics.spaceS)),
            label.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -CGFloat(Metrics.spaceS)),
            heightAnchor.constraint(greaterThanOrEqualToConstant: CGFloat(Metrics.buttonHeight)),
        ])
        paint()
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        box.frame = mark.frame
        let outline = CGFloat(Metrics.outline)
        inside.frame = box.bounds.insetBy(dx: outline, dy: outline)
        CATransaction.commit()
    }

    private func paint() {
        inside.isHidden = isOn
        mark.isHidden = !isOn
        accessibilityTraits = isOn ? [.button, .selected] : .button
        accessibilityValue = nil
    }

    private static let size: Float = 24
}
