// Cleans text shared into the app from other apps (the share sheet), so it becomes typeable and
// parseable. The typing check demands the exact character, so characters the keyboard cannot type
// (em and en dash, curly quotes, no-break spaces, ellipsis) are folded to their plain equivalents.
// A share also usually appends a source URL and wraps the verse in quotes or trailing punctuation;
// those are stripped too.

private let space = "[\(jsSpaceCharacters)]"

// Wrapping pairs to peel off the whole text: straight quotes and guillemets.
private let wrapPairs: [(open: UInt16, close: UInt16)] = [(0x22, 0x22), (0x27, 0x27), (0xAB, 0xBB)]

// A translation code as another Bible app stamps it: two to eight capitals and digits,
// optionally with a registered or trademark mark. ESV, KJV, NIV84, NASB95, UCVNTR, ESV®.
private let code = "[A-Z][A-Z0-9]{1,7}[®™]?"

// Only three shapes count as a leading code: "LORD is my shepherd" must keep its all-caps
// word, so a bare capitalised token is not evidence of a code.
private let leadingCodeShapes = [
    // "ESV [1] In the beginning": a bracketed verse number right behind it
    Pattern("^\(code)[ \\t]+(?=\\[[ \\t]*[0-9])"),
    // "ESV: In the beginning" / "ESV - In the beginning"
    Pattern("^\(code)[ \\t]*[:-][ \\t]*"),
    // "ESV" alone on the first line
    Pattern("^\(code)[ \\t]*\\r?\\n[ \\t]*"),
]

// A verse number as other apps mark it: "[1]", "[ 12 ]", "[3:16]". Digits only: square brackets
// around words are editorial apparatus in the bundled translations ("and [the] LORD said").
private let bracketedVerseNumber = Pattern("\\[[ \\t]*[0-9]+(?:[ \\t]*[:.][ \\t]*[0-9]+)?[ \\t]*\\]")

private let url = Pattern("(?:https?://|www\\.)[^\(jsSpaceCharacters)]+", ignoringCase: true)

private let runOfSpaces = Pattern(" {2,}")

// A dash counts as a dangling separator only where it stands apart from a word: what a share
// leaves once the reference is cut out ("- \"the LORD...\""). A dash touching a word belongs to
// it: a verse range "3:16-17", a hyphenated name.
private let danglingDash = Pattern("^-+(?=\(space)|\\z)|\(space)-+\\z")

private let danglingSeparators = Pattern("^[\(jsSpaceCharacters):;,]+|[\(jsSpaceCharacters):;,]+\\z")

private let curlyDoubleQuotes = Pattern("[\u{201C}\u{201D}\u{201E}\u{201F}]")
private let curlySingleQuotes = Pattern("[\u{2018}\u{2019}\u{201A}\u{201B}]")
private let oddSpaces = Pattern("[\u{00A0}\u{202F}\u{2009}]")

public func sanitizeSharedText(_ input: String) -> String {
    var text =
        input
        .replacingOccurrences(of: "\u{2013}", with: "-")
        .replacingOccurrences(of: "\u{2014}", with: "-")
    text = curlyDoubleQuotes.replacing(in: text, with: "\"")
    text = curlySingleQuotes.replacing(in: text, with: "'")
    text = text.replacingOccurrences(of: "\u{2026}", with: "...")
    text = oddSpaces.replacing(in: text, with: " ")
    text = url.replacing(in: text, with: "")
    // The leading code goes before the verse numbers: its "[1]" shape is the evidence of the
    // code, and removing the brackets first would take that evidence away.
    text = stripLeadingTranslationCode(trimmedStart(text))
    text = bracketedVerseNumber.replacing(in: text, with: "")
    text = trimmed(runOfSpaces.replacing(in: text, with: " "))
    // Peel quotes and separators alternately until stable: a separator can hide a quote and the
    // other way round ("\"John 3:16\",").
    var changed = true
    while changed {
        let before = text
        text = stripWrappingQuotes(text)
        text = danglingSeparators.replacing(in: text, with: "")
        text = danglingDash.replacing(in: text, with: "")
        changed = text != before
    }
    return text
}

private func stripLeadingTranslationCode(_ input: String) -> String {
    guard let shape = leadingCodeShapes.first(where: { !$0.matches(in: input).isEmpty }) else { return input }
    // Each shape is anchored at the start, so it matches once.
    return shape.replacing(in: input, with: "")
}

private func stripWrappingQuotes(_ input: String) -> String {
    var units = Utf16.trimmed(Utf16.units(input))
    var changed = true
    while changed {
        changed = false
        for pair in wrapPairs {
            guard units.count >= 2, units[0] == pair.open, units[units.count - 1] == pair.close else { continue }
            let inner = units[1..<(units.count - 1)]
            // Only peel when the quote does not also appear inside: otherwise the ends belong to
            // two separate quoted spans.
            let encloses = !inner.contains(pair.open) && !inner.contains(pair.close)
            if encloses {
                units = Utf16.trimmed(Array(inner))
                changed = true
                break
            }
        }
    }
    return Utf16.string(units)
}

private func trimmed(_ text: String) -> String { Utf16.string(Utf16.trimmed(Utf16.units(text))) }

private func trimmedStart(_ text: String) -> String {
    let units = Utf16.units(text)
    guard let first = units.firstIndex(where: { !Utf16.isWhitespace($0) }) else { return "" }
    return Utf16.string(units[first...])
}
