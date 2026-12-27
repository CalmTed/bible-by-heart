import Core
import UIKit

/// A group's card of rows that come and go (see `RowGroup`): a row that left the list folds away in
/// its place, a new one folds open, and the rest follow. What the card is first filled with stands
/// there at once.
///
/// Out of sight, under another screen, it takes no change: its screen shows it anew when it comes
/// back, and the rows move then, once the screen is at rest.
@MainActor
final class FoldingRows: UIStackView {
    /// A row in its `fold`: the `hairline` over it, then what it shows, the last in `box`.
    private struct Row {
        let id: String
        let fold: Fold
        let box: UIStackView
        let hairline: UIView
    }

    private let theme: Theme
    private let clock: FrameClock

    /// The rows in the order they stand in, those on their way out too.
    private var rows: [Row] = []
    private var arrival: Arrival

    init(theme: Theme, clock: FrameClock) {
        self.theme = theme
        self.clock = clock
        arrival = Arrival(nowNanos: clock.nowNanos)
        super.init(frame: .zero)
        axis = .vertical
        RowGroup.asCard(self, theme: theme)
    }

    @available(*, unavailable)
    required init(coder: NSCoder) { fatalError("made in code only") }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { arrival.arrived() }
    }

    /// Shows `views`, each by the id of what it tells of, in place of what the card showed.
    func show(_ views: [(id: String, view: UIView)]) {
        let still = rows.isEmpty
        if !still && window == nil { return }
        let wait = arrival.waitMs
        let before = Dictionary(rows.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let byId = Dictionary(views.map { ($0.id, $0.view) }, uniquingKeysWith: { first, _ in first })
        rows = RowOrder.leaving(before: rows.map(\.id), now: views.map(\.id)).map { before[$0] ?? made($0, open: still) }
        for (i, row) in rows.enumerated() where !arrangedSubviews.indices.contains(i) || arrangedSubviews[i] !== row.fold {
            insertArrangedSubview(row.fold, at: i)
        }
        // All stand in their places by now: a row that closes at once is taken out here.
        for row in rows {
            guard let view = byId[row.id] else {
                row.fold.show(false, wait: wait) { [weak self] in self?.drop(row) }
                continue
            }
            for old in row.box.arrangedSubviews where old !== row.hairline { old.removeFromSuperview() }
            row.box.addArrangedSubview(view)
            row.hairline.isHidden = row.id == views.first?.id
            row.fold.show(true, still: still, wait: wait)
        }
    }

    private func drop(_ row: Row) {
        row.fold.removeFromSuperview()
        rows.removeAll { $0.fold === row.fold }
    }

    private func made(_ id: String, open: Bool) -> Row {
        let hairline = RowGroup.hairline(theme)
        let box = UIStackView(arrangedSubviews: [hairline])
        box.axis = .vertical
        return Row(id: id, fold: Fold(clock: clock, content: box, open: open), box: box, hairline: hairline)
    }
}
