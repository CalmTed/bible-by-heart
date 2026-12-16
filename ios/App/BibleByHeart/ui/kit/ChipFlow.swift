import Core
import UIKit

/// Lays its subviews out in rows, as `FlowRows` places them, with `gap` points between them
/// both ways; each is as wide as it wants, a row's width at most. Every choice stays in sight,
/// so any of them is one tap away. Its height follows its width.
@MainActor
final class ChipFlow: UIView {
    private let gap: Float
    private var height: CGFloat = 0

    init(gap: Float) {
        self.gap = gap
        super.init(frame: .zero)
    }

    required init?(coder: NSCoder) { nil }

    override var intrinsicContentSize: CGSize { CGSize(width: UIView.noIntrinsicMetric, height: height) }

    override func layoutSubviews() {
        super.layoutSubviews()
        let shown = subviews.filter { !$0.isHidden }
        let width = bounds.width
        let sizes = shown.map { view -> CGSize in
            let wanted = view.intrinsicContentSize
            return CGSize(width: min(wanted.width, width), height: wanted.height)
        }
        let laid = FlowRows.place(
            sizes.map { FlowRows.Size(width: Float($0.width), height: Float($0.height)) },
            width: Float(width), gap: gap
        )
        let rtl = effectiveUserInterfaceLayoutDirection == .rightToLeft
        for (i, view) in shown.enumerated() {
            let size = sizes[i]
            let x = CGFloat(laid.places[i].x)
            view.frame = CGRect(
                x: rtl ? width - x - size.width : x, y: CGFloat(laid.places[i].y),
                width: size.width, height: size.height
            )
        }
        let laidHeight = CGFloat(laid.height)
        if laidHeight != height {
            height = laidHeight
            invalidateIntrinsicContentSize()
        }
    }
}
