import UIKit

/// A scroll view as tall as its content, but no taller than `cap` of the screen's height, so a
/// long list scrolls within a dialog or a sheet. Its maker puts one view in it, `content`, which
/// sets the width it is laid out in.
@MainActor
final class CappedScrollView: UIScrollView {
    /// The share of the screen's height a list of choices may take.
    static let defaultCap: CGFloat = 0.6

    init(content: UIView, cap: CGFloat = defaultCap) {
        super.init(frame: .zero)
        showsVerticalScrollIndicator = false
        contentInsetAdjustmentBehavior = .never
        content.translatesAutoresizingMaskIntoConstraints = false
        addSubview(content)
        let fitting = heightAnchor.constraint(equalTo: content.heightAnchor)
        // The content's height, given up past the cap.
        fitting.priority = .defaultHigh
        NSLayoutConstraint.activate([
            content.topAnchor.constraint(equalTo: contentLayoutGuide.topAnchor),
            content.bottomAnchor.constraint(equalTo: contentLayoutGuide.bottomAnchor),
            content.leadingAnchor.constraint(equalTo: contentLayoutGuide.leadingAnchor),
            content.trailingAnchor.constraint(equalTo: contentLayoutGuide.trailingAnchor),
            content.widthAnchor.constraint(equalTo: frameLayoutGuide.widthAnchor),
            fitting,
            heightAnchor.constraint(lessThanOrEqualToConstant: UIScreen.main.bounds.height * cap),
        ])
    }

    required init?(coder: NSCoder) { nil }

    // A finger that lands on a row and then drags scrolls the list.
    override func touchesShouldCancel(in view: UIView) -> Bool { true }
}
