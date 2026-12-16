/// The sentences around an asked part, quiet, so the part is typed knowing where it stands. At
/// most `lines` lines show, so the field keeps its room on a small phone: the text before the
/// part keeps its last words, the nearest to it, led by "…" where it is cut; the text after keeps
/// its first words and ends in "…" (the label's own end cut). The view measures the lines; this
/// picks the words.
public enum SurroundingText {
    /// The most lines either side shows.
    public static let lines = 2

    private static let ellipsis = "…"

    /// `full`, the text before a part, as it fits: whole, or its last words after "… ". `fits`
    /// says whether a text stays within `lines` lines.
    public static func tail(_ full: String, fits: (String) -> Bool) -> String {
        if fits(full) { return full }
        let words = full.components(separatedBy: " ")
        for from in words.indices.dropFirst() {
            let shown = "\(ellipsis) " + words[from...].joined(separator: " ")
            if fits(shown) { return shown }
        }
        return "\(ellipsis) " + (words.last ?? "")
    }
}
