import Core
import UIKit

/// The arrow at the start of a pushed screen's title row that goes back to the screen below, as
/// the left-edge swipe does: an iPhone has no back button of its own. Shown only while its
/// screen has a screen below it (`Screen.setBack`); hidden, it takes no room in the row.
@MainActor
final class BackButton: IconButton {
    init(theme: Theme, clock: FrameClock, strings: Strings, onPress: @escaping () -> Void) {
        let arrow = ArtworkView(ChevronIcon.of(theme.palette.text, forward: false), theme: theme, height: IconButton.icon)
        super.init(clock: clock, icon: arrow, description: strings("screen_back"), onPress: onPress)
    }

    required init?(coder: NSCoder) { nil }

    /// How far the row reaches past the content's edge at its start while the arrow shows: the
    /// room around the arrow in its touch target, so the arrow's own box is in line with the
    /// content's edge.
    static let reach = CGFloat((IconButton.size - IconButton.icon) / 2)

    override var isHidden: Bool {
        didSet { fitRow() }
    }

    override func didMoveToSuperview() {
        super.didMoveToSuperview()
        fitRow()
    }

    /// The title row lets the arrow reach past the content's edge only while the arrow shows.
    private func fitRow() {
        guard let row = superview as? UIStackView else { return }
        row.isLayoutMarginsRelativeArrangement = true
        row.directionalLayoutMargins = NSDirectionalEdgeInsets(top: 0, leading: isHidden ? 0 : -Self.reach, bottom: 0, trailing: 0)
    }
}
