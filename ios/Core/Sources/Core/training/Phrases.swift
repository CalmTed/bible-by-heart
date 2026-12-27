/// A passage's words cut into phrases, the pieces level 3's "in order" kind puts back: a phrase
/// ends where a word ends in punctuation, holds at least `fewestWords` words and at most
/// `mostWords`, and a text of three words or more gives at least `fewestPhrases` phrases,
/// which wins over the fewest words.
public enum Phrases {
    public static let fewestWords = 2
    public static let mostWords = 6
    public static let fewestPhrases = 3

    private static let endsInPunctuation = Pattern("[,;:.!?-][\"')]*$")

    /// The phrases of `words` as ranges of their indexes, in order, together covering every word.
    public static func of(_ words: [String]) -> [ClosedRange<Int>] {
        if words.isEmpty { return [] }
        var cut: [ClosedRange<Int>] = []
        var start = 0
        for (index, word) in words.enumerated() where index == words.count - 1 || !endsInPunctuation.matches(in: word).isEmpty {
            cut.append(start...index)
            start = index + 1
        }
        var pieces = merged(cut).flatMap(split)
        while pieces.count < fewestPhrases {
            // The first of the longest, as Kotlin's maxBy picks it.
            var at = 0
            for (index, piece) in pieces.enumerated() where piece.count > pieces[at].count { at = index }
            let longest = pieces[at]
            if longest.count < 2 { break }
            let middle = longest.lowerBound + longest.count / 2
            pieces[at] = longest.lowerBound...(middle - 1)
            pieces.insert(middle...longest.upperBound, at: at + 1)
        }
        return pieces
    }

    /// The phrases of `words` from index `from` until `until`, as indexes into `words`.
    public static func within(_ words: [String], _ from: Int, _ until: Int) -> [ClosedRange<Int>] {
        let start = min(max(from, 0), words.count)
        let end = min(max(until, start), words.count)
        return of(Array(words[start..<end])).map { ($0.lowerBound + start)...($0.upperBound + start) }
    }

    /// The words a sentence `range` of `text` covers, as indexes into the text's words; every word
    /// for a nil range. Sentences can split a word ("Hi.there"), so the end never passes the last word.
    public static func wordsOf(_ text: String, _ range: ClosedRange<Int>?) -> Range<Int> {
        let count = PassageText.words(text).count
        guard let range else { return 0..<count }
        let sentences = PassageText.sentences(text)
        let first = min(SentenceRuns.wordsBefore(sentences, min(range.lowerBound, sentences.count)), count)
        let end = min(SentenceRuns.wordsBefore(sentences, min(range.upperBound + 1, sentences.count)), count)
        return first..<max(first, end)
    }

    /// A piece too short joins the next one, the last one the one before it.
    private static func merged(_ pieces: [ClosedRange<Int>]) -> [ClosedRange<Int>] {
        var out: [ClosedRange<Int>] = []
        var pending: ClosedRange<Int>?
        for piece in pieces {
            let joined = pending.map { $0.lowerBound...piece.upperBound } ?? piece
            if joined.count < fewestWords {
                pending = joined
            } else {
                out.append(joined)
                pending = nil
            }
        }
        if let short = pending {
            if let last = out.last { out[out.count - 1] = last.lowerBound...short.upperBound } else { out.append(short) }
        }
        return out
    }

    /// A piece too long cut into as few near-equal parts as keep each within `mostWords`.
    private static func split(_ piece: ClosedRange<Int>) -> [ClosedRange<Int>] {
        let size = piece.count
        let parts = (size + mostWords - 1) / mostWords
        if parts <= 1 { return [piece] }
        return (0..<parts).map { part in
            (piece.lowerBound + size * part / parts)...(piece.lowerBound + size * (part + 1) / parts - 1)
        }
    }
}
