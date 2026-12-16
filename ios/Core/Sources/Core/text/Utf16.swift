/// Text as UTF-16 code units, the way Kotlin's `Char` and `String.length` count it. Every index
/// and length the text rules hand out counts these units, so a stored word index or a typed
/// length means the same on both platforms.
enum Utf16 {
    static func units(_ text: String) -> [UInt16] { Array(text.utf16) }

    static func string(_ units: some Sequence<UInt16>) -> String { String(decoding: Array(units), as: UTF16.self) }

    /// The category of a unit; a lone surrogate counts as one, as in Kotlin.
    private static func category(_ unit: UInt16) -> Unicode.GeneralCategory {
        Unicode.Scalar(unit)?.properties.generalCategory ?? .surrogate
    }

    /// A letter of any kind, as Kotlin's `Char.isLetter`.
    static func isLetter(_ unit: UInt16) -> Bool {
        switch category(unit) {
        case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter: true
        default: false
        }
    }

    /// Where `part` first stands in `units` at or after `from`, as Kotlin's `String.indexOf`; nil when nowhere.
    static func index(of part: [UInt16], in units: [UInt16], from: Int = 0) -> Int? {
        guard !part.isEmpty else { return min(max(from, 0), units.count) }
        guard units.count >= part.count else { return nil }
        var at = max(from, 0)
        while at + part.count <= units.count {
            if units[at] == part[0] && units[at..<(at + part.count)].elementsEqual(part) { return at }
            at += 1
        }
        return nil
    }

    /// A letter of any kind or a decimal digit, as Kotlin's `Char.isLetterOrDigit`.
    static func isLetterOrDigit(_ unit: UInt16) -> Bool {
        switch category(unit) {
        case .uppercaseLetter, .lowercaseLetter, .titlecaseLetter, .modifierLetter, .otherLetter, .decimalNumber: true
        default: false
        }
    }

    /// Kotlin's `Char.isWhitespace`: a Unicode separator, or a tab, line break or the other
    /// ASCII spacing controls.
    static func isWhitespace(_ unit: UInt16) -> Bool {
        if (0x09...0x0D).contains(unit) || (0x1C...0x1F).contains(unit) { return true }
        switch category(unit) {
        case .spaceSeparator, .lineSeparator, .paragraphSeparator: return true
        default: return false
        }
    }

    /// Whitespace as a person sees it: Java's `\s`, any Unicode separator, and the byte-order
    /// mark a stored text may carry.
    static func isSpace(_ unit: UInt16) -> Bool {
        if unit == 0x20 || (0x09...0x0D).contains(unit) || unit == 0xFEFF { return true }
        switch category(unit) {
        case .spaceSeparator, .lineSeparator, .paragraphSeparator: return true
        default: return false
        }
    }

    /// The lowercase of one unit when it is one unit, else the unit itself.
    static func lowercased(_ unit: UInt16) -> UInt16 {
        guard let scalar = Unicode.Scalar(unit) else { return unit }
        let lower = scalar.properties.lowercaseMapping.utf16
        return lower.count == 1 ? lower[lower.startIndex] : unit
    }

    /// `units` without the Kotlin-whitespace at either end.
    static func trimmed(_ units: [UInt16]) -> [UInt16] {
        guard let first = units.firstIndex(where: { !isWhitespace($0) }),
            let last = units.lastIndex(where: { !isWhitespace($0) })
        else { return [] }
        return Array(units[first...last])
    }
}
