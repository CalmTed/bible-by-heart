import Core
import UIKit

/// One row of a list: a title, an optional line under it in the second text color, and an
/// optional view at the end, such as a switch or a mark. `onPress` runs on a tap; the row
/// shades under the finger.
@MainActor
final class ListRow: PressControl {
    private let theme: Theme
    private let titleLabel: Label
    private let subtitleLabel: Label
    private let row = UIStackView()
    private var trailing: UIView?

    init(theme: Theme, clock: FrameClock, title: String, onPress: @escaping () -> Void) {
        self.theme = theme
        titleLabel = Label(theme: theme, style: .bodyStrong, text: title)
        subtitleLabel = Label(theme: theme, style: .body, color: theme.palette.textSecond)
        super.init(clock: clock, description: title, onPress: onPress)
        subtitleLabel.isHidden = true
        // The texts take the room the view at the end leaves: that view keeps only its own width.
        for label in [titleLabel, subtitleLabel] { label.setContentHuggingPriority(.defaultLow - 1, for: .horizontal) }
        let texts = UIStackView(arrangedSubviews: [titleLabel, subtitleLabel])
        texts.axis = .vertical
        row.addArrangedSubview(texts)
        row.axis = .horizontal
        row.alignment = .center
        row.spacing = CGFloat(Metrics.spaceM)
        row.isUserInteractionEnabled = false
        row.translatesAutoresizingMaskIntoConstraints = false
        addSubview(row)
        let edge = CGFloat(Metrics.screenEdge)
        let vertical = CGFloat(Metrics.spaceM)
        NSLayoutConstraint.activate([
            row.topAnchor.constraint(equalTo: topAnchor, constant: vertical),
            row.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -vertical),
            row.leadingAnchor.constraint(equalTo: leadingAnchor, constant: edge),
            row.trailingAnchor.constraint(equalTo: trailingAnchor, constant: -edge),
            heightAnchor.constraint(greaterThanOrEqualToConstant: CGFloat(Metrics.rowHeight)),
        ])
    }

    required init?(coder: NSCoder) { nil }

    /// The line under the title; hidden while nil.
    var subtitle: String? {
        didSet {
            subtitleLabel.show(subtitle ?? "")
            subtitleLabel.isHidden = subtitle == nil
            accessibilityLabel = [titleLabel.text, subtitle].compactMap { $0 }.joined(separator: ". ")
        }
    }

    /// Puts `view` at the end of the row, in place of the one before; nil removes it.
    func setTrailing(_ view: UIView?) {
        trailing?.removeFromSuperview()
        trailing = view
        if let view { row.addArrangedSubview(view) }
    }

    /// Puts `view` at the start of the row, `gap` points before the title.
    func setLeading(_ view: UIView, gap: Float) {
        row.insertArrangedSubview(view, at: 0)
        row.setCustomSpacing(CGFloat(gap), after: view)
    }

    override var isEnabled: Bool {
        didSet { alpha = isEnabled ? 1 : CGFloat(Metrics.disabledAlpha) }
    }

    override var isHighlighted: Bool {
        didSet { backgroundColor = isHighlighted ? theme.color(theme.palette.backdrop) : .clear }
    }
}
