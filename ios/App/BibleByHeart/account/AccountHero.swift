import Core
import UIKit

/// The account in the middle of a page's top: a round place for a picture, holding the first
/// letter of its name, then the name and the `email` given, left out when empty. With `onPress` it
/// is a button that sinks under the finger.
@MainActor
final class AccountHero: PressControl {
    private let disc: CAGradientLayer
    private let picture = UIView()

    init(
        theme: Theme, clock: FrameClock, strings: Strings, account: AccountSummary, email: String, onPress: (() -> Void)? = nil
    ) {
        disc = theme.gradient(radius: Self.pictureSide / 2)
        let name = account.shownName ?? strings("settings_account")
        // An account known by its email alone already shows it as its name.
        let line = email.isEmpty || email == name ? nil : email
        super.init(clock: clock, description: [name, line].compactMap { $0 }.joined(separator: ", "), onPress: onPress ?? {})
        accessibilityIdentifier = "account_hero"
        if onPress == nil {
            isUserInteractionEnabled = false
            accessibilityTraits = .staticText
        }
        picture.layer.addSublayer(disc)
        let initial = account.initial
        let inside: UIView =
            initial.isEmpty
            ? ArtworkView(FieldIcons.person(theme.palette.onAccent), theme: theme, height: Self.icon)
            : Label(theme: theme, style: .display, text: initial, color: theme.palette.onAccent)
        inside.translatesAutoresizingMaskIntoConstraints = false
        picture.addSubview(inside)
        let column = UIStackView(arrangedSubviews: [picture, Self.centered(theme, .heading, name)])
        column.axis = .vertical
        column.alignment = .center
        column.isUserInteractionEnabled = false
        column.setCustomSpacing(CGFloat(Metrics.spaceM), after: picture)
        if let line, let above = column.arrangedSubviews.last {
            column.setCustomSpacing(CGFloat(Metrics.spaceXS), after: above)
            column.addArrangedSubview(Self.centered(theme, .body, line, color: theme.palette.textSecond))
        }
        column.translatesAutoresizingMaskIntoConstraints = false
        addSubview(column)
        let edge = CGFloat(onPress == nil ? 0 : Metrics.spaceM)
        NSLayoutConstraint.activate([
            picture.widthAnchor.constraint(equalToConstant: CGFloat(Self.pictureSide)),
            picture.heightAnchor.constraint(equalToConstant: CGFloat(Self.pictureSide)),
            inside.centerXAnchor.constraint(equalTo: picture.centerXAnchor),
            inside.centerYAnchor.constraint(equalTo: picture.centerYAnchor),
            column.topAnchor.constraint(equalTo: topAnchor, constant: edge),
            column.bottomAnchor.constraint(equalTo: bottomAnchor, constant: -edge),
            column.leadingAnchor.constraint(equalTo: leadingAnchor),
            column.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        disc.frame = CGRect(x: 0, y: 0, width: CGFloat(Self.pictureSide), height: CGFloat(Self.pictureSide))
        CATransaction.commit()
    }

    private static func centered(_ theme: Theme, _ style: TextStyle, _ text: String, color: UInt32? = nil) -> Label {
        let label = Label(theme: theme, style: style, text: text, color: color)
        label.textAlignment = .center
        return label
    }

    private static let pictureSide: Float = 84
    private static let icon: Float = 40
}
