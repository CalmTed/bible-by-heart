import Core
import UIKit

/// A screen's scrolling column with little content and no picture: the content stands in the
/// middle of the screen and the action buttons at the bottom, in thumb reach, also when the
/// content is short. A long content pushes the buttons down and scrolls. The column ends
/// `BottomInset.gap` above the home indicator and scrolls out of sight at the status bar.
@MainActor
final class ActionColumn: UIView {
    /// Above the first action button.
    static let firstActionSpace = Metrics.spaceXL

    private let column = UIStackView()

    /// The room above the content, as large as the room below it, so the content stands in the middle.
    private let lead = UIView()
    private let gap = UIView()

    init(theme: Theme, restorationId: String) {
        super.init(frame: .zero)
        backgroundColor = theme.color(theme.palette.background)
        column.axis = .vertical
        column.isLayoutMarginsRelativeArrangement = true
        let edge = CGFloat(Metrics.screenEdge)
        column.directionalLayoutMargins = NSDirectionalEdgeInsets(
            top: CGFloat(TopInset.gap), leading: edge, bottom: CGFloat(BottomInset.gap), trailing: edge
        )
        for room in [lead, gap] {
            room.setContentHuggingPriority(.defaultLow, for: .vertical)
            column.addArrangedSubview(room)
        }
        lead.heightAnchor.constraint(equalTo: gap.heightAnchor).isActive = true

        let scroll = UIScrollView()
        scroll.restorationIdentifier = restorationId
        scroll.contentInsetAdjustmentBehavior = .never
        scroll.alwaysBounceVertical = false
        column.translatesAutoresizingMaskIntoConstraints = false
        scroll.addSubview(column)
        let content = scroll.contentLayoutGuide
        let frame = scroll.frameLayoutGuide
        scroll.translatesAutoresizingMaskIntoConstraints = false
        addSubview(scroll)
        // No taller than the screen unless the content needs it.
        let fitted = column.heightAnchor.constraint(equalTo: frame.heightAnchor)
        fitted.priority = .defaultLow
        NSLayoutConstraint.activate([
            column.topAnchor.constraint(equalTo: content.topAnchor),
            column.bottomAnchor.constraint(equalTo: content.bottomAnchor),
            column.leadingAnchor.constraint(equalTo: content.leadingAnchor),
            column.trailingAnchor.constraint(equalTo: content.trailingAnchor),
            column.widthAnchor.constraint(equalTo: frame.widthAnchor),
            // The column fills the screen's height at least, so its rooms push the buttons down.
            column.heightAnchor.constraint(greaterThanOrEqualTo: frame.heightAnchor),
            fitted,
            scroll.topAnchor.constraint(equalTo: safeAreaLayoutGuide.topAnchor),
            scroll.bottomAnchor.constraint(equalTo: safeAreaLayoutGuide.bottomAnchor),
            scroll.leadingAnchor.constraint(equalTo: leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: trailingAnchor),
        ])
    }

    required init?(coder: NSCoder) { nil }

    /// Adds `view` at the end of the content, `top` points below what is above it.
    func addContent(_ view: UIView, top: Float = 0) {
        insert(view, at: column.arrangedSubviews.firstIndex(of: gap) ?? column.arrangedSubviews.count, top: top)
    }

    /// Adds `view` under the buttons already there; the first one sits `top` points below what is above it.
    func addAction(_ view: UIView, top: Float) {
        insert(view, at: column.arrangedSubviews.count, top: top)
    }

    /// The column's content and buttons, top to bottom, for the screen's parts.
    func parts() -> [UIView] {
        column.arrangedSubviews.filter { $0 !== lead && $0 !== gap }
    }

    private func insert(_ view: UIView, at index: Int, top: Float) {
        column.insertArrangedSubview(view, at: index)
        if index > 0 { column.setCustomSpacing(CGFloat(top), after: column.arrangedSubviews[index - 1]) }
    }
}
