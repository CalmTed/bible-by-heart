import Core
import UIKit

/// Slides the rows of `table` to their new places when what it shows changes: each from where it
/// stood, or from the edge it was behind, and a row that was not there fades in. A change on the way
/// bends each row toward its newer place. `rowOf` tells which row a cell shows and the view of it
/// that moves.
///
/// Use: hand every new list of ids to `changing` before the table is told of it, call `changed` once
/// it has laid out its cells, and `placed` for a view that is given to another row.
@MainActor
final class MovingRows {
    /// A row on its way: how far it is from its place, and how much of it shows.
    private final class Move {
        let id: String
        var offset: AnimatedValue?
        var fade: AnimatedValue?
        init(id: String) { self.id = id }
    }

    private let table: UITableView
    private let clock: FrameClock
    private let rowOf: (UITableViewCell) -> (id: String, view: UIView)?

    private var moves: [ObjectIdentifier: (view: UIView, move: Move)] = [:]

    /// What the rows on the display were laid out from.
    private var laid: [String] = []
    private var next: [String] = []

    /// The rows before a change that is not laid out yet.
    private var before: RowPlaces?
    private var speeds: [String: Float] = [:]
    private var alphas: [String: Float] = [:]

    /// The change was made while the list was out of sight, such as on a screen over it.
    private(set) var isAway = false

    /// Until when the rows wait in their old places for the screen to come in, in the clock's time.
    private var waitsUntil: Int64 = 0

    init(table: UITableView, clock: FrameClock, rowOf: @escaping (UITableViewCell) -> (id: String, view: UIView)?) {
        self.table = table
        self.clock = clock
        self.rowOf = rowOf
    }

    /// Whether the rows show a change made out of sight, once: they move then instead of arriving.
    func takeAway() -> Bool {
        defer { isAway = false }
        return isAway
    }

    /// The table is about to show `ids`. With `still` they take their places at once.
    func changing(_ ids: [String], still: Bool) {
        next = ids
        if still || !Entrance.moves || laid.isEmpty {
            before = nil
            isAway = false
            laid = ids
            return
        }
        // Taken back before it was laid out, a change moves nothing.
        if before != nil && ids == laid { isAway = false }
        guard before == nil else { return }
        // Also with the same ids: the table may give the rows on their way other cells.
        if table.window == nil {
            guard ids != laid else { return }
            isAway = true
        }
        var tops: [String: Float] = [:]
        for (cell, id, view) in cells() { tops[id] = top(cell) + Float(view.transform.ty) }
        before = RowPlaces(ids: laid, tops: tops, height: Float(table.bounds.height))
        speeds = [:]
        alphas = [:]
        for (_, move) in moves.values {
            speeds[move.id] = move.offset?.velocity
            alphas[move.id] = move.fade?.value
        }
    }

    /// The table has laid out the cells of the last change; out of sight, it does once it is back.
    func changed() {
        guard let from = before, table.window != nil else { return }
        before = nil
        laid = next
        if isAway { waitsUntil = clock.nowNanos() + Motion.afterEnterMs * 1_000_000 }
        let waitMs = max(waitsUntil - clock.nowNanos(), 0) / 1_000_000
        for (cell, id, view) in cells() {
            placed(view)
            // Less than half a point is the table's rounding, not a way to go.
            let offset = from.offset(id, top: top(cell), rowHeight: Float(cell.bounds.height)).map { abs($0) < 0.5 ? 0 : $0 }
            let alpha = offset == nil ? 0 : alphas[id]
            if offset ?? 0 != 0 || alpha != nil { start(view, id, offset ?? 0, alpha, waitMs) }
        }
    }

    /// Puts a `view` on its way in its place at once.
    func placed(_ view: UIView) {
        guard let (_, move) = moves.removeValue(forKey: ObjectIdentifier(view)) else { return }
        move.offset?.stop()
        move.fade?.stop()
        view.transform = CGAffineTransform(translationX: view.transform.tx, y: 0)
        view.alpha = 1
    }

    private func start(_ view: UIView, _ id: String, _ offset: Float, _ alpha: Float?, _ waitMs: Int64) {
        let move = Move(id: id)
        let key = ObjectIdentifier(view)
        moves[key] = (view, move)
        let drop = { [weak self] in
            guard let self, moves[key]?.move === move, move.offset?.isAnimating != true, move.fade?.isAnimating != true else { return }
            moves[key] = nil
        }
        if offset != 0 {
            view.transform = CGAffineTransform(translationX: view.transform.tx, y: CGFloat(offset))
            move.offset = AnimatedValue(clock: clock, initial: offset, threshold: 0.5) { [weak view] in
                guard let view else { return }
                view.transform = CGAffineTransform(translationX: view.transform.tx, y: CGFloat($0))
            }
        }
        if let alpha {
            view.alpha = CGFloat(alpha)
            move.fade = AnimatedValue(clock: clock, initial: alpha, threshold: 0.005) { [weak view] in
                view?.alpha = CGFloat(min(max($0, 0), 1))
            }
        }
        let speed = speeds[id] ?? 0
        let go: @MainActor () -> Void = { [weak self] in
            guard let self, moves[key]?.move === move else { return }
            move.offset?.animateTo(0, spring: Motion.move, startVelocity: speed, onEnd: drop)
            move.fade?.animateTo(1, spring: Motion.gentle, onEnd: drop)
        }
        if waitMs == 0 { go() } else { Later.run(afterMs: waitMs, go) }
    }

    private func cells() -> [(cell: UITableViewCell, id: String, view: UIView)] {
        table.visibleCells.compactMap { cell in rowOf(cell).map { (cell, $0.id, $0.view) } }
    }

    /// How far down the table's own frame `cell` has its place.
    private func top(_ cell: UITableViewCell) -> Float { Float(cell.frame.minY - table.contentOffset.y) }
}
