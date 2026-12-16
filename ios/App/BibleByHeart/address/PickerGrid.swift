import Core
import UIKit

/// The address picker's round cells, as large as they can be while all of them fit in the grid's
/// width and height (`PickerCellSide`), so a book's every verse is in sight without scrolling. A
/// cell is never larger than `maxCell` points; the rows are spread across the width and stacked
/// from the top. Its maker gives it its height; the cells are its subviews.
@MainActor
final class PickerGrid: UIView {
    private let maxCell: Int

    init(maxCell: Int) {
        self.maxCell = maxCell
        super.init(frame: .zero)
        setContentHuggingPriority(.init(1), for: .vertical)
        setContentCompressionResistancePriority(.init(1), for: .vertical)
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        let cells = subviews
        let width = Int(bounds.width)
        let side = PickerCellSide.of(count: cells.count, width: width, height: Int(bounds.height), maxCell: maxCell)
        let columns = PickerCellSide.columns(width: width, side: side)
        let gap = CGFloat(width - columns * side) / CGFloat(columns)
        let size = CGFloat(side)
        for (i, cell) in cells.enumerated() {
            let x = CGFloat(i % columns) * (size + gap) + gap / 2
            let y = CGFloat(i / columns) * size
            // A cell sinking under a finger keeps its transform; its place is set through center and bounds.
            cell.bounds = CGRect(x: 0, y: 0, width: size, height: size)
            cell.center = CGPoint(x: x + size / 2, y: y + size / 2)
        }
    }
}
