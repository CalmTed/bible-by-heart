import Core
import UIKit

/// Rows grouped under an overline heading in one card, each row with a line icon at its start.
@MainActor
enum RowGroup {
    /// The side of a row's icon, in points.
    static let icon: Float = 24

    /// Adds `heading` and a card of `rows` to `column`, a hairline between the rows; returns the card.
    @discardableResult
    static func add(to column: UIStackView, theme: Theme, heading: String, rows: [UIView]) -> UIStackView {
        let card = UIStackView()
        card.axis = .vertical
        asCard(card, theme: theme)
        for (i, row) in rows.enumerated() {
            if i > 0 { card.addArrangedSubview(hairline(theme)) }
            card.addArrangedSubview(row)
        }
        add(to: column, theme: theme, heading: heading, card: card)
        return card
    }

    /// Adds `heading` and the `card` of its rows to `column`.
    static func add(to column: UIStackView, theme: Theme, heading: String, card: UIView) {
        let title = self.heading(theme: theme, text: heading)
        column.addArrangedSubview(title)
        if let before = column.arrangedSubviews.dropLast().last {
            column.setCustomSpacing(CGFloat(Metrics.spaceXXL), after: before)
        }
        column.addArrangedSubview(card)
        column.setCustomSpacing(CGFloat(Metrics.spaceS), after: title)
    }

    /// Gives `view`, which holds a group's rows, the look of their card.
    static func asCard(_ view: UIView, theme: Theme) {
        theme.rounded(view.layer, color: theme.palette.surface, radius: Metrics.corner)
        view.clipsToBounds = true
    }

    /// A group's heading, in the overline style, set in a little from the card's edge.
    static func heading(theme: Theme, text: String) -> UIView {
        let label = Label(theme: theme, style: .overline, text: text, color: theme.palette.textSecond)
        label.accessibilityTraits = .header
        let frame = UIView()
        label.translatesAutoresizingMaskIntoConstraints = false
        frame.addSubview(label)
        NSLayoutConstraint.activate([
            label.topAnchor.constraint(equalTo: frame.topAnchor),
            label.bottomAnchor.constraint(equalTo: frame.bottomAnchor),
            label.leadingAnchor.constraint(equalTo: frame.leadingAnchor, constant: CGFloat(Metrics.spaceXS)),
            label.trailingAnchor.constraint(equalTo: frame.trailingAnchor),
        ])
        return frame
    }

    /// A row titled `title` with `icon` at its start; a tap runs `onPress`.
    static func row(theme: Theme, clock: FrameClock, icon: Artwork, title: String, onPress: @escaping () -> Void) -> ListRow {
        let row = ListRow(theme: theme, clock: clock, title: title, onPress: onPress)
        let art = ArtworkView(icon, theme: theme, height: Self.icon)
        art.isAccessibilityElement = false
        NSLayoutConstraint.activate([
            art.widthAnchor.constraint(equalToConstant: CGFloat(Self.icon)),
            art.heightAnchor.constraint(equalToConstant: CGFloat(Self.icon)),
        ])
        row.setLeading(art, gap: Metrics.spaceL)
        return row
    }

    /// The line between two rows, in the background color, starting under the rows' titles.
    static func hairline(_ theme: Theme) -> UIView {
        let frame = UIView()
        let line = UIView()
        line.backgroundColor = theme.color(theme.palette.background)
        line.translatesAutoresizingMaskIntoConstraints = false
        frame.addSubview(line)
        NSLayoutConstraint.activate([
            line.topAnchor.constraint(equalTo: frame.topAnchor),
            line.bottomAnchor.constraint(equalTo: frame.bottomAnchor),
            line.heightAnchor.constraint(equalToConstant: 1),
            line.leadingAnchor.constraint(equalTo: frame.leadingAnchor, constant: CGFloat(Metrics.screenEdge + icon + Metrics.spaceL)),
            line.trailingAnchor.constraint(equalTo: frame.trailingAnchor),
        ])
        return frame
    }
}
