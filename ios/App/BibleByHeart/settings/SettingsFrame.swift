import Core
import UIKit

/// The frame every settings sub-page is built in: the background, a scrolling column whose first
/// row is the title row (back, the title, the bug), and the scroll position, saved with the
/// screen and restored once the rows are in. `root` calls `onShown` each time it comes into a
/// window, the first time too, so a page reads its data again when it comes back into view.
@MainActor
final class SettingsFrame {
    let root = ShownView()
    let column = UIStackView()
    let scroll: ScreenScroll
    let title: Label

    /// The scroll position to restore once the rows are in; nil once restored or when none was saved.
    private var restoredScrollY: CGFloat?

    init(
        screen: Screen, theme: Theme, clock: FrameClock, strings: Strings, title text: String, report: @escaping () -> Void,
        restoredScrollY: CGFloat?
    ) {
        self.restoredScrollY = restoredScrollY
        let edge = CGFloat(Metrics.screenEdge)
        root.backgroundColor = theme.color(theme.palette.background)
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(top: CGFloat(TopInset.gap), leading: edge, bottom: 0, trailing: edge)
        scroll = ScreenScroll(column: column)
        scroll.pin(in: root)
        title = Label(theme: theme, style: .title, text: text)
        title.accessibilityTraits = .header
        let titleRow = ReportButton.titleRow(
            theme: theme, clock: clock, strings: strings, title: title, open: report,
            back: screen.makeBackButton(theme: theme, clock: clock, strings: strings))
        column.addArrangedSubview(Inset.frame(titleRow, leading: 0, trailing: -ReportButton.reach))
    }

    /// Scrolls to the saved position, once, after the rows it was saved over are in.
    func restoreScroll() {
        guard let y = restoredScrollY else { return }
        restoredScrollY = nil
        scroll.restore(y)
    }

    /// Writes the scroll position into `state`.
    func save(into state: inout JsonObject) {
        state[Self.scrollKey] = .decimal(Double(restoredScrollY ?? scroll.contentOffset.y))
    }

    /// How far the page was scrolled when `state` was saved; nil when it was not.
    static func scrollY(_ state: JsonObject) -> CGFloat? {
        guard case .decimal(let y)? = state[scrollKey] else { return nil }
        return CGFloat(y)
    }

    private static let scrollKey = "scrollY"
}

/// A view that calls `onShown` each time it comes into a window, and while there each time its data changes (`ShownData`).
@MainActor
final class ShownView: UIView {
    var onShown: () -> Void = {}
    private let shown = ShownData()

    override func didMoveToWindow() {
        super.didMoveToWindow()
        shown.moved(self) { [weak self] in self?.onShown() }
    }
}
