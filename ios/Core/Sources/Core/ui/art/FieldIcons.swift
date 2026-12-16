/// The small pictures at the start of a text field, one per kind of input: an envelope, a person and a lock.
public enum FieldIcons {
    public static let size: Float = 24

    public static func envelope(_ lineColor: UInt32) -> Artwork { icon(lineColor, envelopeBody, envelopeFlap) }

    public static func person(_ lineColor: UInt32) -> Artwork { icon(lineColor, personHead, personBody) }

    public static func lock(_ lineColor: UInt32) -> Artwork { icon(lineColor, lockBody, lockShackle) }

    private static func icon(_ lineColor: UInt32, _ paths: String...) -> Artwork {
        Artwork(width: size, height: size, shapes: paths.map { Artwork.Shape($0, stroke: lineColor, strokeWidth: line) })
    }

    private static let line: Float = 1.8

    private static let envelopeBody = "M4 6H20V18H4Z"
    private static let envelopeFlap = "M4 6L12 13L20 6"

    private static let personHead =
        "M12 5C13.93 5 15.5 6.57 15.5 8.5C15.5 10.43 13.93 12 12 12C10.07 12 8.5 10.43 8.5 8.5C8.5 6.57 10.07 5 12 5Z"
    private static let personBody = "M5 19.5C5.6 16.5 8.5 14.5 12 14.5C15.5 14.5 18.4 16.5 19 19.5"

    private static let lockBody = "M6 11H18V20H6Z"
    private static let lockShackle = "M8.5 11V8.5C8.5 6.57 10.07 5 12 5C13.93 5 15.5 6.57 15.5 8.5V11"
}
