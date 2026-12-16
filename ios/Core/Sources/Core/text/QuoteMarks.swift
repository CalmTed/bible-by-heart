/// The text to learn of a stored text: without the quote marks that have no pair in it. A passage is
/// cut out of its chapter, so speech that opens in it may close outside of it, or the other way round.
///
/// A quote mark is `"` or `'`, or a character whose `Typeable` twin is one: it opens with a space before it and none
/// after, else it closes. An apostrophe inside a word is none, and one right after a word
/// (`the priests'`) may be either, so it is never dropped, and keeps a mark that opened before it.
public func textToLearn(_ text: String) -> String {
    let units = Utf16.units(text)
    // One unit for one, so an index means the same in both.
    let plain = units.map { unit -> UInt16 in
        guard let scalar = Unicode.Scalar(unit), let twin = Typeable.twin(scalar)?.utf16, twin.count == 1 else { return unit }
        return twin[twin.startIndex]
    }
    let unpaired = unpairedMarks(plain, doubleQuote).union(unpairedMarks(plain, apostrophe))
    if unpaired.isEmpty { return text }
    let kept = units.indices.filter { !unpaired.contains($0) }.map { units[$0] }
    var spaced: [UInt16] = []
    for unit in kept where !(unit == space && spaced.last == space) { spaced.append(unit) }
    return Utf16.string(Utf16.trimmed(spaced))
}

private let doubleQuote: UInt16 = 0x22
private let apostrophe: UInt16 = 0x27
private let space: UInt16 = 0x20
private let hyphen: UInt16 = 0x2D

/// Where in `text` the `mark`s without a pair stand. The nearest open mark is the one a closing mark closes.
private func unpairedMarks(_ text: [UInt16], _ mark: UInt16) -> Set<Int> {
    let isMark = { (unit: UInt16) in unit == doubleQuote || unit == apostrophe }
    var open: [Int] = []
    var unpaired = Set<Int>()
    var lastUnsure = -1
    for (index, character) in text.enumerated() where character == mark {
        let before = text[..<index].last { !isMark($0) }
        let after = text[(index + 1)...].first { !isMark($0) }
        let inWord = index > 0 && Utf16.isLetterOrDigit(text[index - 1])
        if (before == nil || before == space || before == hyphen), let after, after != space {
            open.append(index)
        } else if mark == apostrophe && inWord {
            if !(after.map(Utf16.isLetterOrDigit) ?? false) { lastUnsure = index }
        } else if open.popLast() == nil {
            unpaired.insert(index)
        }
    }
    return unpaired.union(open.filter { $0 > lastUnsure })
}
