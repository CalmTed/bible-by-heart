/// The order a list stands in while the rows that left it are still on their way out.
public enum RowOrder {
    /// `now` with every id of `before` that is not in it kept behind the one it stood behind, so a
    /// row leaves from the place it had.
    public static func leaving(before: [String], now: [String]) -> [String] {
        var order = now
        for (i, id) in before.enumerated() where !now.contains(id) {
            let behind = i == 0 ? nil : order.firstIndex(of: before[i - 1])
            order.insert(id, at: behind.map { $0 + 1 } ?? 0)
        }
        return order
    }
}
