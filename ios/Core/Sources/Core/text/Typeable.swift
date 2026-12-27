/// The characters passage text may hold, per language: that language's letters, digits, the
/// space and `. , : ; ! ? - ' "`. The top level asks for the passage typed exactly, so every
/// character has to be one a phone keyboard in that language types. A whitelist, never a
/// blacklist: a character nobody thought of is caught, not let through.
///
/// The same list as bbh-api's, which normalizes the text it serves to it. Written as code
/// points: a Ukrainian and a Russian letter, or a Cyrillic and a Latin one, can look the same.
public enum Typeable {
    /// The 33 Ukrainian letters, both cases; the Russian ъ, ы, э and ё are not among them.
    private static let ukrainian: [ClosedRange<UInt32>] = [
        0x0410...0x0429, 0x042C...0x042C, 0x042E...0x042F, 0x0404...0x0404, 0x0406...0x0407, 0x0490...0x0490,
        0x0430...0x0449, 0x044C...0x044C, 0x044E...0x044F, 0x0454...0x0454, 0x0456...0x0457, 0x0491...0x0491,
    ]

    /// The 33 Russian letters, both cases; the Ukrainian є, і, ї and ґ are not among them.
    private static let russian: [ClosedRange<UInt32>] = [0x0410...0x042F, 0x0401...0x0401, 0x0430...0x044F, 0x0451...0x0451]

    private static let english: [ClosedRange<UInt32>] = [0x41...0x5A, 0x61...0x7A]

    /// In every language.
    private static let shared: Set<UInt32> = Set("0123456789 .,:;!?'\"-".unicodeScalars.map(\.value))

    private static func types(_ scalar: Unicode.Scalar, _ language: BookNameLanguage) -> Bool {
        if shared.contains(scalar.value) { return true }
        let letters =
            switch language {
            case .ukrainian: ukrainian
            case .russian: russian
            case .english: english
            }
        return letters.contains { $0.contains(scalar.value) }
    }

    /// The distinct characters of `text` that `language` cannot type, in order of first
    /// appearance. A character outside the basic plane comes whole, as one string.
    public static func untypeable(_ text: String, _ language: BookNameLanguage) -> [String] {
        var found: [String] = []
        for scalar in text.unicodeScalars where !types(scalar, language) {
            let character = String(scalar)
            if !found.contains(character) { found.append(character) }
        }
        return found
    }

    /// The untypeable characters of `text` in whichever of `languages` types the most of it, the
    /// first of them on a tie: for a text whose language is not known, such as one typed by hand.
    public static func untypeableInAny(_ text: String, _ languages: [BookNameLanguage]) -> [String] {
        var best: [String]?
        for language in languages {
            let missing = untypeable(text, language)
            if best == nil || missing.count < (best?.count ?? 0) { best = missing }
        }
        return best ?? []
    }

    /// The common characters a keyboard cannot type and the typeable twin each stands for: what
    /// a pasted or typed text carries from typography, web pages and other apps. The same dashes,
    /// quotes and ellipsis bbh-api folds the text it serves with. A line break becomes a space:
    /// passage text is one run of words.
    private static let twins: [Unicode.Scalar: String] = {
        var twins: [Unicode.Scalar: String] = [:]
        func put(_ characters: String, _ twin: String) {
            for scalar in characters.unicodeScalars { twins[scalar] = twin }
        }
        // hyphen, non-breaking hyphen, figure dash, en dash, em dash, horizontal bar, minus sign
        put("\u{2010}\u{2011}\u{2012}\u{2013}\u{2014}\u{2015}\u{2212}", "-")
        // curly, low and high-reversed double quotes, guillemets, double prime
        put("\u{201C}\u{201D}\u{201E}\u{201F}\u{00AB}\u{00BB}\u{2033}", "\"")
        // curly, low and high-reversed single quotes, prime, acute, backtick: the Ukrainian
        // apostrophe arrives as any of these, the modifier letter apostrophe too
        put("\u{2018}\u{2019}\u{201A}\u{201B}\u{02BC}\u{2032}\u{00B4}`", "'")
        // no-break, narrow no-break, thin and figure spaces, tab, line breaks
        put("\u{00A0}\u{202F}\u{2009}\u{2007}\t\n\r", " ")
        put("\u{2026}", "...")
        return twins
    }()

    /// The typeable twin of `character`, or nil when it has none (typeable or not).
    public static func twin(_ character: Unicode.Scalar) -> String? { twins[character] }

    /// `text` with every character that has a typeable twin turned into it; the rest stays.
    public static func fold(_ text: String) -> String {
        var folded = String.UnicodeScalarView()
        for scalar in text.unicodeScalars {
            if let twin = twins[scalar] { folded.append(contentsOf: twin.unicodeScalars) } else { folded.append(scalar) }
        }
        return String(folded)
    }

    /// How a character is shown to the person who typed it: itself, or its code point when it
    /// draws nothing visible (a space, a control or a format character), `U+200B`.
    public static func shown(_ character: String) -> String {
        guard let scalar = character.unicodeScalars.first else { return character }
        switch scalar.properties.generalCategory {
        case .spaceSeparator, .lineSeparator, .paragraphSeparator, .control, .format: return codePoint(of: scalar)
        default: return character
        }
    }

    private static func codePoint(of scalar: Unicode.Scalar) -> String {
        let hex = String(scalar.value, radix: 16, uppercase: true)
        return "U+" + String(repeating: "0", count: max(0, 4 - hex.count)) + hex
    }

    /// How a character is named in a report: itself and its code point, `"—" (U+2014)`.
    public static func describe(_ character: String) -> String {
        guard let scalar = character.unicodeScalars.first else { return "\"\"" }
        return "\"\(character)\" (\(codePoint(of: scalar)))"
    }
}
