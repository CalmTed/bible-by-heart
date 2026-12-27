import Core
import UIKit

/// The small bug at the top of a screen that opens the report form: quiet, in the second text
/// color. `open` runs on a tap.
@MainActor
final class ReportButton: IconButton {
    init(theme: Theme, clock: FrameClock, strings: Strings, open: @escaping () -> Void) {
        let bug = ArtworkView(BugIcon.of(theme.palette.textSecond), theme: theme, height: IconButton.icon)
        super.init(clock: clock, icon: bug, description: strings("report_open"), onPress: open)
    }

    required init?(coder: NSCoder) { nil }

    /// How far a title row reaches past the content's edge: the room around the bug in its
    /// touch target, so the bug's own edge is in line with the content's.
    static let reach = CGFloat((IconButton.size - IconButton.icon) / 2)

    /// A screen's `title` with the button for `open` at the end of its row. Its maker lets the
    /// row reach `reach` past the content's edge at the end. `actions`, such as an add button or
    /// a Save link, sit between the title and the bug, each its own size. `back`, a pushed
    /// screen's arrow back, comes before the title.
    static func titleRow(
        theme: Theme,
        clock: FrameClock,
        strings: Strings,
        title: UIView,
        open: @escaping () -> Void,
        actions: [UIView] = [],
        back: BackButton? = nil
    ) -> UIStackView {
        let report = ReportButton(theme: theme, clock: clock, strings: strings, open: open)
        title.setContentHuggingPriority(.defaultLow, for: .horizontal)
        title.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        let row = UIStackView(arrangedSubviews: (back.map { [$0] } ?? []) + [title] + actions + [report])
        row.axis = .horizontal
        row.alignment = .center
        row.setCustomSpacing(CGFloat(Metrics.spaceS), after: actions.last ?? title)
        return row
    }
}
