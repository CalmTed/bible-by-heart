/// The words a passage is remembered for, as they stand in its `whole` text: shown alone on a
/// closed card, and marked inside the whole text on an opened one. Positions count UTF-16 units,
/// as `NSAttributedString` ranges do.
public struct RememberedPart: Equatable, Sendable {
    private static let ellipsis = "…"

    public let whole: String

    /// Where the part starts in the whole text, or -1 when there is no part or it is not in it.
    public let start: Int

    /// Where the part ends in the whole text; equal to `start` when there is none.
    public let end: Int

    /// The part alone, with an ellipsis on each side where the passage goes on (`…so loved the
    /// world…`), or the whole text when there is no part. Punctuation alone is no "going on".
    public let short: String

    public var isFound: Bool { start >= 0 }

    public init(_ whole: String, _ part: String?) {
        self.whole = whole
        let units = Utf16.units(whole)
        let partUnits = Utf16.units(part ?? "")
        let start = partUnits.isEmpty ? -1 : (Utf16.index(of: partUnits, in: units) ?? -1)
        let end = start < 0 ? start : start + partUnits.count
        self.start = start
        self.end = end
        if start < 0 {
            short = whole
        } else {
            func goesOn(_ rest: ArraySlice<UInt16>) -> Bool { rest.contains(where: Utf16.isLetterOrDigit) }
            short =
                (goesOn(units[..<start]) ? Self.ellipsis : "") + Utf16.string(units[start..<end])
                + (goesOn(units[end...]) ? Self.ellipsis : "")
        }
    }
}
