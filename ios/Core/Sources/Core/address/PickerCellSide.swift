/// How large the address picker's round cells are (the app's `PickerGrid`): as large as they can
/// be while all of them fit in the grid's width and height, so a book's every verse is in sight
/// without scrolling, and never larger than a cap.
public enum PickerCellSide {
    /// The side of the largest square cells of which `count` fit in `width` by `height`, at most
    /// `maxCell`: every column count is tried, so a tall area takes few columns and a wide one many.
    public static func of(count: Int, width: Int, height: Int, maxCell: Int) -> Int {
        guard count > 0 else { return maxCell }
        let best =
            (1...count).map { columns in
                let rows = (count + columns - 1) / columns
                return min(width / columns, height / rows, maxCell)
            }.max() ?? maxCell
        return max(best, 1)
    }

    /// How many cells of `side` share one row of `width`.
    public static func columns(width: Int, side: Int) -> Int { max(width / max(side, 1), 1) }
}
