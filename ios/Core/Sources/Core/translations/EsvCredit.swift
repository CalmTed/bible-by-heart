/// The ESV belongs to Crossway, which asks every place that shows its text to name it, with a link
/// to its site (`url`), and its notice to stand once in the app (the settings' About). Every screen
/// that shows passages' text asks `due`; no other translation tells where its text comes from.
public enum EsvCredit {
    public static let url = "https://www.esv.org"

    /// Whether a screen showing text in `translationIds` (nil for own text) names the ESV's owner.
    public static func due(_ translationIds: [String?]) -> Bool { translationIds.contains(TranslationText.esv) }

    /// `title` of a passage in `translationId` beside its text, among passages of any translation:
    /// the ESV's names it.
    public static func named(_ title: String, _ translationId: String?) -> String {
        guard due([translationId]), let name = TranslationNames.of(TranslationText.esv) else { return title }
        return "\(title) · \(name)"
    }
}
