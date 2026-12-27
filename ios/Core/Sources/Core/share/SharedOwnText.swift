/// The text a share puts into the passage editor as the person's own: the shared verse, or nil when
/// the share carried no verse. In ESV the verse is kept as the person's own text, flagged, within the
/// ESV limit (see `PassageTextCache`).
public func sharedOwnText(_ translationId: String, _ passageText: String) -> String? {
    passageText.allSatisfy(\.isWhitespace) ? nil : passageText
}
