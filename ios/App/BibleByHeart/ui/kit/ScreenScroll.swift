import Core
import UIKit

/// A screen's scroll holding one column, `column`, as wide as the screen. Pinned by `pin(in:)`,
/// it starts at the status bar's lower edge, where its content goes out of sight, and reaches to
/// the screen's bottom, so the content shows through the home indicator's room; its last content
/// still scrolls clear of the indicator, `BottomInset.gap` above it.
@MainActor
final class ScreenScroll: UIScrollView {
    init(column: UIView) {
        super.init(frame: .zero)
        contentInsetAdjustmentBehavior = .never
        alwaysBounceVertical = true
        column.translatesAutoresizingMaskIntoConstraints = false
        addSubview(column)
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: contentLayoutGuide.topAnchor),
            column.bottomAnchor.constraint(equalTo: contentLayoutGuide.bottomAnchor),
            column.leadingAnchor.constraint(equalTo: contentLayoutGuide.leadingAnchor),
            column.trailingAnchor.constraint(equalTo: contentLayoutGuide.trailingAnchor),
            column.widthAnchor.constraint(equalTo: frameLayoutGuide.widthAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }

    /// Adds the scroll to `root`, which fills the screen: from its safe area's top to its bottom.
    func pin(in root: UIView) {
        translatesAutoresizingMaskIntoConstraints = false
        root.addSubview(self)
        NSLayoutConstraint.activate([
            topAnchor.constraint(equalTo: root.safeAreaLayoutGuide.topAnchor),
            bottomAnchor.constraint(equalTo: root.bottomAnchor),
            leadingAnchor.constraint(equalTo: root.leadingAnchor),
            trailingAnchor.constraint(equalTo: root.trailingAnchor),
        ])
    }

    override func safeAreaInsetsDidChange() {
        super.safeAreaInsetsDidChange()
        let bottom = safeAreaInsets.bottom + CGFloat(BottomInset.gap)
        contentInset.bottom = bottom
        verticalScrollIndicatorInsets.bottom = safeAreaInsets.bottom
    }

    /// Scrolls to `y`, or as far as the content reaches; for a position restored once the
    /// content is in.
    func restore(_ y: CGFloat) {
        // A view whose height follows its width, such as a ChipFlow, learns it in the first pass.
        layoutIfNeeded()
        layoutIfNeeded()
        let end = max(contentSize.height + contentInset.bottom - bounds.height, 0)
        contentOffset = CGPoint(x: 0, y: min(max(y, 0), end))
    }
}
