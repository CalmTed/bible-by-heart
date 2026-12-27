/// A share from another Bible app read as a passage: the `address` it carried (nil when it
/// carried none), the verse itself with no reference, stamp or link, and the `translationId` the
/// editor should open on (nil when nothing named one the person has).
public struct SharedPassage: Hashable, Sendable {
    public let address: Address?
    public let passageText: String
    public let translationId: String?

    public init(address: Address?, passageText: String, translationId: String?) {
        self.address = address
        self.passageText = passageText
        self.translationId = translationId
    }
}

/// Turns a share into a passage. The order is the design:
/// 1. the translation stamp is taken from the raw text, since cleaning removes a leading code
///    without saying what it was;
/// 2. the rest is cleaned: untypable characters, URLs, verse numbers, wrapping quotes;
/// 3. the address is read anywhere in what is left;
/// 4. the address is cut out and the remainder cleaned again, because the punctuation that tied
///    the reference to the verse stays behind ("Лк 2:22: \"…\"" leaves `: "…"` otherwise).
///
/// The address is read in the KJV numbering, the one a reference is read in before any translation
/// is chosen. When the share named no translation, the address language can only guess one: the
/// first of `known` in that language.
public func parseSharedPassage(_ rawText: String, _ known: [KnownTranslation]) -> SharedPassage {
    let stamp = takeSharedTranslation(rawText, known)
    let text = sanitizeSharedText(stamp.text)
    let parsed = Address.parse(text, Numbering.kjv)
    let languageTranslation = parsed.flatMap { reference in known.first { $0.language == reference.language }?.id }
    let remainder = parsed.map { replacingFirst($0.reference, in: text, with: " ") } ?? text
    return SharedPassage(
        address: parsed?.address,
        passageText: sanitizeSharedText(remainder),
        translationId: stamp.translationId ?? languageTranslation
    )
}

/// `text` with the first `part` in it, counted in UTF-16 units as Kotlin's `replaceFirst`, replaced by `replacement`.
private func replacingFirst(_ part: String, in text: String, with replacement: String) -> String {
    let units = Utf16.units(text)
    let partUnits = Utf16.units(part)
    guard let at = Utf16.index(of: partUnits, in: units) else { return text }
    return Utf16.string(units[..<at] + Utf16.units(replacement) + units[(at + partUnits.count)...])
}
