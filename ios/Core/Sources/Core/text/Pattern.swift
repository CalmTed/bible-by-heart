import Foundation

/// A regular expression whose positions count UTF-16 code units, as Kotlin's do. Its patterns
/// spell their classes out (`[0-9]`, an explicit space set) where ICU and Java would read `\d`
/// or `\s` differently.
struct Pattern: @unchecked Sendable {
    private let regex: NSRegularExpression

    init(_ pattern: String, ignoringCase: Bool = false) {
        do {
            regex = try NSRegularExpression(pattern: pattern, options: ignoringCase ? [.caseInsensitive] : [])
        } catch {
            preconditionFailure("the pattern \(pattern) does not compile: \(error)")
        }
    }

    /// One match: where it stands in UTF-16 units, and its groups' texts (0 is the whole match).
    struct Match {
        let range: Range<Int>
        let groups: [String?]
    }

    func matches(in text: String) -> [Match] {
        let string = NSString(string: text)
        return regex.matches(in: text, range: NSRange(location: 0, length: string.length)).map { result in
            let groups = (0..<result.numberOfRanges).map { index -> String? in
                let range = result.range(at: index)
                return range.location == NSNotFound ? nil : string.substring(with: range)
            }
            return Match(range: result.range.location..<(result.range.location + result.range.length), groups: groups)
        }
    }

    /// `text` with every match replaced by `replacement`, taken literally.
    func replacing(in text: String, with replacement: String) -> String {
        regex.stringByReplacingMatches(
            in: text,
            range: NSRange(location: 0, length: text.utf16.count),
            withTemplate: NSRegularExpression.escapedTemplate(for: replacement)
        )
    }

    static func escaped(_ literal: String) -> String { NSRegularExpression.escapedPattern(for: literal) }
}
