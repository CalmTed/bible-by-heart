/// What `takeSharedTranslation` found: the `text` with the stamp cut out, and the translation the
/// stamp named, nil when it named none the person has.
public struct SharedStamp: Hashable, Sendable {
    public let text: String
    public let translationId: String?

    public init(text: String, translationId: String?) {
        self.text = text
        self.translationId = translationId
    }
}

/// Reads the translation a share was stamped with and cuts the stamp out. Another Bible app
/// writes its translation's name or code into the share: "John 3:16 ESV", "ESV: In the
/// beginning", "Лк 2:22: \"…\" (Огієнко)". Runs before `sanitizeSharedText`, which strips a
/// leading code without saying what it was, so the evidence is read while it is still there.
public func takeSharedTranslation(_ text: String, _ known: [KnownTranslation]) -> SharedStamp {
    let units = Utf16.units(text)
    let matches = findNameMatches(units, known).sorted { $0.start != $1.start ? $0.start < $1.start : $0.end > $1.end }
    var kept: [UInt16] = []
    var taken = 0
    var translationId: String?
    for match in matches {
        // A name inside a longer name already taken ("Огієнка" in "Переклад Огієнка") is the same
        // stamp, not a second one.
        if match.start < taken { continue }
        kept += units[taken..<match.start]
        taken = match.end
        if translationId == nil { translationId = match.translationId }
    }
    kept += units[taken...]
    return SharedStamp(text: Utf16.string(kept), translationId: translationId)
}

// Alias names per shipped translation: the names other apps print for it and its catalogue titles.
// An alias only counts when the person has that translation.
private let aliases: [(id: String, names: [String])] = [
    (TranslationText.esv, ["ESV", "English Standard Version"]),
    ("ukr-hom", ["Хоменка", "Хоменко", "Переклад Хоменка"]),
    ("ukr-kul", ["Куліша", "Куліш", "UKRK", "Переклад Куліша та Пулюя"]),
    ("ukr-ogi", ["Огієнка", "Огієнко", "UBIO", "Переклад Огієнка"]),
    (ShippedTranslations.turkoniak, ["Турконяка", "Турконяк", "UTT", "Переклад Турконяка"]),
    (ShippedTranslations.synodal, ["Синодальный перевод", "Синодальный", "Синодальний", "RUSV"]),
]

// Translations the app has no text for. Listed so a share carrying one is still cleaned: the verse
// arrives typeable and the person picks the translation themselves.
private let foreignCodes = [
    "AMP", "AMPC", "ASV", "CEB", "CEV", "CSB", "ERV", "GNT", "GNV", "HCSB", "ICB", "KJV", "MSG",
    "NASB", "NCV", "NET", "NIV", "NIV84", "NKJV", "NLT", "NRSV", "RSV", "TLB", "TPT", "UMT", "WEB", "YLT",
]

// Registered and trademark marks ride along with the name they follow ("ESV®").
private let trademarkMarks: Set<UInt16> = [0xAE, 0x2122]

// A stamp may sit inside a matched pair of these brackets, which leaves with it.
private let wrappers: [(open: UInt16, close: UInt16)] = [(0x28, 0x29), (0x5B, 0x5D)]

// A one-letter name would match half the alphabet of an all-caps verse word.
private let minNameLength = 2

// A stamp that opens a line is followed by a separator or a verse number: "ESV: …", "ESV [1] …".
private let stampOpener = Pattern("^[\(jsSpaceCharacters)]*(?:[:-]|\\[[\(jsSpaceCharacters)]*[0-9])")

private let lineBreak: UInt16 = 0x0A

private struct KnownName {
    let name: [UInt16]
    let translationId: String?
}

private struct NameMatch {
    let start: Int
    let end: Int
    let translationId: String?
}

private func knownNames(_ known: [KnownTranslation]) -> [KnownName] {
    let ids = Set(known.map(\.id))
    let aliasNames = aliases.flatMap { alias in
        alias.names.map { KnownName(name: Utf16.units($0), translationId: ids.contains(alias.id) ? alias.id : nil) }
    }
    let named = known.map { translation in
        let name = Utf16.trimmed(Utf16.units(translation.name).filter { !trademarkMarks.contains($0) })
        return KnownName(name: name, translationId: translation.id)
    }
    return aliasNames + named + foreignCodes.map { KnownName(name: Utf16.units($0), translationId: nil) }
}

/// A name of capitals and digits only, matched as written.
private func isCode(_ name: [UInt16]) -> Bool {
    !name.isEmpty && name.allSatisfy { (0x41...0x5A).contains($0) || (0x30...0x39).contains($0) }
}

private func findNameMatches(_ text: [UInt16], _ known: [KnownTranslation]) -> [NameMatch] {
    var matches: [NameMatch] = []
    let lowered = text.map(Utf16.lowercased)
    for name in knownNames(known) where name.name.count >= minNameLength {
        // An all-caps code is matched as written, so a verse's "net" is never the NET translation;
        // a spelled-out name is matched however it was written.
        let cased = isCode(name.name)
        var at = index(of: name.name, in: cased ? text : lowered, from: 0, cased: cased)
        while let start = at {
            var end = start + name.name.count
            if end < text.count && trademarkMarks.contains(text[end]) { end += 1 }
            let before = start > 0 ? text[start - 1] : nil
            let after = end < text.count ? text[end] : nil
            if !isWordUnit(before) && !isWordUnit(after) {
                if wrappers.contains(where: { before == $0.open && after == $0.close }) {
                    matches.append(NameMatch(start: start - 1, end: end + 1, translationId: name.translationId))
                    break
                }
                if isStamp(text, start, end) {
                    matches.append(NameMatch(start: start, end: end, translationId: name.translationId))
                    break
                }
            }
            at = index(of: name.name, in: cased ? text : lowered, from: end, cased: cased)
        }
    }
    return matches
}

// A stamp is allowed where it closes its line ("John 3:16 ESV") or opens one, with a separator or
// a verse number after it, so a verse that starts with the word is left alone.
private func isStamp(_ text: [UInt16], _ start: Int, _ end: Int) -> Bool {
    let lineStart = (text[..<start].lastIndex(of: lineBreak) ?? -1) + 1
    let lineBefore = text[lineStart..<start]
    let rest = text[end...]
    let lineAfter = rest.firstIndex(of: lineBreak).map { rest[..<$0] } ?? rest
    if lineAfter.allSatisfy(Utf16.isWhitespace) { return true }
    return lineBefore.allSatisfy(Utf16.isWhitespace) && !stampOpener.matches(in: Utf16.string(lineAfter)).isEmpty
}

private func isWordUnit(_ unit: UInt16?) -> Bool {
    guard let unit else { return false }
    return Utf16.isLetter(unit) || (0x30...0x39).contains(unit)
}

/// Where `part` first stands in `text` at or after `from`, as Kotlin's `indexOf`; unless `cased`,
/// `text` is already lowercased and `part` is matched however it was written.
private func index(of part: [UInt16], in text: [UInt16], from: Int, cased: Bool) -> Int? {
    Utf16.index(of: cased ? part : part.map(Utf16.lowercased), in: text, from: from)
}
