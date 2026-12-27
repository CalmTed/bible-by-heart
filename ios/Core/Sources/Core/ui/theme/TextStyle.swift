/// How a piece of text is set. Sizes are in points at the medium text size; the person's text
/// size setting scales them all.
public struct TextStyle: Equatable, Sendable {
    public enum Font: Sendable { case sans, sansMedium, sansBold }

    public let font: Font
    public let size: Float
    public let allCaps: Bool
    /// Extra space between letters, in ems.
    public let letterSpacing: Float
    /// Line height as a multiple of the font's own.
    public let lineSpacing: Float

    public init(font: Font, size: Float, allCaps: Bool = false, letterSpacing: Float = 0, lineSpacing: Float = 1) {
        self.font = font
        self.size = size
        self.allCaps = allCaps
        self.letterSpacing = letterSpacing
        self.lineSpacing = lineSpacing
    }

    /// The size in points at the person's text size `scriptureSize`. Every style scales by the
    /// chosen size against the medium one, so the whole interface grows and shrinks together and
    /// the styles keep their order at every size.
    public func size(at scriptureSize: ScriptureSize) -> Float {
        size * scriptureSize.size / ScriptureSize.medium.size
    }

    /// A small heading above a group, such as the day of the week.
    public static let overline = TextStyle(font: .sansMedium, size: 13, allCaps: true, letterSpacing: 0.06)

    /// The app's name under home's picture.
    public static let display = TextStyle(font: .sansBold, size: 34)

    /// A screen's heading: bold and uppercase.
    public static let title = TextStyle(font: .sansBold, size: 24, allCaps: true)

    /// The heading of a card.
    public static let heading = TextStyle(font: .sansMedium, size: 20)

    public static let body = TextStyle(font: .sans, size: 15)

    /// Body text that stands out in a row, such as an address.
    public static let bodyStrong = TextStyle(font: .sansMedium, size: 15)

    /// A milestone reached today, named on home.
    public static let milestone = TextStyle(font: .sansBold, size: 17)

    /// Small text: tags, day letters, hints.
    public static let caption = TextStyle(font: .sans, size: 13)

    /// Small text that marks the current one in a row, such as today.
    public static let captionStrong = TextStyle(font: .sansMedium, size: 13)

    public static let button = TextStyle(font: .sansMedium, size: 16)

    /// Scripture to read: the interface's sans, set apart by a larger size and airy lines.
    public static let scripture = TextStyle(font: .sans, size: 19, lineSpacing: 1.4)

    /// Scripture on a card among others, a little smaller than scripture to read.
    public static let scriptureCard = TextStyle(font: .sans, size: 16, lineSpacing: 1.4)

    /// A passage's address heading its card: uppercase, as the address stands on its own.
    public static let address = TextStyle(font: .sansMedium, size: 16, allCaps: true, letterSpacing: 0.02)

    /// An address standing alone as a test's question: large, bold and uppercase.
    public static let addressLarge = TextStyle(font: .sansBold, size: 30, allCaps: true)

    /// Scripture being typed, a little smaller so a line holds more of it.
    public static let scriptureInput = TextStyle(font: .sans, size: 18, lineSpacing: 1.25)
}
