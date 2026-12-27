/// The text of a report about old data that could not be moved, as the person sends it.
public enum MoveReport {
    /// Where reports go: the address the old app gave for help.
    public static let address = "biblebyheartapp@gmail.com"

    public static func text(intro: String, reason: String, appVersion: String, iosVersion: String) -> String {
        "\(intro)\n\n\(reason)\n\nApp \(appVersion), iOS \(iosVersion)"
    }
}
