import Core
import UIKit

/// The numbers of the stats screens, two to a row, each large over its caption.
@MainActor
enum StatTiles {
    /// A number with its `caption`.
    struct Tile {
        let value: String
        let caption: String
    }

    /// Lays `tiles` into `column` two to a row.
    static func lay(into column: UIStackView, theme: Theme, tiles: [Tile]) {
        for start in stride(from: 0, to: tiles.count, by: 2) {
            let row = UIStackView()
            row.axis = .horizontal
            row.distribution = .fillEqually
            for tile in tiles[start..<min(start + 2, tiles.count)] { row.addArrangedSubview(self.tile(theme, tile)) }
            if tiles.count - start == 1 { row.addArrangedSubview(UIView()) }
            column.addArrangedSubview(row)
        }
    }

    /// Growth in the accent, a fall in the attention red, no change quiet.
    static func changeColor(_ theme: Theme, _ change: Int) -> UInt32 {
        if change > 0 { return theme.palette.accent }
        if change < 0 { return theme.palette.attention }
        return theme.palette.textSecond
    }

    /// A tile: the value on one line, shrinking to fit the tile's width; the caption under it
    /// wraps, and the tile grows with it.
    private static func tile(_ theme: Theme, _ tile: Tile) -> UIView {
        let value = Label(theme: theme, style: TextStyle(font: .sansBold, size: valueSize), text: tile.value)
        value.textAlignment = .center
        value.numberOfLines = 1
        value.adjustsFontSizeToFitWidth = true
        value.minimumScaleFactor = CGFloat(minValueSize / valueSize)
        let caption = Label(theme: theme, style: .caption, text: tile.caption, color: theme.palette.textSecond)
        caption.textAlignment = .center
        let column = UIStackView(arrangedSubviews: [value, caption])
        column.axis = .vertical
        column.alignment = .fill
        column.isLayoutMarginsRelativeArrangement = true
        let pad = CGFloat(Metrics.spaceS)
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: pad, leading: CGFloat(Metrics.spaceXS), bottom: pad, trailing: CGFloat(Metrics.spaceXS)
        )
        column.isAccessibilityElement = true
        column.accessibilityLabel = "\(tile.value), \(tile.caption)"
        NSLayoutConstraint.activate([
            value.heightAnchor.constraint(equalToConstant: CGFloat(valueHeight)),
            column.heightAnchor.constraint(greaterThanOrEqualToConstant: CGFloat(minTile)),
        ])
        return column
    }

    private static let valueSize: Float = 25
    private static let minValueSize: Float = 12

    /// The value's line, in points: room for it at its full size.
    private static let valueHeight: Float = 36

    /// A number's tile height at the least, in points.
    private static let minTile: Float = 100
}
