/// A passage's whole text as a test shows it once it is done, whatever part of it was asked: the
/// `asked` part, and the sentences `before` and `after` it, empty where it starts or ends the passage.
public struct WholeText: Hashable, Sendable {
    public let before: String
    public let asked: String
    public let after: String

    public init(before: String, asked: String, after: String) {
        self.before = before
        self.asked = asked
        self.after = after
    }

    public var text: String { [before, asked, after].filter { !$0.isEmpty }.joined(separator: " ") }

    /// Where in `text` the asked part stands, in UTF-16 units.
    public var askedRange: Range<Int> {
        let from = before.isEmpty ? 0 : before.utf16.count + 1
        return from..<(from + asked.utf16.count)
    }

    /// Whether only a part of the passage was asked, so the rest of it is new to see once the test is done.
    public var isPartAsked: Bool { !before.isEmpty || !after.isEmpty }

    /// `text` with the sentences of `range` asked; all of it for no range, and for one past the end
    /// of a text edited since the test was planned.
    public static func of(_ text: String, _ range: ClosedRange<Int>?) -> WholeText {
        let sentences = PassageText.sentences(text)
        guard let range, range.lowerBound < sentences.count else { return WholeText(before: "", asked: text, after: "") }
        let end = min(range.upperBound + 1, sentences.count)
        return WholeText(
            before: PassageText.joinSentences(Array(sentences[..<range.lowerBound])),
            asked: PassageText.joinSentences(Array(sentences[range.lowerBound..<end])),
            after: PassageText.joinSentences(Array(sentences[end...]))
        )
    }
}
