/// Where the rows of a list stood before it changed, so each one can start its way to its new place
/// from there: `tops` of the rows that were in sight, by id, in a list `height` points high that
/// held `ids`, in their order.
public struct RowPlaces {
    private let tops: [String: Float]
    private let height: Float
    private let indexes: [String: Int]
    private let firstSeen: Int

    public init(ids: [String], tops: [String: Float], height: Float) {
        self.tops = tops
        self.height = height
        let indexes = Dictionary(ids.enumerated().map { ($1, $0) }, uniquingKeysWith: { first, _ in first })
        self.indexes = indexes
        firstSeen = tops.keys.compactMap { indexes[$0] }.min() ?? 0
    }

    /// How far from its place, now `top` points down, the row `id` of `rowHeight` points starts: at
    /// the place it had, or, when it was out of sight, at the edge it was behind. Nil for a row
    /// that was not in the list, which has no place to come from.
    public func offset(_ id: String, top: Float, rowHeight: Float) -> Float? {
        if let was = tops[id] { return was - top }
        guard let index = indexes[id] else { return nil }
        return index < firstSeen ? -rowHeight - top : height - top
    }
}
